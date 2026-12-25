# Библиотеки для порта TerraRecovery 1.2

`pack.py` читает разметку загрузочного образа v2 и архив ramdisk. Код нужен для `port/`, `mtk/` и проверки зависимостей. Создание или изменение загрузочного образа здесь не поддерживается. Для полноценной сборки recovery нужен исходный проект OrangeFox и подходящие компоненты устройства.

## Проверка двоичного файла интерфейса

В чистой копии исходников откройте каталог `recovery12`. Нужны Linux, Python 3.11+, Pillow с FreeType, GNU readelf и инструменты Android NDK. Укажите в `NDK` каталог с `bin/clang` и `bin/llvm-strip`. Подставьте в `BOOT` путь к оригинальному файлу TerraRecovery 1.1.

```bash
set -euo pipefail
export NDK=/path/to/ndk/toolchains/llvm/prebuilt/linux-x86_64
BOOT=/path/to/TerraRecovery-1.1-maltose-boot.img
python3 -B pack/test_pack.py --source "$BOOT"
python3 -B extract.py "$BOOT"
bash build.sh
sha256sum -c port/frontend.sha256
cmp out/terra-rescue bin/terra-rescue
python3 -B pack/abi.py --source "$BOOT" --binary out/terra-rescue
```

Этот шаг извлекает только `lib/libcrypto.so` для локальной компоновки. Не добавляйте извлечённую библиотеку, входные образы или подготовленные локальные файлы устройства в публикуемый комплект. Программа проверяет оба SHA-256, отказывает при несовпадении и не перезаписывает существующую библиотеку.

| Файл | SHA-256 |
| --- | --- |
| TerraRecovery-1.1-maltose-boot.img | `46636b57a9f8b91344237d68661ded52fd03f11c7d265429c940cb708c0a9aef` |
| system/lib64/libcrypto.so | `741621c6ea2f8984dc1fc335faf845a6bfcc411fcec078379c02f0a32a82147d` |
| bin/terra-rescue | `06e01dccd011dfaa1b662bbf2c811a7d596cc4630afc144c976d109171152225` |

Побайтовое совпадение проверено с Android clang 18.0.4 (13691557), Pillow 13.0.0, FreeType 2.14.3, libraqm 0.11.0, HarfBuzz 14.5.0 и zlib 1.3.2. Версии инструментов влияют на вывод компилятора и растеризацию шрифта.

`abi.py` сравнивает обязательные импорты ELF с экспортами библиотек эталонной версии 1.1. Эта проверка не запускает код устройства. Для вновь собранной версии OrangeFox отдельно проверьте состав ramdisk, подпись, загрузку и работу на устройстве. `terra-rescue` — исполняемый файл интерфейса, устанавливать его в раздел boot нельзя.
