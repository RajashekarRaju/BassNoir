from pathlib import Path
import json
from playwright.sync_api import sync_playwright
root=Path(__file__).resolve().parents[1]
with sync_playwright() as p:
    browser=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox'])
    page=browser.new_page(viewport={'width':390,'height':844},device_scale_factor=3)
    page.add_init_script('window.CAPTURE=true')
    page.set_content((root/'prototype/index.html').read_text().replace('<link rel="stylesheet" href="style.css">','<style>'+ (root/'prototype/style.css').read_text()+'</style>').replace('<script src="app.js"></script>','<script>window.CAPTURE=true;'+(root/'prototype/app.js').read_text()+'</script>'))
    page.evaluate("document.body.classList.add('capture')")
    states=page.evaluate('window.catalog')
    for s in states:
        group=s['group']; kind='components' if group in ('route','depth') else 'screens'
        dest=root/'design'/kind/group;dest.mkdir(parents=True,exist_ok=True)
        page.evaluate('(id)=>window.render(id)',s['id'])
        page.locator('#phone').screenshot(path=str(dest/(s['id']+'.png')),animations='disabled')
        s['image']=str((dest/(s['id']+'.png')).relative_to(root))
    (root/'design/state-index.json').write_text(json.dumps(states,indent=2))
    browser.close()
print(f'Rendered {len(states)} states')
