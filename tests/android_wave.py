"""Run on a test emulator with the default playlist. No media or cloud account required."""
import argparse
from pathlib import Path
import time
import android_smoke as ui

def open_app(key):
    ui.adb("shell", "am", "start", "-W", "-n", ui.PACKAGE+"/.Home",
           "--activity-clear-top", "--activity-single-top",
           "-a", ui.PACKAGE+".OPEN", "--es", "module", key)

def require(nodes,name):
    assert any(ui.label(n)==name for n in nodes),name

def session(state):
    for _ in range(8):
        dump=ui.adb("shell","dumpsys","media_session").decode(errors="replace")
        for block in dump.split("Wintr Wave dev.wintr.suite/Wintr Wave")[1:]:
            playback=block.partition("state=PlaybackState")[2][:240]
            name=block.partition("description=")[2].partition(", Wintr Wave")[0]
            if name and ("state="+str(state)+",") in playback:
                print("PASS media", state, name, flush=True)
                return name
        time.sleep(1)
    raise RuntimeError("Unexpected Wave session state")

def wave_test():
    open_app("dev.wintr.suite.Notebook")
    notes=ui.snapshot("notes13",ui.DOCK)
    x,y=ui.center(notes,ui.DOCK)
    ui.adb("shell","input","swipe",x,y,x,y,900)
    menu=ui.snapshot("music_menu","Воспроизвести")
    ui.tap(menu,"Воспроизвести")
    try:
        first=session(3)
        ui.adb("shell","input","keyevent","KEYCODE_MEDIA_PAUSE")
        assert session(2)==first
        ui.adb("shell","input","keyevent","KEYCODE_MEDIA_NEXT")
        assert session(3)!=first
    finally:
        ui.adb("shell","input","keyevent","KEYCODE_MEDIA_STOP")

def chess_test():
    open_app("dev.rustfish.chess.MainActivity")
    board=ui.snapshot("chess13",ui.DOCK)
    ui.tap(board,"＋  Партия")
    menu=ui.snapshot("game_menu","Сохранённые партии")
    ui.tap(menu,"Сохранённые партии")
    slots=ui.snapshot("slots","Сохранённые партии")
    empty=next(ui.label(n) for n in slots if ui.label(n).startswith("№ ") and "Сохранить сюда" in ui.label(n))
    ui.tap(slots,empty)
    confirmation=ui.snapshot("save_slot","Сохранить")
    ui.tap(confirmation,"Сохранить")
    board=ui.snapshot("after_save",ui.DOCK)
    ui.tap(board,"＋  Партия")
    menu=ui.snapshot("new_game","Сохранённые партии")
    ui.tap(menu,"Сохранённые партии")
    saved=ui.snapshot("saved","Сохранённые партии")
    changed=next(ui.label(n) for n in saved if ui.label(n).startswith(empty.split("·")[0]))
    assert changed!=empty
    ui.tap(saved,changed)
    reload=ui.snapshot("restore_slot","Продолжить")
    ui.tap(reload,"Продолжить")
    board=ui.snapshot("restored_game",ui.DOCK)
    require(board,"Шахматная доска")

if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--out",type=Path,default=Path("build/qa13"))
    p.add_argument("--chess",action="store_true",help="Save an additional copy of the active game in a free slot")
    args=p.parse_args()
    ui.out=args.out
    ui.out.mkdir(exist_ok=True,parents=True)
    if args.chess:
        chess_test()
    else:
        wave_test()
