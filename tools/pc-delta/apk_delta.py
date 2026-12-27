#!/usr/bin/env python3
"""TerraOne PC build helper. Produce the exact unsigned APK using an existing 1.21.0 APK."""
import argparse
import hashlib
import json
import struct
import zipfile
import zlib
from contextlib import contextmanager
from pathlib import Path

BASE = "723044f372fc51b5c6d5288f5882fc0557f7663f14b1d6fbfe3c0bed964ba205"
FORMAT = "TerraOne-PC-unsigned-v1"
LIMIT = 2 ** 31
CHUNK = 1024 ** 2

def require(test, detail):
    if not test:
        raise ValueError(detail)

def blocks(src, length):
    while length:
        data = src.read(min(CHUNK, length))
        require(data, "Данные обрываются раньше указанного размера")
        yield data
        length -= len(data)

def digest(src, length):
    h = hashlib.sha256()
    for data in blocks(src, length):
        h.update(data)
    return h.hexdigest()

@contextmanager
def new_file(path):
    # Exclusive creation prevents overwriting the old APK, a key or another file.
    out = path.open("xb")
    try:
        with out:
            yield out
    except BaseException:
        path.unlink(missing_ok=True)
        raise

def verify_base(src):
    size = src.seek(0, 2)
    src.seek(0)
    require(digest(src, size) == BASE, "Нужен оригинальный APK TerraOne Chess 1.21.0 с SHA-256 " + BASE)
    return size

def entries(src):
    # Keep headers, data descriptors, central directory, ZIP alignment etc. as literals.
    # Only reuse raw, identical compressed streams, regardless of entry name.
    with zipfile.ZipFile(src) as apk:
        for item in sorted(apk.infolist(), key=lambda i: i.header_offset):
            if item.compress_size < 128:
                continue
            src.seek(item.header_offset)
            header = src.read(30)
            require(header[:4] == b"PK\x03\x04", "Неверный заголовок ZIP")
            name, extra = struct.unpack_from("<HH", header, 26)
            start = src.seek(name + extra, 1)
            yield start, item.compress_size, digest(src, item.compress_size)

def create(base, target, patch):
    with base.open("rb") as old, target.open("rb") as new:
        verify_base(old)
        size = new.seek(0, 2)
        require(0 < size < LIMIT, "Неверный размер APK")
        new.seek(0)
        sha = digest(new, size)
        index = {(n, h): offset for offset, n, h in entries(old)}
        # [base byte offset or -1 for literal, length]
        ops = []
        cursor = 0
        for offset, n, h in entries(new):
            if (n, h) not in index:
                continue
            require(cursor <= offset and offset + n <= size, "Повреждён исходный ZIP")
            if offset > cursor:
                ops.append([-1, offset - cursor])
            ops.append([index[n, h], n])
            cursor = offset + n
        if cursor < size:
            ops.append([-1, size - cursor])
        manifest = dict(format=FORMAT, base=BASE, sha256=sha, size=size, ops=ops)
        with new_file(patch) as dst, zipfile.ZipFile(dst, "w", compression=zipfile.ZIP_DEFLATED) as z:
            z.writestr("manifest.json", json.dumps(manifest, separators=(",", ":")))
            z.write(Path(__file__), "apk_delta.py")
            z.writestr("__main__.py", LAUNCHER)
            z.writestr("README.txt", README.format(sha=sha, base=BASE, patch=patch.name))
            new.seek(0)
            with z.open("changes.bin", "w") as literals:
                for pos, n in ops:
                    if pos == -1:
                        for data in blocks(new, n):
                            literals.write(data)
                    else:
                        new.seek(n, 1)
    print("APK SHA-256", sha)
    print("ZIP", patch.stat().st_size, "bytes")

def apply(base, patch, output):
    with base.open("rb") as old, zipfile.ZipFile(patch) as z:
        old_size = verify_base(old)
        require(z.getinfo("manifest.json").file_size < 2 ** 20, "Слишком большой манифест")
        m = json.loads(z.read("manifest.json"))
        require(m["format"] == FORMAT and m["base"] == BASE, "Несовместимый патч")
        size = m["size"]
        require(type(size) == int and 0 < size < LIMIT, "Неверный размер результата")
        total = literals = 0
        for pos, n in m["ops"]:
            require(type(pos) == type(n) == int and 0 < n <= size and
                    (pos == -1 or 0 <= pos <= old_size - n), "Неверные границы блока")
            if pos == -1:
                literals += n
            total += n
        require(total == size and literals == z.getinfo("changes.bin").file_size, "Ошибка размера")
        sha = hashlib.sha256()
        with z.open("changes.bin") as changes, new_file(output) as out:
            for pos, n in m["ops"]:
                if pos != -1:
                    old.seek(pos)
                for data in blocks(changes if pos == -1 else old, n):
                    out.write(data)
                    sha.update(data)
            require(sha.hexdigest() == m["sha256"], "SHA-256 результата не совпадает")
    print("Unsigned APK SHA-256", sha.hexdigest())

LAUNCHER = """import sys
from pathlib import Path
import apk_delta as d

patch = Path(sys.argv[0]).resolve()
if len(sys.argv) > 2:
    sys.exit("Укажите только путь к оригинальному APK 1.21.0.")
base = Path(sys.argv[1]) if len(sys.argv) == 2 else patch.with_name("TerraOne-Chess-1.21.0.apk")
out = patch.with_name("TerraOne-unsigned.apk")
try:
    d.apply(base, patch, out)
except FileExistsError:
    sys.exit("Файл уже существует. Переместите его перед сборкой — " + str(out))
except (OSError, ValueError, TypeError, KeyError, d.zipfile.BadZipFile, d.struct.error, d.zlib.error, EOFError) as err:
    sys.exit("Ошибка — " + str(err))
print("Готово. Для установки нужна исходная подпись TerraOne Chess. Файл —", out)
"""

README = """TerraOne Chess 1.21.0 → 1.23.0 · сборка на компьютере

Этот ZIP не открывается в TerraOne Patcher. Результат сборки требует подписи
оригинальным ключом TerraOne Chess. Если его нет, установить обновление
поверх старой версии не получится. Не удаляйте приложение или его данные.
Изменения из отдельной разработки 1.22 в эту основу не входят.

1. Проверьте версию. Удерживайте значок TerraOne Chess → О приложении.
Нужен оригинальный APK 1.21.0. Если он уже на компьютере, переходите к шагу 2.
Чтобы скопировать APK с вашего телефона, подключите его к доверенному ПК
с Android Platform Tools и разрешите отладку по USB для этого компьютера.

adb shell pm path dev.wintr.suite.rustschool

Если получена одна строка package:/data/.../base.apk, скопируйте весь путь
после package: и подставьте его в команду вместо /data/.../base.apk.

adb pull "/data/.../base.apk" TerraOne-Chess-1.21.0.apk

После копирования можно отключить отладку. Никакие данные игр копировать не нужно.

2. Используйте Python 3.8 или новее. Оставьте 1,2 ГБ для результата.
Сверьте SHA-256 архива с опубликованной суммой перед запуском.
Положите оригинал TerraOne-Chess-1.21.0.apk рядом с ZIP. Откройте терминал
в этой папке и выполните одну команду без распаковки архива.

python3 "{patch}"

На Windows вместо python3 можно использовать py -3. Другой путь к исходному APK
можно указать в кавычках через пробел после имени ZIP. Скрипт проверит обе суммы.
Исходный APK (SHA-256)   {base}
Результат (SHA-256)      {sha}

3. Только для владельца ключа. Используйте apksigner из Android SDK Build Tools.
Укажите локальный путь к исходному хранилищу. Пароль вводите только в запросе
apksigner на своём компьютере. Никому не передавайте пароль или ключ.

apksigner sign --ks "terraone-chess.p12" --out TerraOne-Chess-1.23.0.apk TerraOne-unsigned.apk
apksigner verify --verbose --print-certs TerraOne-Chess-1.23.0.apk

Устанавливайте подписанный APK только если проверка успешна и SHA-256 сертификата
подписи совпадает с исходным
95406f649ffd0ee838ae15f91fa4b2c1dbafc567b16e749ab0beae28fb745801

В разделе Игры откройте SUDO: After School или SUDO: After Story. Для диалогов
After Story выберите локальную чат-модель с поддержкой GPU в библиотеке TerraOne.
"""

if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cmd = cli.add_subparsers(dest="action", required=True)
    for name, args in [("create", ("base", "unsigned", "patch")), ("apply", ("base", "patch", "unsigned"))]:
        sub = cmd.add_parser(name)
        for arg in args:
            sub.add_argument(arg, type=Path)
    opt = cli.parse_args()
    try:
        if opt.action == "create":
            create(opt.base, opt.unsigned, opt.patch)
        else:
            apply(opt.base, opt.patch, opt.unsigned)
    except (OSError, ValueError, TypeError, KeyError, zipfile.BadZipFile, struct.error, zlib.error, EOFError) as err:
        cli.exit(1, f"Ошибка — {err}\n")
