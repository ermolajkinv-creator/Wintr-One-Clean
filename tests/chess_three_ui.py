from playwright.sync_api import sync_playwright
from pathlib import Path
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path='/usr/bin/chromium', args=['--no-sandbox'])
 p=b.new_page(viewport={'width':390,'height':831},has_touch=True,is_mobile=True)
 p.set_default_timeout(2500)
 errors=[];p.on('pageerror',lambda e: errors.append(str(e)))
 p.add_init_script('window.Rustfish={request:()=>{}}')
 p.route('https://game.test/**',lambda r:r.fulfill(path=Path(r.request.url.split('test/')[1])))
 p.goto('https://game.test/ChessThree/build/assets/index.html')
 tap=lambda i:p.locator(f'[data-square="{i}"]').tap()
 cmd=lambda k:p.locator(f'[data-cmd="{k}"]').first.tap()
 tap(72);tap(53);p.locator(".moves3 span").nth(1).wait_for()
 print(p.locator('.moves3').text_content())
 p.reload();assert p.locator('.moves3 span').count()==2
 cmd('undo');cmd('duo');tap(77);tap(56);cmd('flip');cmd('help');cmd('cancel');cmd('plus');cmd('ok')
 for w,h in [(320,640),(412,900),(844,390)]:
  p.set_viewport_size(dict(width=w,height=h));print(p.locator('.grid3').bounding_box())
 p.route('**/cats/*',lambda r:r.fulfill(path='app/src/main/assets/rustfish/pieces/bp.svg'))
 p.goto('https://game.test/app/src/main/assets/rustfish/index.html')
 p.evaluate('bots()')
 p.locator('[data-do=three]').tap()
 assert p.locator('.grid3 button').count()==80
 p.evaluate('back()')
 assert p.locator('#three').is_hidden()
 assert not errors,errors
 b.close()
 print('OK')
