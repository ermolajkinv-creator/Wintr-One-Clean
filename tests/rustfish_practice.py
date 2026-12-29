"""Integration tests for practice and review, using the Rustfish engine."""


def check_practice(page, init, flush, tap, event, snap):
    run = page.evaluate
    line = 'e2e4 c7c5 f1c4 e7e5 d1f3 b7b5 f3f7'
    state = 'JSON.stringify([moves,fen,notation,side,flip,focus,report,legal])'

    def load(saved='e2e4 c7c5', side=2):
        page.reload()
        event('init', dict(init, line=saved, side=side))
        flush()

    def sq(name):
        return page.locator('#drillBoard [data-sq="'+name+'"]')

    def move(uci):
        sq(uci[:2]).tap()
        sq(uci[2:4]).tap()
        if len(uci) == 5:
            tap('upgrade:'+uci)
        flush()

    def fits():
        assert run("""['drillBoard','drillPanel'].every(k=>{
            const b=$(k).getBoundingClientRect();
            return b.left>=-1 && b.right<=innerWidth+1 && b.top>=-1 && b.bottom<=innerHeight+1
        })"""),run("[innerWidth,innerHeight,$('drillPanel').getBoundingClientRect().toJSON()]")

    page.set_viewport_size(dict(width=390, height=844))
    run('localStorage.clear()')
    load()
    original = run(state)
    tap('practice')
    snap('tasks')
    tap('course')
    flush()
    fits()
    move('e5e6')
    assert 'ещё раз' in page.inner_text('#drillPanel')
    tap('clue')
    assert page.locator('#drillBoard .hint').count() == 1
    tap('clue')
    assert page.locator('#drillBoard svg').count() == 1
    snap('practice')
    sq('e5').drag_to(sq('d6'))
    flush()
    assert page.locator('#drillBoard [data-man="d5"]').count() == 0
    assert 'Верно' in page.inner_text('#drillPanel')
    page.set_viewport_size(dict(width=860, height=412))
    tap('advance')
    flush()
    fits()
    assert 'Ход чёрных' in page.inner_text('#drillPanel')
    assert sq('a8').bounding_box()['x'] > sq('h8').bounding_box()['x']
    sq('d4').tap()
    assert 'capture' in sq('e3').get_attribute('class')
    snap('drill-wide')
    sq('e3').tap()
    flush()
    page.set_viewport_size(dict(width=320, height=640))
    for uci in 'b7a8q e1g1 e1c1 b1c3 b1c3 g5f7 c4f7 c3d5 f3f7 d8h4'.split():
        tap('advance')
        flush()
        fits()
        move(uci)
        assert 'Верно' in page.inner_text('#drillPanel'),uci
        fits()
    tap('advance')
    assert '11 из 12' in page.inner_text('#modal')
    tap('endDrill')
    assert run(state) == original
    load()
    assert run("get('lessonsV1')") == {str(i): 1 if i == 0 else 2 for i in range(12)}
    tap('practice')
    tap('repeat')
    flush()
    tap('pass')
    flush()
    assert 'Ответ' in page.inner_text('#drillPanel')
    tap('advance')
    assert 'Пропущено · 1' in page.inner_text('#modal')
    tap('restartDrill')
    flush()
    move('e5d6')
    assert run("get('lessonsV1')[0]") == 2
    event('back', {})
    assert run(state) == original
    tap('practice')
    tap('lesson:5')
    event('back', {})  # A delayed snapshot after exit must not affect the live game.
    flush()
    assert run(state) == original and not run('Practice.active()')
    page.set_viewport_size(dict(width=390, height=844))
    # A tap on a8 must not dismiss the promotion picker on the main board either.
    load('a2a4 h7h5 a4a5 h5h4 a5a6 h4h3 a6b7 h3g2')
    for cell in ('b7', 'a8'):
        page.locator('#board [data-sq="'+cell+'"]').tap()
    tap('promote:b7a8r')
    flush()
    assert run("moves.at(-1)==='b7a8r'")
    load(line)
    tap('review')
    flush()
    assert run("focus===6 && report[5].grade==='blunder'")
    original = run(state)
    tap('analysis')
    snap('summary')
    tap('mistakes')
    flush()
    snap('retry')
    move(run('report[5].best'))
    assert 'Верно' in page.inner_text('#drillPanel')
    tap('endDrill')
    assert run(state) == original
    load(line, 0)
    tap('review')
    flush()
    assert run('focus') == 5
    tap('analysis')
    assert not page.locator('[data-do="inspect:5"]').count()
    tap('inspect:4')
    assert run('focus') == 5
    print('PASS 12 drills, both en passant captures, promotion, hints, skip, retry, progress, live game, review by side')
