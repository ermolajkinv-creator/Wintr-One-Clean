"""Farm catalogue, independent opponent and coach, offline and LocalMind feedback."""
import os
import re
from pathlib import Path


def cat_images(page, assets):
    main = assets.parents[1]
    source = (main / 'java/com/nachofarm/farm/CatCatalog.java').read_text()
    cats = re.findall(r'new Cat\("([^"]+)", (?:R\.drawable\.(\w+)|0)\)', source)

    def serve(route):
        i = int(route.request.url.split('/')[-1])
        sprite = cats[i][1]
        if sprite:
            return route.fulfill(path=main/'res/drawable-nodpi'/(sprite+'.webp'))
        # Optionally use the actual render from Android's CatArt.
        if os.getenv('KOTIKI_RENDER'):
            return route.fulfill(path=Path(os.environ['KOTIKI_RENDER']) / (str(i)+'.png'))
        # Without Android, only simulate these eight URLs.
        route.fulfill(content_type='image/svg+xml', body='<svg xmlns="http://www.w3.org/2000/svg" width="48" height="48"/>')

    page.route('https://rustfish.winter.invalid/cats/*', serve)


def check_cats(page, init, flush, tap, event, snap):
    run = page.evaluate
    page.set_viewport_size(dict(width=390, height=844))
    run("""localStorage.clear();store('bots',[{id:'u42',level:1,name:'Миттенс',note:'Мой кот'}]);""")
    page.reload()
    event('init', init)
    flush()
    main = Path(__file__).resolve().parents[1]/'app/src/main'
    catalog = (main/'java/com/nachofarm/farm/CatCatalog.java').read_text()
    assert run('Kotiki.cats.map(c=>c.name)') == re.findall(r'new Cat\("([^"]+)"', catalog)
    assert run("new Set(allBots().map(b=>b.id)).size===46")
    assert run("Kotiki.cats.every(c=>Club.theme(c)===c && c.tip && c.hello && c.persona.includes(c.name) && c.level>=1 && c.level<=8 && c.lines.length===3)")
    tap('bots')
    assert page.is_visible('[data-do="pick:u42"]')
    tap('cats')
    assert page.locator('#catGrid .rival').count() == 25
    page.wait_for_function("[...document.querySelectorAll('#catGrid img')].every(i=>i.naturalWidth>0)")
    snap('cats')
    for w,h in [(320,640),(844,390),(390,844)]:
        page.set_viewport_size(dict(width=w,height=h))
        assert run("$('sheet').scrollWidth <= $('sheet').clientWidth")
    page.fill('#catSearch','такого нет')
    assert page.is_visible('#noCat')
    page.fill('#catSearch','На ПРОХОДЕ')
    assert page.locator('#catGrid .rival').count() == 2
    tap('pick:cat1')
    tap('new')
    flush()
    assert run("player.name==='Юлик' && !Kotiki.trainer()") and 'Мяу!' in page.inner_text('#bubble')
    tap('options')
    tap('coach')
    event('coachModes', dict(modes=[]))
    page.fill('#prompt','Мой разбор')
    tap('catCoaches')
    assert page.locator('#catGrid [data-do^="train:"]').count()==25
    snap('cat-trainers')
    tap('train:cat16')
    assert 'Кузя' in page.inner_text('.trainerChoice')
    assert page.input_value('#prompt')=='Мой разбор'
    tap('dismiss')
    page.reload()
    event('init',dict(init,level=3))
    flush()
    assert run("player.name==='Юлик' && Kotiki.trainer().name==='Кузя' && custom[0].name==='Миттенс'")
    tap('hint')
    flush()
    assert run("legal.includes(hint)") and 'Кузя' in page.inner_text('#catHint') and page.is_visible('#catHint')

    def move(uci):
        for square in (uci[:2], uci[2:4]):
            page.locator('#board [data-sq="'+square+'"]').tap()
        flush()

    snap('cat-hint')
    move('e2e4')
    assert not page.is_visible('#catHint')
    assert run("moves.at(-1)==='a7a6'")
    page.wait_for_timeout(330)
    assert run("live.instructions.includes('Юлик') && !live.instructions.includes('Кузя')")
    event('response', dict(id=run('live.id'), text='Нет модели', error=True, done=True))
    assert 'Сыграй e5' in page.inner_text('#bubble')
    move('e4e5')
    assert run("legal.includes('e5d6')")
    move('e5d6')
    assert run("notation[4]==='exd6'")
    tap('review')
    flush()
    assert 'Кузя' in page.inner_text('.catReview')
    tap('at:5')
    assert 'Взятие на проходе!' in page.inner_text('.catReview')
    snap('cat-review')
    tap('coach')
    event('coachModes',dict(modes=[]))
    tap('one')
    request=run('events.at(-1)[1]')
    prompt=request['turns'][0]
    assert 'Кузя' in prompt and 'Мой разбор' in prompt and 'Юлик' not in prompt and 'Позиция до хода' in prompt
    event('response',dict(id=request['id'],text='Ответ',done=True))
    tap('catCoaches')
    tap('train:none')
    assert not run("!!Kotiki.trainer()") and page.input_value('#prompt')=='Мой разбор'
    tap('dismiss')
    assert not page.locator('.catReview').count()
    tap('closeReview')
    tap('bots')
    tap('cats')
    tap('pick:cat19')
    tap('seat:1')
    tap('new')
    flush()
    move('d7d5')
    move('d5d4')
    assert run("legal.includes('d4e3')")
    move('d4e3')
    assert run("notation[5]==='dxe3'")
    tap('bots')
    tap('cats')
    tap('pick:cat24')
    tap('train:cat24')
    assert run("Kotiki.trainer().name==='Плюша' && player.name==='Снежка'")
    # Exercise every independent pairing as Black. White must make a legal book move.
    for i in range(25):
        run("""i=>{
            Kotiki.choose('cat'+((i+1)%25))
            selectBot('cat'+i)
            seat=1
            newGame()
        }""", i)
        flush()
        assert run("""i=>player.cat===i && Kotiki.trainer().cat===(i+1)%25 &&
                    moves.length===1 && moves[0]===player.lines[0][0] && humanTurn()""", i)
    print('PASS 25 Kotiki opponents and coaches, independent selection, persistence, search, game, en passant both sides, hints, review and LocalMind')
