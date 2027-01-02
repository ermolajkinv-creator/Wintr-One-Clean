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
 cmd('infom');assert 'поменяться' in p.locator('.guide').inner_text();cmd('cancel')
 # a2-a4 a7-a5: neither the board nor the history may offer a4xa5.
 tap(60);tap(40);tap(10);tap(30);tap(40)
 assert not p.locator('[data-square="30"].capture').count()
 tap(30)
 assert p.locator('.moves3 span').count()==2
 assert 'чёрных' in p.locator('[data-square="30"]').get_attribute('aria-label')
 p.evaluate('''const key="rustfish.three.v1"; const data=JSON.parse(localStorage.getItem(key)); data.history.push({i:40,j:30});localStorage.setItem(key,JSON.stringify(data))''')
 p.reload();assert 'Партия восстановлена' in p.locator('[role=dialog]').inner_text()
 cmd('cancel');assert p.locator('.moves3 span').count()==2
 cmd('undo');tap(11);tap(31);tap(40);tap(31)
 assert p.locator('.moves3 span').last.inner_text()=='a4×b5'
 cmd('plus');cmd('ok')
 tap(64);assert p.locator('.swap').count()==4
 tap(74);assert '⇄' in p.locator('.moves3').inner_text()
 p.reload();assert 'Ферзь' in p.locator('[data-square="64"]').get_attribute('aria-label')
 cmd('undo');tap(71);tap(11);assert '×' in p.locator('.moves3').inner_text()
 cmd('undo');tap(78);tap(58);cmd('undo')
 p.evaluate('''localStorage.setItem("rustfish.three.v1",JSON.stringify({bot:false,flip:false,history:[{i:71,j:50}]}))''')
 p.reload();assert 'Конь' in p.locator('[data-square="50"]').get_attribute('aria-label')
 cmd('plus');cmd('ok');assert 'Пушка' in p.locator('[data-square="71"]').get_attribute('aria-label')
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
