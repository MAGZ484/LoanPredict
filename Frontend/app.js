(() => {
  'use strict';

  const $ = (id) => document.getElementById(id);
  const state = { original: null, current: null, seq: 0, timer: null };

  const FIELD_LABELS = {
    loanid: 'Application ID', gender: 'Gender', married: 'Married', dependents: 'Dependents',
    education: 'Education', selfemployed: 'Self employed', applicantincome: 'Your income',
    coapplicantincome: 'Co-applicant income', loanamount: 'Loan amount',
    loanamountterm: 'Loan term', credithistory: 'Credit history', propertyarea: 'Property area'
  };
  const prettyField = (name) => FIELD_LABELS[String(name).toLowerCase().replace(/[^a-z]/g, '')] || String(name);

  const money = (n) => '$' + Number(n).toLocaleString('en-US', { maximumFractionDigits: 0 });
  const pct = (p) => (Number(p) * 100).toFixed(1) + '%';

  function setBanner(kind, message) {
    const b = $('banner');
    b.className = 'banner ' + kind;
    b.textContent = message;
  }

  async function api(path, body) {
    const opts = body === undefined
      ? { method: 'GET' }
      : { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) };
    const res = await fetch(path, opts);
    if (!res.ok) throw new Error('The server returned an error (' + res.status + ').');
    return res.json();
  }

  function el(tag, className, text) {
    const e = document.createElement(tag);
    if (className) e.className = className;
    if (text !== undefined) e.textContent = text;
    return e;
  }

  /* ---------- Reading the form ---------- */
  function readForm() {
    const v = (id) => $(id).value.trim();
    return {
      loanId: v('loanId'), gender: v('gender'), married: v('married'), dependents: v('dependents'),
      education: v('education'), selfEmployed: v('selfEmployed'),
      applicantIncome: v('applicantIncome'), coApplicantIncome: v('coApplicantIncome'),
      loanAmount: v('loanAmount'), loanAmountTerm: v('loanAmountTerm'),
      creditHistory: v('creditHistory'), propertyArea: v('propertyArea')
    };
  }

  /* ---------- Rendering ---------- */
  function renderVerdict(card, title, r, emptyText) {
    card.replaceChildren();
    card.append(el('h3', null, title));
    if (!r || !r.valid) {
      card.className = 'verdict empty';
      card.append(el('p', 'placeholder', emptyText || 'Not available yet.'));
      return;
    }
    card.className = 'verdict ' + (r.approved ? 'approved' : 'declined');
    card.append(el('span', 'badge', r.approved ? 'Predicted approved' : 'Predicted not approved'));
    card.append(el('p', 'pct', pct(r.approvalProbability)));
    card.append(el('p', 'pct-label', 'estimated chance of approval'));
    const bar = el('div', 'bar');
    bar.setAttribute('role', 'progressbar');
    bar.setAttribute('aria-valuemin', '0');
    bar.setAttribute('aria-valuemax', '100');
    bar.setAttribute('aria-valuenow', String(Math.round(r.approvalProbability * 100)));
    const fill = el('span');
    fill.style.width = Math.max(0, Math.min(100, r.approvalProbability * 100)) + '%';
    bar.append(fill);
    card.append(bar);
  }

  function renderEstimated(r) {
    const n = $('estimatedNote');
    const fields = r && r.valid ? (r.estimatedFields || []) : [];
    if (fields.length === 0) {
      n.hidden = true;
      n.textContent = '';
      return;
    }
    n.hidden = false;
    n.textContent = 'We estimated these details because they were left blank: ' +
      fields.map(prettyField).join(', ') + '. Your result uses our best estimate for them.';
  }

  function renderChart(r) {
    const chart = $('chart');
    chart.replaceChildren();
    const msg = $('peerMessage');
    if (!r || !r.valid) {
      chart.append(el('p', 'placeholder', 'Submit your details to compare yourself with a similar approved applicant.'));
      msg.textContent = '';
      return;
    }
    msg.textContent = r.peerComparisonMessage || '';
    const peer = r.closestPeerMetrics;
    if (!peer) {
      chart.append(el('p', 'placeholder', 'No reasonably close approved applicant was found.'));
      return;
    }
    const p = r.analyzedProfile;
    const rows = [
      ['Income ($)', p.applicantIncome, peer.ApplicantIncome],
      ['Loan amount ($k)', p.loanAmount, peer.LoanAmount],
      ['Term (months)', p.loanAmountTerm, peer.Loan_Amount_Term]
    ];
    rows.forEach(([name, you, other]) => {
      const youVal = Number(you) || 0;
      const peerVal = Number(other) || 0;
      const max = Math.max(youVal, peerVal, 1);
      const group = el('div', 'group');
      const bars = el('div', 'bars');
      [['bar-you', youVal], ['bar-peer', peerVal]].forEach(([cls, val]) => {
        const col = el('div', 'col');
        col.append(el('span', 'val', Math.round(val).toLocaleString('en-US')));
        const fill = el('div', 'fill ' + cls);
        fill.style.height = Math.round((val / max) * 110) + 'px';
        col.append(fill);
        bars.append(col);
      });
      group.append(bars, el('div', 'name', name));
      chart.append(group);
    });
    chart.setAttribute('aria-label',
      'Comparison with the closest approved applicant. Income: you ' + Math.round(Number(p.applicantIncome) || 0) +
      ', them ' + Math.round(Number(peer.ApplicantIncome) || 0) +
      '. Loan amount in thousands: you ' + Math.round(Number(p.loanAmount) || 0) +
      ', them ' + Math.round(Number(peer.LoanAmount) || 0) +
      '. Term in months: you ' + Math.round(Number(p.loanAmountTerm) || 0) +
      ', them ' + Math.round(Number(peer.Loan_Amount_Term) || 0) + '.');
  }

  function renderSlidersFrom(r) {
    const income = $('incomeSlider');
    const loan = $('loanSlider');
    const p = r.analyzedProfile;
    income.max = String(Math.max(20000, Math.ceil((Number(p.applicantIncome) || 0) / 1000) * 1000));
    loan.max = String(Math.max(500, Math.ceil((Number(p.loanAmount) || 0) / 50) * 50));
    income.value = String(p.applicantIncome || 0);
    loan.value = String(p.loanAmount || 10);
    income.disabled = false;
    loan.disabled = false;
    $('incomeOut').textContent = money(income.value);
    $('loanOut').textContent = money(loan.value) + 'k';
    $('suggestBtn').disabled = false;
  }

  function resetSuggestion() {
    const s = $('suggestion');
    s.className = 'suggestion';
    s.textContent = "Choose 'Explore higher options' to see what similar approved applicants received.";
  }

  function renderSuggestion(r) {
    const s = $('suggestion');
    s.replaceChildren();
    if (!r || !r.valid) {
      s.className = 'suggestion';
      s.textContent = (r && r.errorMessage) || 'No suggestion is available.';
      return;
    }
    if (r.suggestedLoanAmount != null) {
      s.className = 'suggestion found';
      const line = el('span');
      line.append('Similar approved applicants received up to ');
      line.append(el('strong', null, '$' + Number(r.suggestedLoanAmount).toFixed(1) + 'k'));
      line.append(' over a ');
      line.append(el('strong', null, r.suggestedLoanTerm + '-month'));
      line.append(' term.');
      s.append(line, el('span', 'disclaimer', r.suggestionMessage || ''));
    } else {
      s.className = 'suggestion';
      s.textContent = r.suggestionMessage || 'No suggestion is available.';
    }
  }

  function renderAll(data, { resetSliders }) {
    state.original = data.original;
    state.current = data.current;
    renderVerdict($('originalCard'), 'First result', state.original);
    renderVerdict($('currentCard'), 'Current result', state.current);
    renderEstimated(state.current);
    renderChart(state.current);
    if (resetSliders && state.current && state.current.valid) renderSlidersFrom(state.current);
  }

  /* ---------- Actions ---------- */
  async function onSubmit(e) {
    e.preventDefault();
    const btn = $('submitBtn');
    btn.disabled = true;
    setBanner('busy', 'Checking your chances...');
    try {
      const data = await api('/api/submit', readForm());
      if (!data.result || !data.result.valid) {
        setBanner('error', 'Please check your details: ' + ((data.result && data.result.errorMessage) || 'something was not valid.'));
        return;
      }
      renderAll(data, { resetSliders: true });
      resetSuggestion();
      setBanner('success', 'Done. This is an educational estimate only, not a lender guarantee. Try the sliders below to see what changes.');
      $('verdict-title').scrollIntoView({ behavior: 'smooth', block: 'start' });
    } catch (err) {
      setBanner('error', 'Could not reach LoanPredict. Is the server running? ' + err.message);
    } finally {
      btn.disabled = false;
    }
  }

  function onSliderInput() {
    $('incomeOut').textContent = money($('incomeSlider').value);
    $('loanOut').textContent = money($('loanSlider').value) + 'k';
  }

  function onSliderCommit() {
    clearTimeout(state.timer);
    state.timer = setTimeout(runWhatIf, 300);
  }

  async function runWhatIf() {
    if (!state.current || !state.current.valid) return;
    const mySeq = ++state.seq;
    const profile = Object.assign({}, state.current.analyzedProfile, {
      applicantIncome: Number($('incomeSlider').value),
      loanAmount: Number($('loanSlider').value)
    });
    setBanner('busy', 'Updating your estimate...');
    try {
      const data = await api('/api/update', profile);
      if (mySeq !== state.seq) return;
      if (!data.result || !data.result.valid) {
        setBanner('error', 'Please check your details: ' + ((data.result && data.result.errorMessage) || 'something was not valid.'));
        return;
      }
      renderAll(data, { resetSliders: false });
      resetSuggestion();
      setBanner('success', 'Updated. Your first result is kept above so you can compare.');
    } catch (err) {
      if (mySeq === state.seq) setBanner('error', 'Could not update your estimate. ' + err.message);
    }
  }

  async function onSuggest() {
    const btn = $('suggestBtn');
    btn.disabled = true;
    try {
      const data = await api('/api/suggest', {});
      renderSuggestion(data.result);
      if (data.current) { state.current = data.current; }
    } catch (err) {
      setBanner('error', 'Could not load suggestions. ' + err.message);
    } finally {
      btn.disabled = false;
    }
  }

  function onExample() {
    const sample = {
      loanId: 'LP-SAMANTHA', gender: 'Female', married: 'No', dependents: '0', education: 'Graduate',
      selfEmployed: 'No', applicantIncome: '', coApplicantIncome: '0', loanAmount: '110',
      loanAmountTerm: '360', creditHistory: '1', propertyArea: 'Urban'
    };
    Object.keys(sample).forEach((k) => { $(k).value = sample[k]; });
    setBanner('info', "Samantha's example is loaded. Her income varies, so it is left blank. Choose 'Check my chances'.");
  }

  function onReset() {
    setTimeout(() => {
      state.original = null; state.current = null; state.seq++;
      renderVerdict($('originalCard'), 'First result', null, 'Submit your details to see your estimate.');
      renderVerdict($('currentCard'), 'Current result', null, 'This updates when you change the sliders below.');
      renderEstimated(null);
      renderChart(null);
      ['incomeSlider', 'loanSlider'].forEach((id) => { $(id).disabled = true; });
      $('incomeOut').textContent = '-';
      $('loanOut').textContent = '-';
      $('suggestBtn').disabled = true;
      $('suggestion').className = 'suggestion';
      $('suggestion').textContent = 'Available after your details are submitted. Suggestions apply only to profiles predicted approved.';
      setBanner('info', 'Enter your details and choose Check my chances. Not sure about something? Leave it blank and we will estimate it for you.');
    }, 0);
  }

  $('form').addEventListener('submit', onSubmit);
  $('form').addEventListener('reset', onReset);
  $('exampleBtn').addEventListener('click', onExample);
  $('suggestBtn').addEventListener('click', onSuggest);
  ['incomeSlider', 'loanSlider'].forEach((id) => {
    $(id).addEventListener('input', onSliderInput);
    $(id).addEventListener('change', onSliderCommit);
  });
})();
