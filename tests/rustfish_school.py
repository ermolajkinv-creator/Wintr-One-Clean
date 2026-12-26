"""Interact with the lesson boards through the same events as the Android WebView."""
def check_school(page, init, flush, tap, event, snap):
    run=page.evaluate
    page.set_viewport_size(dict(width=390,height=844))
    run("localStorage.clear()")
    page.reload()
    event("init",dict(init,side=2,line="e2e4 d7d5"))
    flush()
    state='JSON.stringify([fen,moves,legal,notation,side,flip,report,focus])'
    original=run(state)
    def cell(a):
        return page.locator('#studyBoard [data-sq="'+a+'"]')
    def move(frm,to):
        cell(frm).tap()
        cell(to).tap()
    def fits():
        assert run("""['teacher','studyBoard'].every(id=>{
          const b=$(id).getBoundingClientRect();
          return b.left>=-1&&b.right<=innerWidth+1&&b.bottom<=innerHeight+1&&b.top>=0
        })"""),run("[innerWidth,innerHeight,$('teacher').getBoundingClientRect().toJSON()]")
    tap('settings');tap('danger');tap('dismiss')
    assert page.locator('#board .attacked[data-sq=e4]').count()==1
    tap('learn')
    assert page.locator('.exercise').count()==18
    snap('school')
    tap('studySave:wall');tap('studyFilter:star')
    assert page.locator('.exercise').count()==1
    tap('studyGo:wall')
    assert page.locator('#studyBoard .covered').count()==3
    fits();snap('wall')
    tap('studyHint');tap('studyHint')
    assert page.locator('#studyBoard svg').count()==1
    snap('hint')
    cell('a8').tap()
    assert 'Мат!' in page.inner_text('#teacher')
    tap('studyUndo')
    cell('a7').drag_to(cell('a8'))
    assert 'Мат!' in page.inner_text('#teacher')
    tap('studyNext')
    move('f5','g6')
    page.wait_for_function("()=>document.querySelector('#studyBoard [data-man=g8]')!==null")
    move('a7','a8')
    assert 'Мат!' in page.inner_text('#teacher')
    tap('studyNext')
    page.set_viewport_size(dict(width=844,height=390));fits();snap('fold')
    tap('studyFlip');move('a6','a7');tap('studyUndo')
    page.wait_for_timeout(480)
    assert page.locator('#studyBoard [data-man=a6]').count()==1
    event('back',{});tap('studyFilter:hard')
    assert page.locator('.exercise').count()==1
    tap('studyFilter:all')
    page.set_viewport_size(dict(width=320,height=640))
    tap('studyGo:rook');fits();move('b2','c2')
    assert 'другая' in page.inner_text('#teacher')
    tap('studyGuide')
    assert "прямой" not in page.inner_text('#teacher p') and "вертикали" in page.inner_text('#teacher p')
    tap('studyHint');tap('studyHint');move('b2','b5')
    assert 'Верно!' in page.inner_text('#teacher')
    tap('studyAgain');move('b2','b5')
    assert run("get('schoolV1').scores.rook")==2
    for key,answer in run("Object.entries(SchoolPositions).map(([k,v])=>[k,Object.keys(v.answers)[0]])"):
        tap('schoolBack');tap('studyGo:'+key);fits()
        move(answer[:2],answer[2:])
        assert 'Верно!' in page.inner_text('#teacher'), key
    tap('schoolBack');tap('studyGo:avoid')
    move('a7','f7')
    assert 'Пат' in page.inner_text('#teacher')
    tap('studyUndo');tap('schoolBack')
    tap('studyGo:box');move('d4','g7')
    page.wait_for_function("()=>document.querySelector('#teacher').textContent.includes('Ничья')")
    assert 'забрал' in page.inner_text('#teacher')
    tap('studyUndo');tap('schoolClose')
    assert run(state)==original
    assert run("get('schoolV1').scores.support") == 2
    for size in [(360,720),(412,831),(768,823),(915,412)]:
        page.set_viewport_size(dict(width=size[0],height=size[1]))
        tap('learn');tap('studyFree:R');fits()
        squares=run("Array.from(document.querySelectorAll('#studyBoard .man'),x=>x.dataset.man)")
        tap('studyAgain')
        assert run("Array.from(document.querySelectorAll('#studyBoard .man'),x=>x.dataset.man)")==squares
        tap('schoolBack');tap('studyFree:Q');fits();tap('studyZones');tap('schoolClose')
    assert run(state)==original
    page.set_viewport_size(dict(width=390,height=844))
    page.reload()
    event("init",dict(init,side=2,line="e2e4 d7d5"));flush()
    tap('learn');tap('studyFilter:star')
    assert page.locator('.exercise').count()==1
    assert run("get('schoolV1').scores.support") == 2
    tap('schoolClose')
    tap('practice');tap('learn');tap('studyTasks')
    assert 'Тренировка' in page.inner_text('#caption')
    tap('dismiss')
    print("PASS 18 lessons, live position, hints, rook and queen, mate, draw, review, undo, layouts and bookmarks")
