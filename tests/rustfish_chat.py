"""Rustfish vs human, using the real engine via the same adapter as rustfish_ui."""
import os
import subprocess
from pathlib import Path


def check_chat(page, init, flush, tap, event, square, snap, modes):
    run = page.evaluate
    page.set_viewport_size(dict(width=412, height=831))
    run("dismiss();localStorage.clear(); window.cache=[]; const base=Rustfish.request; Rustfish.request=(k,s)=>{cache.push([k,JSON.parse(s)]);base(k,s)};void 0")

    def req():
        for _ in range(100):
            if run("!!live && live.sent"): break
            page.wait_for_timeout(30)
        assert run("!!live && live.sent"), run("[talkLog,live,cache.slice(-3)]")
        item = run("cache.filter(e=>e[0]==='ask').at(-1)[1]")
        assert item["id"] < 0 and len(item["turns"]) == 1
        assert len(item['turns'][0]) <= 12000
        return item

    def reply(item, text, done=True, error=False):
        event("response", dict(id=item['id'], text=text, done=done, error=error))

    def submit(text):
        page.fill('#question', text)
        page.press('#question', 'Enter')

    # The next legal move is a real en passant, taken by the human.
    run("modeId='';voiceOn=false;frequency='moments';resetCoach()")
    event('init',dict(init,line='e2e4 a7a6 e4e5 d7d5'))
    event('mind',dict(model='Модель на устройстве'))
    flush()
    square('e5').tap()
    square('d6').tap()
    flush()
    first=req()
    text=first['turns'][0]
    assert 'en passant' in text and 'снята пешка d5' in text and 'exd6' in text
    assert run('fen') in text and run("moves.length===6 && writable()")
    assert run("talkLog.some(t=>t.role==='fact' && t.text.includes('на проходе'))")
    reply(first,"Ты успел",False)
    assert 'Ты успел' in page.inner_text('#bubble')
    reply(first,'Ты поймал мою пешку на проходе! Ещё один ход, и шанс бы исчез.')
    snap("comment")
    tap('talk')
    tap('voice')
    assert run("cache.at(-1)[0]==='speak'")
    submit('Почему я смог взять пешку?')
    q=req()
    assert 'Почему я смог взять пешку?' in q['turns'][0] and 'шанс бы исчез' in q['turns'][0]
    reply(q,'Я сыграл d7–d5, а твоя пешка уже стояла на e5. Поэтому ты мог сразу взять её на d6.')
    snap('chat')
    tap('chatHint');flush()
    h=req()
    assert run('legal.includes(hint)') and run('hint') in h['turns'][0]
    assert page.locator('#board svg').count()==1
    assert 'Rustfish предлагает' in h['turns'][0]
    assert 'Последние ходы SAN' not in h['turns'][0]
    assert 'занимаешь центр' in run("hintFacts('d2d4')")
    assert 'развиваешь фигуру' in run("hintFacts('g1f3')")
    if os.getenv('LOCAL_REPLY'):
        live_text=subprocess.check_output(['bash',os.environ['LOCAL_REPLY'],h['turns'][0]],text=True,timeout=90)
        assert live_text.startswith('CPU_JNI_REPLY=') and live_text.split('=',1)[1].strip()
        Path(os.getenv('SNAPS','.')+'/local-reply.txt').write_text(live_text)
        print('PASS host LocalMind GGUF reply through JNI')
        raw=live_text.split('=',1)[1]
        reply(h,raw,False)
        expected=run("s=>cleanReply(s,live.instructions)", raw)
        if expected: assert page.text_content('#bubble .snippet')==expected
        else: assert '→' in page.text_content('#bubble .snippet')
    assert run("cleanReply(live.instructions.slice(0,68),live.instructions)===''")
    assert run(r"cleanReply('Шах!\nШах!\nШах!')==='Шах!'")
    spoken=run("cache.filter(e=>e[0]==='speak').length")
    reply(h,'Последние ходы SAN: 1. e4 a6 2. e5 d5 3. exd6 cxd6')
    assert run("cache.filter(e=>e[0]==='speak').length")==spoken
    assert '→' in page.inner_text('#bubble')
    tap('talk');tap('chatHint');flush()
    reply(req(),'Бери пешку с d5.')
    assert run("talkError.includes('другие поля') && !!hint")
    assert run("cache.filter(e=>e[0]==='speak').length")==spoken
    tap('talk');tap('explain');h=req();tap('dismiss')
    reply(h,'<img src=x onerror=alert(1)>')
    assert page.locator('#bubble .snippet img').count()==0
    tap('talk')
    tap('explain')
    stale=req()
    tap('dismiss');tap('undo');flush()
    reply(stale,'STALE')
    assert run("talkLog.length===0 && live===null && !hint && moves.length===4")
    assert 'STALE' not in page.inner_text('#bubble')
    tap('talk');tap('talkSetup');snap('talk-options')
    tap('frequency:quiet')
    event('voiceError',{})
    assert run("get('talkFrequency')==='quiet' && !get('talkVoice')")
    assert 'Выключена' in page.inner_text('[data-do="voice"]:visible')
    tap('dismiss');run('cache=[]')
    square('e5').tap();square('d6').tap();flush();page.wait_for_timeout(380)
    assert run("!cache.some(e=>e[0]==='ask')")
    tap('talk')
    submit('Помоги')
    reply(req(),'Выбери модель',error=True)
    assert page.locator('#thread [data-do="model"]').is_visible()
    tap('dismiss')
    tap('bots');tap('create')
    page.fill('#nickname','Бот-секрет')
    page.fill('#persona','Вежливо говори о пешках.')
    page.fill('#bio','Секретное описание')
    tap('saveBot');tap('new');flush()
    tap('talk')
    run("modeId='abc';modesReady=false")
    submit('Как начать?')
    assert run('live && !live.sent')
    event('coachModes',dict(modes=[dict(modes[0],id='abc',instruction='Свой режим'.ljust(8000,'Ж'))]))
    request=req()
    text=request['turns'][0]
    assert 'Вежливо говори о пешках.' in text and 'Свой режим' in text
    assert 'Бот-секрет' not in text and 'Секретное описание' not in text
    page.locator('#submitTalk').tap()
    assert run('!live')
    reply(request,'STALE')
    assert 'STALE' not in page.inner_text('#thread')
    for w,h in [(360,740),(320,620),(412,370),(860,412),(716,770)]:
        page.set_viewport_size(dict(width=w,height=h))
        page.wait_for_timeout(120)
        assert run("document.body.scrollWidth <= innerWidth && $('submitTalk').getBoundingClientRect().bottom<=innerHeight+1"), (w,h)
    tap('dismiss')
    tap('bots');tap('pick:duo');tap('new');flush()
    assert not page.is_visible('#bubble') and not page.is_visible('#openTalk')
    run("modeId='';frequency='all';cache=[]")
    event('init',dict(init,side=1,flip=True))
    flush()
    opening=req()
    assert 'Ты играешь в шахматы за белых' in opening['turns'][0]
    reply(opening,'Твой ход!')
    tap('talk');tap('talkSetup');tap('clearChat')
    assert run("!talkLog.length && !live")
    tap('dismiss')
    event('init',dict(init,side=1,flip=True,line='a2a3 e7e5 a3a4 e5e4 d2d4'))
    flush()
    assert run("legal.includes('e4d3') && hintFacts('e4d3').includes('снята пешка d4')")
    square('e4').tap();square('d3').tap();flush()
    assert 'снята пешка d4' in req()['turns'][0]
    print('PASS en passant both sides, streaming, followup, TTS events, legal hint, undo, clear, quiet, no model, persona, modes, layouts and duo')
