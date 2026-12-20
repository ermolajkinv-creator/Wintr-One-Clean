#!/usr/bin/python3 -I
"""Install one per-user Linux entry. Android data lives outside replaceable files."""
from pathlib import Path
import os,subprocess,tempfile,shutil

HERE=Path(__file__).resolve().parent
DATA=Path(os.environ.get('XDG_DATA_HOME') or Path.home()/'.local/share')
APP=DATA/'wintr-one/launcher'
BIN=Path.home()/'.local/bin/wintr-one'
ICON=DATA/'icons/hicolor/scalable/apps/org.wintr.One.svg'
ENTRY=DATA/'applications/org.wintr.One.desktop'

def install():
    if os.getuid()==0:raise ValueError('Установи от своего имени, без sudo.')
    if not DATA.is_absolute() or any(c in str(APP) for c in '"$%\\\r\n\t`'):raise ValueError('Неподдерживаемый путь')
    cmd=f'/usr/bin/python3 -I "{APP}/wintr_one.py"'
    desktop=f"""[Desktop Entry]
Type=Application
Name=Wintr One
Comment=Приложения и игры Wintr One для Linux и Android
Exec={cmd}
Icon=org.wintr.One
StartupWMClass=org.wintr.One
Terminal=false
Categories=Utility;
Keywords=Wintr;One;Android;Rustfish;Wave;LocalMind;Винтр;Заметки;Игры;Шахматы;
Actions=Collection;Desk;Notes;Wave;

[Desktop Action Collection]
Name=Вся коллекция
Exec={cmd} catalog

[Desktop Action Desk]
Name=Wintr One Desk
Exec={cmd} desk

[Desktop Action Notes]
Name=Блокнот
Exec={cmd} notes

[Desktop Action Wave]
Name=Wintr Wave
Exec={cmd} wave
"""
    files={APP/name:((HERE/name).read_bytes(),0o600) for name in ('runtime.py','wintr_one.py','org.wintr.One.svg')}
    companion=HERE/'Wintr-One-Desk.apk'
    if not companion.exists():companion=HERE.parent/'build/desk/Wintr-One-Desk.apk'
    if companion.is_file():files[APP/companion.name]=(companion.read_bytes(),0o600)
    files[ICON]=((HERE/ICON.name).read_bytes(),0o644)
    files[BIN]=(('#!/bin/sh\nexec '+cmd+' "$@"\n').encode(),0o700)
    files[ENTRY]=(desktop.encode(),0o644)
    stamp=APP/'.installed'
    if stamp.is_symlink():raise ValueError('Ссылка вместо записи установки')
    import json,hashlib
    old=json.loads(stamp.read_text()) if stamp.is_file() else {}
    updated=old.copy()
    changes=[]
    for p,(content,mode) in files.items():
        if p.is_symlink() or p.parent.resolve()!=p.parent:raise ValueError('Проверь путь '+str(p))
        previous=p.read_bytes() if p.exists() else None
        updated[str(p)]=hashlib.sha256(content).hexdigest()
        if previous==content:continue
        if previous is not None and hashlib.sha256(previous).hexdigest()!=old.get(str(p)):
            raise ValueError('Сохранён существующий файл '+str(p))
        changes.append((p,content,mode,previous))
    changes.append((stamp,json.dumps(updated).encode(),0o600,stamp.read_bytes() if stamp.exists() else None))
    def write(p,content,mode):
        p.parent.mkdir(parents=True,exist_ok=True)
        with tempfile.NamedTemporaryFile(dir=p.parent,delete=False) as handle:
            tmp=Path(handle.name)
            try:
                handle.write(content);handle.flush();os.fchmod(handle.fileno(),mode);os.fsync(handle.fileno())
                handle.close();os.replace(tmp,p)
            finally:tmp.unlink(missing_ok=True)
    written=[]
    try:
        for p,data,mode,previous in changes:
            if p.is_symlink() or (p.read_bytes() if p.exists() else None)!=previous:
                raise ValueError('Файл изменился в процессе установки')
            write(p,data,mode);written.append((p,previous,mode))
    except (Exception,KeyboardInterrupt):
        for p,previous,mode in reversed(written):
            if previous is None:p.unlink(missing_ok=True)
            else:write(p,previous,mode)
        raise
    if shutil.which('update-desktop-database'):
        subprocess.run(['update-desktop-database',ENTRY.parent],check=False)
    print('Wintr One ·',ENTRY)
if __name__=='__main__':install()
