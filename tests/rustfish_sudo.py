"""SUDO visits in Chromium using the project's actual Rustfish engine.
Run after building Rustfish for the host, or set RUSTFISH to that binary.
"""
import os
from pathlib import Path
import shutil
import subprocess
from playwright.sync_api import sync_playwright
from rustfish_cats import cat_images

root=Path(__file__).resolve().parents[1]
assets=root/'app/src/main/assets/rustfish'
exe=os.getenv('RUSTFISH',str(root/'Rustfish/target/release/rustfish'))
origin='https://rustfish.winter.invalid/'
cases=[
    ('mio','Мио',1,'e7e6','win','e2e4 e7e5 f1c4 b8c6 d1f3 b7b5 f3f7'),
    ('aki','Аки',3,'d7d5','loss','f2f3 e7e5 g2g4 d8h4'),
    ('rin','Рин',5,'g7g6','draw','g1f3 g8f6 f3g1 f6g8 g1f3 g8f6 f3g1 f6g8'),
    ('yuna','Юна',4,'c7c5','win','e2e4 e7e5 f1c4 b8c6 d1f3 b7b5 f3f7'),
]

with sync_playwright() as pw:
    browser=pw.chromium.launch(executable_path=shutil.which("chromium"),args=['--no-sandbox','--disable-dev-shm-usage'])
    page=browser.new_page(viewport={'width':390,'height':825},has_touch=True,is_mobile=True)
    page.set_default_timeout(3700)
    errors=[]
    page.on('pageerror',lambda e: errors.append(str(e)))
    def asset(route):
        path=route.request.url.removeprefix(origin)
        if path in ('girls.png','rin.png','yuna.png'): return route.fulfill(path=assets.parent/'sudo/art'/path)
        if path=='terrafont.css': return route.fulfill(path=assets.parent/'typography/terra.css')
        route.fulfill(path=assets/path)
    page.route(origin+'**',asset)
    cat_images(page,assets)
    page.add_init_script('window.events=[];window.Rustfish={request:(k,s)=>events.push([k,JSON.parse(s)])}')
    run=page.evaluate
    actions=[]
    def engine(cmd):
        rows=subprocess.check_output([exe],input=cmd+'\nquit\n',text=True).splitlines()
        return next(s for s in rows if s.startswith(('state|','bestmove ')))
    def flush():
        for _ in range(16):
            events=run('events.splice(0)')
            if not events:break
            for k,d in events:
                actions.append((k,d))
                if k!='engine': continue
                assert d['engine']=='rustfish'
                option='snapshot' if d['op']=='snapshot' else 'go level '+str(d['level'])
                response=engine('position startpos moves '+d['line']+'\n'+option)
                run('d=>receive("row",d)',dict(id=d['id'],text=response))
        assert not errors,errors
    def open_board(opponent):
        page.goto(origin+'index.html')
        actions.clear()
        run('d=>receive("init",d)',dict(sudoOpponent=opponent,engines=[],line='d2d4 d7d5',side=0,
            level=4,flip=False,palette=0,coords=True))
        flush()
    def move(uci):
        for sq in [uci[:2],uci[2:4]]:
            page.locator('#board [data-sq="'+sq+'"]').tap()
        flush()
    def snap(key):
        if os.getenv('SNAPS'):
            page.screenshot(path=str(Path(os.environ['SNAPS'])/('chess-visit-'+key+'.png')))
    open_board(None)
    assert run('moves.join(" ")')=='d2d4 d7d5' and any(k=='save' for k,d in actions)
    saved=run('JSON.stringify(localStorage)')
    for key,name,level,reply,outcome,line in cases:
        open_board(key)
        assert run('[moves.length,player.name,level,side]')==[0,name,level,0]
        assert page.locator('#north .face.'+key).is_visible()
        assert page.locator('header [data-do="sudoExit"]').is_visible()
        assert run('lastAnswer()===player.hello')
        snap(key)
        move('e2e4')
        assert run('moves.join(" ")')=='e2e4 '+reply
        assert run('lastAnswer()===player.guide')
        move('g1f3')
        assert run('moves.length===4 && writable()')
        assert any(k=='engine' and d['op']=='think' and d['level']==level for k,d in actions)
        # Reproduce a known finish through the native engine, irrespective of the bot's last move.
        prior,last=line.rsplit(' ',1)
        before=engine('position startpos moves '+prior+'\nsnapshot')
        run('([line,state,last])=>{fen=state.split("|")[1];legal=state.split("|")[3].split(" ");moves=line.split(" ");play(last)}',[prior,before,last])
        flush()
        page.locator('#body [data-do="sudoExit"]').wait_for()
        assert run('lastAnswer()===player[Sudo.result()]')
        assert ('sudoResult',{'outcome':outcome}) in actions
        assert not any(k=='save' for k,d in actions)
        snap(key+'-end')
        page.locator('#body [data-do="sudoExit"]').tap()
        flush()
        assert ('exit',{}) in actions and run('JSON.stringify(localStorage)')==saved
        print('PASS',name,'opening, engine, result',outcome)
    open_board('bots')
    assert page.locator('#caption').text_content()=='Выбери соперника'
    page.locator('[data-do="pick:r1"]').tap()
    page.locator('[data-do="new"]').tap()
    flush()
    move('e2e4')
    assert run('player.id==="r1" && moves.length===2')
    page.locator('header [data-do="sudoExit"]').tap()
    flush()
    assert ('exit',{}) in actions and run('JSON.stringify(localStorage)')==saved
    assert not any(k=='sudoResult' and d['outcome']!='started' for k,d in actions)
    open_board('unknown')
    assert run('!Sudo.active && moves.join(" ")==="d2d4 d7d5"')
    print('PASS regular save, bot chooser, unfinished return and rejected guest')
    browser.close()
