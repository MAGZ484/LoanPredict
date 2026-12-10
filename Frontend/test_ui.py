
from playwright.sync_api import sync_playwright
logs=[]
with sync_playwright() as p:
    b=p.chromium.launch()
    for name,vp in [('desktop',{'width':1280,'height':900}),('mobile',{'width':390,'height':800})]:
        pg=b.new_page(viewport=vp)
        pg.on('console',lambda m:logs.append((name,m.type,m.text)))
        pg.on('pageerror',lambda e:logs.append((name,'pageerror',str(e))))
        pg.goto('http://127.0.0.1:8765/')
        print(name,'form valid when empty:',pg.evaluate("document.getElementById('form').checkValidity()"))
        pg.click('#exampleBtn'); pg.click('#submitBtn'); pg.wait_for_selector('#originalCard.approved, #originalCard.declined')
        print(name,'orig:',pg.inner_text('#originalCard').replace('\n',' | '))
        print(name,'note:',pg.inner_text('#estimatedNote'))
        print(name,'slider:',pg.is_enabled('#incomeSlider'),pg.input_value('#incomeSlider'))
        pg.evaluate("(()=>{const s=document.getElementById('incomeSlider');s.value=15000;s.dispatchEvent(new Event('input',{bubbles:true}));s.dispatchEvent(new Event('change',{bubbles:true}));})()")
        pg.wait_for_timeout(900)
        print(name,'cur:',pg.inner_text('#currentCard').replace('\n',' | '))
        print(name,'orig after:',pg.inner_text('#originalCard').replace('\n',' | '))
        pg.click('#suggestBtn');pg.wait_for_timeout(400)
        print(name,'suggest:',pg.inner_text('#suggestion').replace('\n',' | '))
        print(name,'groups:',pg.locator('.group').count(),'| banner:',pg.inner_text('#banner'))
        print(name,'overflow px:',pg.evaluate("document.documentElement.scrollWidth-document.documentElement.clientWidth"))
        pg.screenshot(path=f'build/shot_{name}.png',full_page=True)
        pg.click('#resetBtn');pg.wait_for_timeout(200)
        print(name,'after reset:',pg.is_disabled('#incomeSlider'),pg.inner_text('#originalCard').replace('\n',' | '))
        # error path
        pg.fill('#loanAmount','5'); 
        pg.close()
    b.close()
print('LOGS',logs)
