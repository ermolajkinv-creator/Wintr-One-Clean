"""Run with Wintr One installed on a test emulator. Uses adb's ANDROID_SERIAL.
Exercises the actual Home -> chess -> Home -> notebook path without starting a game.
A sample note is created if --write-note is specified. Screenshots remain local.
"""
import argparse
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = "dev.wintr.suite"
DOCK = "В каталог Wintr One"


def adb(*args):
    return subprocess.check_output(["adb", *map(str, args)], timeout=100)


def label(node):
    return node.get("text") or node.get("content-desc", "")


def snapshot(name, expect):
    time.sleep(1.3)
    for _ in range(3):
        data = adb("exec-out", "uiautomator", "dump", "/dev/tty")
        if b"</hierarchy>" in data:
            data = data.partition(b"</hierarchy>")[0] + b"</hierarchy>"
            nodes = [n for n in ET.fromstring(data).iter("node") if n.get("package")==PACKAGE]
            if any(label(n).casefold() == expect.casefold() for n in nodes):
                (out / (name+".xml")).write_bytes(data)
                (out / (name+".png")).write_bytes(adb("exec-out", "screencap", "-p"))
                print("PASS", name, expect, flush=True)
                return nodes
        time.sleep(2)
    raise RuntimeError(f"{name}: missing {expect!r}")


def center(nodes, item):
    n = next(n for n in nodes if label(n).casefold() == item.casefold())
    l,t,r,b = map(int, re.findall(r"\d+", n.get("bounds")))
    return (l+r)//2, (t+b)//2


def tap(nodes, item):
    adb("shell", "input", "tap", *center(nodes,item))


def check_drag():
    def open_module(name, shot):
        adb("shell", "am", "start", "-W", "--activity-clear-top",
            "--activity-single-top", "-n", PACKAGE+"/.Home",
            "-a", PACKAGE+".OPEN", "--es", "module", PACKAGE+"."+name)
        return snapshot(shot, DOCK)

    original = open_module("SteamDesk", "steam")
    assert any(label(n) == "Мои игры" for n in original)
    x, y = center(original, DOCK)
    # Derive the drag from the focused app's actual UI hierarchy.
    def bounds(node):
        return list(map(int, re.findall(r"\d+", node.get("bounds"))))
    width = max(bounds(n)[2] for n in original)
    height = max(bounds(n)[3] for n in original)
    target = width // 5 if x > width//2 else width*4//5
    adb("shell", "input", "swipe", x, y, target, height//2, 430)
    moved = snapshot("drag", DOCK)
    nx, ny = center(moved, DOCK)
    assert (nx-width//2)*(x-width//2) < 0
    tap(moved, DOCK)
    snapshot("after_drag", "Игры")
    reopened = open_module("Notebook", "reopened")
    rx, ry = center(reopened, DOCK)
    assert abs(rx-nx) <= 2 and abs(ry-ny) <= 2
    adb("shell", "input", "swipe", rx, ry, x, y, 430)
    restored = snapshot("restored", DOCK)
    assert abs(center(restored, DOCK)[0] - x) <= 2
    tap(restored, DOCK)
    snapshot("done", "Приложения")


def run(write_note):
    adb("shell", "am", "start", "-W", "--activity-clear-top", "--activity-single-top", "-n", PACKAGE+"/.Home")
    home = snapshot("catalog", "Игры")
    tap(home, "Игры")
    games = snapshot("games", "Rustfish")
    tap(games, "Rustfish")
    board = snapshot("chess", DOCK)
    assert any(label(n) == "Шахматная доска" for n in board)
    x,y = center(board, DOCK)
    adb("shell","input","swipe",x,y,x,y,900)
    menu = snapshot("quick", "＋   Быстрая заметка")
    if write_note:
        tap(menu, "＋   Быстрая заметка")
        edit = snapshot("draft", "Сохранить")
        adb("shell","input","text","WintrSmoke")
        tap(edit,"Сохранить")
    else:
        tap(menu, "Закрыть меню")
    board = snapshot("resumed", DOCK)
    tap(board, DOCK)
    returned = snapshot("return", "Игры")
    assert any(label(n) == "Rustfish" for n in returned)
    tap(returned, "Приложения")
    apps = snapshot("apps", "Блокнот")
    tap(apps, "Блокнот")
    notes = snapshot("notes", "WintrSmoke" if write_note else "＋   Новая заметка")
    tap(notes, DOCK)
    snapshot("return_apps", "Приложения")


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--write-note", action="store_true")
    p.add_argument("--out",type=Path,default=Path("build/qa"))
    p.add_argument("--drag", action="store_true", help="Check W in Steam and Notebook")
    args=p.parse_args()
    out=args.out
    out.mkdir(parents=True,exist_ok=True)
    run(args.write_note)
    if args.drag:
        check_drag()
