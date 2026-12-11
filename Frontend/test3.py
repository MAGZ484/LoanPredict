
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b=p.chromium.launch();pg=b.new_page(viewport={'width':1280,'height':900})
    errs=[];pg.on('pageerror',lambda e:errs.append(str(e)))
    pg.goto('http://127.0.0.1:8767/')
    for k,v in dict(gender='Female',married='No',dependents='0',education='Graduate',selfEmployed='No',propertyArea='Urban',creditHistory='1').items(): pg.select_option('#'+k,v)
    pg.fill('#coApplicantIncome','0');pg.fill('#loanAmount','110');pg.fill('#loanAmountTerm','360')
    pg.click('#submitBtn');pg.wait_for_selector('#originalCard.approved');pg.click('#suggestBtn');pg.wait_for_selector('#suggestion.found')
    pg.wait_for_timeout(800);pg.evaluate("window.scrollTo(0,0)");pg.wait_for_timeout(300)
    pg.screenshot(path='output/samantha_preview.png',full_page=True)
    print(errs,pg.evaluate("document.documentElement.scrollWidth-document.documentElement.clientWidth"))
    b.close()
