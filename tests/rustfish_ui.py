"""Headless WebView bridge with a real Rustfish process and a stub LocalMind."""
import os, json, shutil, subprocess
from pathlib import Path
from playwright.sync_api import sync_playwright
root=Path(__file__).resolve().parents[1]
assets=root/'app/src/main/assets/rustfish'
exe=os.getenv('RUSTFISH',str(root/'Rustfish/target/release/rustfish'))
with sync_playwright() as pw:
    browser=pw.chromium.launch(executable_path=shutil.which("chromium"),args=['--no-sandbox','--disable-dev-shm-usage'])
    page=browser.new_page(viewport={'width':412,'height':831},has_touch=True,is_mobile=True)
    errors=[]
    page.on('pageerror',lambda e: errors.append(str(e)))
    page.route('https://rustfish.winter.invalid/**',lambda r:r.fulfill(path=assets/r.request.url.split('/')[-1]) if '/pieces/' not in r.request.url else r.fulfill(path=assets/'pieces'/r.request.url.split('/')[-1]))
    page.route('https://rustfish.winter.invalid/terrafont.css',lambda r:r.fulfill(path=assets.parent/'typography/terra.css'))
    from rustfish_cats import cat_images, check_cats
    cat_images(page, assets)
    page.add_init_script('window.events=[];window.Rustfish={request:(k,s)=>events.push([k,JSON.parse(s)])}')
    page.goto('https://rustfish.winter.invalid/index.html')
    page.set_default_timeout(3200)
    run=page.evaluate
    def snap(k):
        page.wait_for_timeout(300)
        if os.getenv('SNAPS'):page.screenshot(path=str(Path(os.environ['SNAPS'])/('chess-'+k+'.png')))
    def tap(k):page.locator('button[data-do="'+k+'"]:visible').last.tap()
    def event(k,d):run('([k,d])=>receive(k,d)',[k,d])
    def flush():
        for _ in range(10):
            tasks=run('events.splice(0)')
            if not tasks:break
            for k,d in tasks:
                if k=='engine':
                    cmd='position startpos moves '+d['line']+'\n'
                    if d['op']=='think':cmd+='go level '+str(d['level'])
                    if d['op']=='snapshot':cmd+='snapshot'
                    if d['op']=='review':cmd='review '+str(d['depth'])+' '+d['line']
                    runner=[exe]
                    if d.get("engine","rustfish")!="rustfish":
                        runner += ["--engine",d["engine"],d.get("address","")]
                        if d['op']=='probe':cmd='probe'
                        if d['op']=='think':cmd='think '+str(d['level'])+' '+d['line']
                    rows=subprocess.check_output(runner,input=cmd+'\nquit\n',text=True).splitlines()
                    for row in rows:
                        if not row.startswith('info '):event('row',dict(id=d['id'],text=row))
        assert not errors,errors
    engines=os.getenv('UCI_ENGINES','plentychess,stockfish,reckless,berserk,obsidian,viridithas,cinder,lc0,koivisto,ethereal,weiss,smallbrain').split(',') if os.getenv('UCI_TEST') else []
    init=dict(line='',side=0,level=5,flip=False,palette=0,coords=True,engines=engines)
    event('init',init)
    flush()
    assert run("document.querySelectorAll('.man').length")==32
    snap('start')
    tap('settings');tap('engines');snap('engines')
    for query,key in [('kOiVi','koivisto'),('  Ethereal ','ethereal'),('Weiss','weiss'),('SB','smallbrain'),('Lc0','lc0'),('torch','torch')]:
        page.fill('#engineFilter',query)
        matches=page.locator('.engines button:visible')
        assert matches.count()==1 and matches.first.get_attribute('data-do')=='chooseEngine:'+key,query
    page.fill('#engineFilter','missing-engine')
    assert page.is_visible('#noEngine') and not page.is_visible('.engineGroup')
    page.fill('#engineFilter','')
    assert not page.is_visible('#noEngine') and page.locator('.engines button:visible').count()==14
    tap('chooseEngine:torch')
    page.fill('#endpoint','1.2.3.4:80');tap('connect')
    assert run("pending===null && activeEngine==='rustfish'")
    page.fill('#endpoint','127.0.0.1:5000');tap('connect')
    event('problem',dict(id=run("gen"),text="Нет связи"))
    assert run("activeEngine==='rustfish'")
    run('events.length=0');tap('engines');tap('dismiss')
    for engine in engines:
        tap('settings');tap('engines');tap('chooseEngine:'+engine);flush()
        assert run('activeEngine')==engine
        tap('hint');flush()
        assert run("legal.includes(hint)"), (engine,run("hint"),run("pending"))
        print("PASS hint",engine,run("hint"))
    if engines:
        page.reload();event('init',init);flush()
        assert run('activeEngine')==engines[-1]
        tap('settings');tap('engines');tap('chooseEngine:rustfish');flush()
        print("PASS real engines, legal hints, selection persistence and Torch failure")
    tap('bots');snap('bots');tap('create')
    page.fill('#nickname','Феликс')
    run("$('level').value='2';$('level').oninput()")
    tap('photo')
    event('photo',dict(image=run("document.createElement('canvas').toDataURL('image/jpeg')")))
    tap('saveBot')
    assert run('draft.name==="Феликс" && draft.level===2 && !!draft.photo')
    tap('new');flush()
    def square(s):return page.locator('[data-sq="'+s+'"]')
    square('e2').drag_to(square('e4'));flush()
    assert run("moves[0]==='e2e4' && moves.length===2 && player.name==='Феликс'")
    tap('undo');flush();assert run('moves.length===0')
    tap('bots');tap('pick:duo');tap('new');flush()
    for move in 'e2e4 c7c5 f1c4 e7e5 d1f3 b7b5 f3f7'.split():
        square(move[:2]).tap();square(move[2:]).tap();flush()
    assert run("status==='mate'")
    page.wait_for_timeout(500);tap('review');flush()
    assert run("focus===6 && report[5].grade==='blunder' && report[6].san==='Qxf7#'")
    snap('review')
    tap('variation');assert page.locator('#board svg').count()
    tap('variation');tap('next');tap('prev');tap('coach')
    # Optionally use the actual serialized Kotlin catalogue from CoachModesTest.
    built_in=dict(id='explain',title='Объяснить тему',command='/study',instruction='Объясни тему простыми словами.',custom=False)
    own=dict(id='abc',title='Тренер по тактике',command='/тренер-по-тактике',instruction='Найди угрозу мата.',custom=True)
    modes=json.loads(Path(os.environ['LOCALMIND_MODES']).read_text()) if os.getenv('LOCALMIND_MODES') else [built_in,own]
    mine=next(m for m in modes if m['id']=='abc')
    assert run("events.some(x=>x[0]==='coachModes')")
    event('coachModes',dict(modes=modes))
    page.fill('#prompt','Моя инструкция')
    tap('modes');snap('modes')
    page.fill('#modeSearch','/stuDy')
    tap('useMode:0')
    assert page.input_value('#prompt')==modes[0]['instruction']
    tap('modes');tap('useMode:manual')
    assert page.input_value('#prompt')=='Моя инструкция'
    tap('modes');page.fill('#modeSearch','Тактике')
    assert page.locator('.modeRow:visible').count()==1
    page.locator('.modeRow:visible').tap()
    assert page.input_value('#prompt')==mine['instruction']
    snap('coach')
    tap('one')
    req=run('events.at(-1)[1]')
    assert req['turns'][0].startswith(mine['instruction']+'\nОценки Rustfish')
    assert 'Позиция до хода' in req['turns'][0] and 'Моя инструкция' not in req['turns'][0]
    assert page.is_disabled('#prompt') and page.is_disabled('#modeChoice')
    event('response',dict(id=req['id'],text='Ответ',done=True))
    assert not page.is_disabled('#prompt')
    event('mind',dict(model='Модель на устройстве'))
    assert run("events.at(-1)[0]==='coachModes'")
    long_prompt='Длинный промпт'.ljust(8000,'я')
    updated=dict(mine,title='Тренер <b>2</b>',command='/тренер-2',instruction=long_prompt)
    event('coachModes',dict(modes=[updated,built_in]))
    assert page.input_value('#prompt')==long_prompt
    assert updated['title'] in page.inner_text('#modeChoice') and not page.is_visible('#answer')
    tap('full');req=run('events.at(-1)[1]')
    assert req['turns'][0].startswith(long_prompt+'\nОценки Rustfish') and len(req['turns'][0])<=12000
    assert 'Qxf7# best' in req['turns'][0]
    tap('stopCoach')
    page.fill('#prompt','Локальная копия')
    assert run("get('coachMode')==='' && get('prompt')==='Локальная копия'")
    tap('modes');tap('useMode:0')
    assert page.input_value('#prompt')==long_prompt and run("get('coachMode')==='abc'")
    # Simulate a long report and check the same instruction on every chunk.
    run("window.origReport=report;window.origMoves=moves; report=Array.from({length:140},(_,i)=>({...origReport[i%7],n:i+1})); moves=Array(140).fill('e2e4')")
    tap('full')
    assert run('queue.length>0')
    while run('running'):
        part=run('events.at(-1)[1]')
        assert part['turns'][0].startswith(long_prompt+'\nОценки Rustfish') and len(part['turns'][0])<=12000
        event('response',dict(id=part['id'],text='Ответ',done=True))
    run('report=origReport;moves=origMoves')
    event('coachModes',dict(modes=[built_in]))
    assert page.input_value('#prompt')=='Локальная копия' and run("get('coachMode')===''")
    print('PASS LocalMind mode picker, prompts for one move and full game, 8000 characters, rename, copy, deletion')
    page.fill('#prompt','Проверь защиту поля f7.')
    tap('full');ask=run("events.at(-1)[1]")
    assert all(t in ask['turns'][0] for t in ['f7.', '1.e4','b5 blunder','Qxf7# best'])
    event('response',dict(id=ask['id'],text='Тест',done=True))
    assert page.inner_text('#answer')=='Тест'
    tap('one');assert run("events.at(-1)[1].turns[0].includes('Позиция до хода')")
    tap('stopCoach');tap('dismiss')
    for engine in engines:
        tap('settings');tap('engines');tap('chooseEngine:'+engine);flush()
        assert run('activeEngine')==engine and run("report.length===7 && moves.length===7")
        assert run("report[5].grade==='blunder' && report[6].san==='Qxf7#'")
        tap('coach');tap('full')
        assert run("events.at(-1)[1].turns[0].includes('Оценки '+engineName()+',')")
        tap('stopCoach');tap('dismiss')
        print('PASS review and prompt with',engine)
    tap('closeReview')
    tap('bots');tap('pick:r5');tap('seat:1');tap('new');flush()
    assert run('flip && moves.length===1 && side===1')
    page.set_viewport_size(dict(width=860,height=412));snap('landscape')
    tap('settings');tap('coach');event('coachModes',dict(modes=[mine]))
    tap('modes');tap('useMode:0')
    page.reload();event('init',init);flush()
    tap('settings');tap('coach')
    assert page.is_disabled('#prompt')
    event('coachModes',dict(modes=[mine]))
    assert page.input_value('#prompt')==mine['instruction']
    assert not errors,errors
    print('PASS drag, custom bot + avatar, undo, local game, mate, complete report, alternative, LocalMind payload, black side')
    from rustfish_chat import check_chat
    check_chat(page,init,flush,tap,event,square,snap,modes)
    assert not errors,errors
    from rustfish_practice import check_practice
    check_practice(page,init,flush,tap,event,snap)
    assert not errors,errors
    from rustfish_club import check_club
    check_club(page,init,flush,tap,event,snap,exe)
    assert not errors,errors
    check_cats(page,init,flush,tap,event,snap)
    assert not errors,errors
    from rustfish_school import check_school
    check_school(page,init,flush,tap,event,snap)
    assert not errors,errors
    browser.close()
