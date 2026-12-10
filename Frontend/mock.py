
import json, threading, http.server, socketserver, os
ROOT='build/web'
S={'orig':None,'cur':None}
def analyze(p):
    inc=p.get('applicantIncome'); est=[]
    if inc is None: inc=3800; est.append('ApplicantIncome')
    if not p.get('gender'): est.append('Gender')
    q=dict(p); q['applicantIncome']=inc
    prob=min(0.97,max(0.05,0.35+inc/20000*0.5-(q['loanAmount'] or 0)/1500))
    r=dict(valid=True,errorMessage=None,approved=prob>=0.5,approvalProbability=prob,estimatedFields=est,analyzedProfile=q,
      closestPeerMetrics={'ApplicantIncome':4200.0,'LoanAmount':120.0,'Loan_Amount_Term':360.0},
      peerComparisonMessage='Matched Approved Peer: LP001002 (Normalized Distance d = 0.081 <= 0.15)',
      suggestedLoanAmount=None,suggestedLoanTerm=None,suggestionMessage=None)
    return r
class H(http.server.SimpleHTTPRequestHandler):
    def __init__(s,*a,**k): super().__init__(*a,directory=ROOT,**k)
    def log_message(s,*a): pass
    def send_state(s,res):
        b=json.dumps(dict(result=res,original=S['orig'],current=S['cur'])).encode()
        s.send_response(200);s.send_header('Content-Type','application/json');s.send_header('Content-Length',str(len(b)));s.end_headers();s.wfile.write(b)
    def do_POST(s):
        n=int(s.headers.get('Content-Length',0));body=json.loads(s.rfile.read(n) or b'{}')
        def clean(b):
            o={}
            for k,v in b.items():
                if v in ('',None): o[k]=None
                elif k in ('applicantIncome','coApplicantIncome','loanAmount'): o[k]=float(v)
                elif k in ('loanAmountTerm','creditHistory'): o[k]=int(v)
                else: o[k]=v
            return o
        if s.path=='/api/submit':
            p=clean(body)
            if not p.get('loanAmount'): return s.send_state(dict(valid=False,errorMessage='LoanAmount must be greater than 0',estimatedFields=[]))
            r=analyze(p);S['orig']=S['cur']=r;return s.send_state(r)
        if s.path=='/api/update':
            r=analyze(clean(body));S['cur']=r;return s.send_state(r)
        if s.path=='/api/suggest':
            r=S['cur']
            if r['approved']:
                r['suggestedLoanAmount']=135.0;r['suggestedLoanTerm']=360;r['suggestionMessage']='Historical suggestion only (not a formal loan offer): based on similar approved applicants.'
            else: r['suggestionMessage']='This feature is only available for applications predicted to be approved'
            return s.send_state(r)
        s.send_response(404);s.end_headers()
socketserver.TCPServer.allow_reuse_address=True
srv=socketserver.TCPServer(('127.0.0.1',8765),H)
threading.Thread(target=srv.serve_forever,daemon=True).start()
