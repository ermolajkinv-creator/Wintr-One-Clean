"""One private persistent AVD. Never use adb without a selected emulator."""
import contextlib
import fcntl
import hashlib
import os
from pathlib import Path
import shutil
import socket
import subprocess as sp
import time

NAME='Wintr_One_34'
PORT=5576
SERIAL=f'emulator-{PORT}'
FULL='dev.wintr.suite'
DESK='dev.wintr.one.desk'
RELEASE='Wintr-One-1.13.0.apk'
SHA='eae44e12374e9666a6bae8ba41ccaea9ef44f78a06115c6783e17c9096e65b6c'
APK_BYTES=1078971167
IMAGE='system-images/android-34/google_apis/x86_64'
ROOT=Path(os.environ.get('XDG_DATA_HOME') or Path.home()/'.local/share')/'wintr-one'
AVD=ROOT/'android/avd'
def find_sdk():
    if os.environ.get('WINTR_ONE_SDK'):return Path(os.environ['WINTR_ONE_SDK'])
    local=Path.home()/'.local/share/wintr-android-sdk'
    for root in (local,os.environ.get('ANDROID_HOME'),os.environ.get('ANDROID_SDK_ROOT'),Path.home()/'Android/Sdk'):
        if root and (Path(root)/IMAGE/'system.img').is_file():return Path(root)
    return local

SDK=find_sdk()
ADB=shutil.which('adb') or str(SDK/'platform-tools/adb')
DESK_FILE=Path(__file__).resolve().with_name('Wintr-One-Desk.apk')
MODULES={
    'catalog':None, 'desk':None, 'wave':'dev.wintr.suite.Wave',
    'notes':'dev.wintr.suite.Notebook','mind':'com.localmind.chat.MainActivity',
    'chess':'dev.rustfish.chess.MainActivity','explore':'dev.wintr.explore.Explore',
    'sever':'dev.sever.polarnight.Game','tools':'tools','cats':'com.nachofarm.game.FarmActivity',
    'browser':'gmd.wintersnow.browser.BrowserActivity','steam':'dev.wintr.suite.SteamDesk',
}
NATIVE_DESK={'wave','notes','sever','tools','steam','desk'}
class Problem(Exception):pass

def digest(file):
    with file.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()

def verified(file):
    if not file.is_file() or file.stat().st_size!=APK_BYTES or digest(file)!=SHA:
        raise Problem('APK отличается от подписанного релиза Wintr One 1.13.0. Проверь загрузку.')
    return file

def packages():
    yield ROOT/RELEASE
    if shutil.which('xdg-user-dir'):
        directory=sp.run(['xdg-user-dir','DOWNLOAD'],capture_output=True,text=True,timeout=4).stdout.strip()
        if directory and Path(directory).is_absolute():yield Path(directory)/RELEASE
    for name in ('Downloads','Загрузки'):yield Path.home()/name/RELEASE

def config():
    if not os.access('/dev/kvm',os.R_OK|os.W_OK):raise Problem('Нужен доступ к KVM.')
    if not (SDK/'emulator/emulator').is_file() or not (SDK/IMAGE/'system.img').is_file():
        raise Problem('Нужны Android Emulator и образ Android 14 Google APIs x86_64. См. инструкцию Linux.')
    device=AVD/(NAME+'.avd')
    device.mkdir(parents=True,exist_ok=True,mode=0o700)
    def create(path,body):
        if not path.exists():
            with path.open('x') as out:out.write(body)
    create(AVD/(NAME+'.ini'),f'avd.ini.encoding=UTF-8\npath={device}\ntarget=android-34\n')
    create(device/'config.ini',f'''AvdId={NAME}
avd.ini.displayname=Wintr One
avd.ini.encoding=UTF-8
image.sysdir.1={IMAGE}/
tag.id=google_apis
tag.display=Google APIs
abi.type=x86_64
hw.cpu.arch=x86_64
hw.cpu.ncore=4
hw.ramSize=4096
hw.keyboard=yes
hw.audioInput=no
hw.audioOutput=yes
hw.gps=yes
hw.camera.back=none
hw.camera.front=none
hw.lcd.height=900
hw.lcd.width=1440
hw.lcd.density=210
hw.initialOrientation=landscape
hw.gpu.enabled=yes
hw.gpu.mode=host
disk.dataPartition.size=12G
showDeviceFrame=no
fastboot.forceColdBoot=yes
PlayStore.enabled=false
''')
    create(ROOT/'android/advancedFeatures.ini','Vulkan = off\n')
    qt=ROOT/'config/Android Open Source Project'
    qt.mkdir(exist_ok=True,parents=True)
    create(qt/'Emulator.conf','[set]\nclipboardSharing=false\nshowAvdArchWarning=false\n')

def run(*args,timeout=20,check=True):
    try:
        job=sp.run([ADB,*args],text=True,stdin=sp.DEVNULL,capture_output=True,timeout=timeout,errors='replace')
    except (OSError,sp.TimeoutExpired) as e:
        if not check:return ''
        raise Problem('Нет ответа ADB. Проверь Android Platform Tools и состояние эмулятора.') from e
    result=(job.stdout+'\n'+job.stderr).strip()
    if check and (job.returncode or 'Failure [' in result or 'Error: ' in result or 'Error type ' in result):
        raise Problem(result[-400:] or 'Ошибка ADB')
    return job.stdout.strip()

def adb(*args,**kwargs):return run('-s',SERIAL,*args,**kwargs)

def identity():
    name=adb('emu','avd','name',timeout=4,check=False).splitlines()
    return bool(name and name[0].strip()==NAME)

def require_own():
    if not identity():raise Problem('Профиль Wintr One не запущен или порт 5576 занят другим устройством.')

def is_running():
    return any(s.split()[:2]==[SERIAL,'device'] for s in run('devices').splitlines()) and identity()

def start(report,headless=False):
    config()
    child=None
    listed=any(s.split()[:1]==[SERIAL] for s in run('devices').splitlines())
    if listed:require_own()
    if not listed:
        for port in (PORT,PORT+1):
            with socket.socket() as test:
                test.setsockopt(socket.SOL_SOCKET,socket.SO_REUSEADDR,1)
                try:test.bind(('127.0.0.1',port))
                except OSError:raise Problem(f'Порт {port} занят. Другие эмуляторы оставлены без изменений.')
        report('Запускаю Android 14…')
        env=dict(os.environ,ANDROID_HOME=str(SDK),ANDROID_SDK_ROOT=str(SDK),ANDROID_AVD_HOME=str(AVD),
                 ANDROID_EMULATOR_HOME=str(ROOT/'android'),XDG_CONFIG_HOME=str(ROOT/'config'),
                 ANDROID_EMULATOR_USE_SYSTEM_LIBS='1',QT_QPA_PLATFORM='xcb')
        cmd=[SDK/'emulator/emulator','-avd',NAME,'-port',str(PORT),'-no-snapshot','-no-boot-anim',
             '-gpu',os.environ.get('WINTR_ONE_GPU','host'),'-no-metrics','-no-skin']
        if headless:cmd+=['-no-window','-no-audio']
        with (ROOT/'emulator.log').open('wb') as log:
            child=sp.Popen(cmd,stdin=sp.DEVNULL,stdout=log,stderr=log,start_new_session=True,env=env)
    deadline=time.monotonic()+180
    for n in range(180):
        if time.monotonic()>deadline:break
        if n>5 and child is None and not identity():
            raise Problem('Сеанс Android завершился. Открой каталог заново.')
        if child and child.poll() is not None:raise Problem(f'Эмулятор завершился. Проверь {ROOT}/emulator.log')
        if identity() and adb('shell','getprop','sys.boot_completed',check=False,timeout=4)=='1':
            if 'arm64-v8a' not in adb('shell','getprop','ro.product.cpu.abilist').split(','):
                raise Problem('Этот образ Android не поддерживает ARM64. Нужен Google APIs API 34 x86_64.')
            return
        if n==6:report('Жду готовности Android…')
        time.sleep(1)
    raise Problem('Android загружается слишком долго. Проверь окно эмулятора.')

def installed(package):
    return adb('shell','pm','path',package,check=False).startswith('package:')

def provision(report,apk=None):
    require_own()
    if not installed(FULL):
        original=Path(apk) if apk else next((x for x in packages() if x.is_file() and x.stat().st_size==APK_BYTES),None)
        if original:
            report('Сверяю APK с релизом 1.13.0…')
            verified(original)
            require_own()
            report('Устанавливаю Wintr One для ARM64…')
            adb('install','--abi','arm64-v8a',str(original),timeout=280)
            if not installed(FULL):raise Problem('Wintr One не установилась. Проверь место в Android.')
    if DESK_FILE.is_file():
        stamp=ROOT/'desk.sha256'
        code=digest(DESK_FILE)
        if not installed(DESK) or not stamp.is_file() or stamp.read_text()!=code:
            report('Устанавливаю Wintr One Desk…')
            require_own()
            adb('install','-r',str(DESK_FILE),timeout=90)
            if not installed(DESK):raise Problem('Desk не установлена.')
            stamp.write_text(code)
    return installed(FULL)

def launch(target,report=print,apk=None,headless=False):
    if target not in MODULES:raise Problem('Неизвестный модуль')
    with locked():
        start(report,headless)
        full=provision(report,apk)
        if not full and target not in NATIVE_DESK|{'catalog'}:
            raise Problem('Для этого модуля нужен полный APK 1.13.0. Выбери его в меню установки.')
        package=FULL if full and target!='desk' else DESK
        if not installed(package):raise Problem('Выбери APK Wintr One 1.13.0.')
        args=['shell','am','start','-W','-n',package+'/dev.wintr.suite.Home','-f','0x14000000']
        if MODULES[target]:args+=['-a','dev.wintr.suite.OPEN','--es','module',MODULES[target]]
        else:args+=['-a','android.intent.action.MAIN','-c','android.intent.category.LAUNCHER']
        require_own()
        result=adb(*args,timeout=40)
        if 'Status: ok' not in result:raise Problem('Android не подтвердил запуск. '+result[-130:])
        report('Wintr One открыта' if package==FULL else 'Wintr One Desk открыта')
        return package

@contextlib.contextmanager
def locked():
    ROOT.mkdir(mode=0o700,parents=True,exist_ok=True)
    with (ROOT/'operation.lock').open('a') as lock:
        try:fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
        except BlockingIOError:raise Problem('Запуск уже выполняется.')
        yield

def stop():
    with locked():
        require_own()
        adb('emu','kill')

def exchange(source,report=print):
    """Send only a user-selected regular file. Preserve any existing guest file."""
    import uuid
    source=Path(source).absolute()
    if not source.is_file() or source.is_symlink():raise Problem('Нужен обычный файл.')
    if any(ord(c)<32 for c in source.name):raise Problem('Переименуй файл без управляющих символов.')
    with locked():
        start(report)
        folder='/sdcard/Download/WintrOne/'+uuid.uuid4().hex[:8]
        require_own()
        adb('shell','mkdir','-p',folder)
        report('Копирую в Android…')
        adb('push',str(source),folder+'/'+source.name,timeout=900)
        report('Сохранено в Android → Загрузки → WintrOne → '+folder.rsplit('/',1)[1])

def download_list():
    require_own()
    paths=adb('shell','find /sdcard/Download -maxdepth 3 -type f -print0')
    prefix='/sdcard/Download/'
    return sorted(p[len(prefix):] for p in paths.split('\0') if allowed(p))

def allowed(name):
    if not name.startswith('/sdcard/Download/') or any(ord(c)<32 for c in name):return False
    return all(x not in ('','.','..') for x in name.split('/')[3:])

def receive(name,folder):
    import tempfile
    guest='/sdcard/Download/'+name
    if not allowed(guest):raise Problem('Недопустимый путь.')
    with locked():
        if name not in download_list():raise Problem('Файл недоступен.')
        dest=Path(folder)/Path(name).name
        with tempfile.TemporaryDirectory(dir=folder) as temp:
            path=Path(temp)/'incoming'
            adb('pull',guest,str(path),timeout=900)
            if not path.is_file() or path.is_symlink():raise Problem('Файл недоступен.')
            try:os.link(path,dest)
            except FileExistsError:raise Problem('Файл с этим именем уже есть. Выбери другую папку.')
        return dest
