"""On an Android test profile, verify game navigation in the signed suite.
Chess expects an existing game with at least one move. Cats changes display preferences.
"""
from pathlib import Path
import argparse
import time
import android_smoke as ui
from android_wave import open_app

def press(nodes, button, name, expect):
    ui.tap(nodes,button)
    return ui.snapshot(name,expect)

def cats():
    open_app("com.nachofarm.game.FarmActivity")
    try:
        farm=ui.snapshot("farm","Коты  ▾")
    except RuntimeError:
        intro=ui.snapshot("intro","Пропустить")
        farm=press(intro,"Пропустить","farm","Коты  ▾")
    card=press(farm,"Коты  ▾","card","‹  Ферма")
    if any(ui.label(n)=="2D" for n in card):
        card=press(card,"2D","card2D","3D")
    ui.tap(card,"3D")
    time.sleep(2)
    three=ui.snapshot("card3D","2D")
    next_cat=press(three,"›","another","2D")
    prev=press(next_cat,"‹","previous","2D")
    two=press(prev,"2D","flat","3D")
    press(two,"‹  Ферма","back","Коты  ▾")

def chess():
    open_app("dev.rustfish.chess.MainActivity")
    start=ui.snapshot("chess",ui.DOCK)
    menu=press(start,"＋  Партия","chessMenu","Просмотр по ходам")
    replay=press(menu,"Просмотр по ходам","replay","Доска просмотра")
    first=press(replay,"Старт","initial","Вперёд")
    assert any("Старт    ·    0 /" in ui.label(n) for n in first)
    step=press(first,"Вперёд","step","Готово")
    assert any("·    1 /" in ui.label(n) for n in step)
    restored=press(step,"Готово","return",ui.DOCK)
    assert [ui.label(n) for n in restored if "." in ui.label(n)]==[ui.label(n) for n in start if "." in ui.label(n)]

def phones():
    open_app("com.phonesimulator.game.MainActivity")
    start=ui.snapshot("phones","Обмен повторов")
    press(start,"Обмен повторов","exchange","Redmi Note   →   Google Pixel")

def melody():
    open_app("com.yulik.game.MainActivity")
    start=ui.snapshot("yulik",ui.DOCK)
    x,y=ui.center(start,ui.DOCK)
    ui.adb("shell","input","swipe",x,y,x,y,900)
    key="♫   Повтори мелодию Юлика"
    menu=ui.snapshot("yulikDock",key)
    pads=press(menu,key,"pads","Начать")
    ui.tap(pads,"Начать")
    time.sleep(2)
    ui.snapshot("repeat","Повторить мелодию")

if __name__=="__main__":
    tests={t.__name__:t for t in (cats,chess,phones,melody)}
    parser=argparse.ArgumentParser()
    parser.add_argument("game",choices=tests)
    parser.add_argument("--out",type=Path,default=Path("build/games"))
    args=parser.parse_args()
    ui.out=args.out
    ui.out.mkdir(exist_ok=True,parents=True)
    tests[args.game]()
