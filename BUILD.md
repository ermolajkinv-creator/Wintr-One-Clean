# Сборка для Redmi Note 10S

Рабочий каталог этого проекта и дерево Android должны находиться отдельно. Нужна машина Linux x86_64 с [инструментами для сборки Android](https://source.android.com/docs/setup/start/requirements), Git, [Repo](https://source.android.com/docs/setup/download), Python 3.11+, GNU binutils, zstd, GCC и G++. Для локальных тестов нужны также libssl-dev, zlib1g-dev, ImageMagick 6 и Pillow с FreeType. Для платформы ориентируйтесь на требования OrangeFox и AOSP к диску и памяти. Полное дерево и результаты компиляции занимают значительно больше места, чем этот репозиторий.

## 1. Получить проект

```bash
git clone --branch terra-recovery --single-branch https://github.com/ermolajkinv-creator/Wintr-One.git TerraRecovery
cd TerraRecovery
export KIT="$PWD"
export TREE="$HOME/android/terra-fox16"
export OTA="$HOME/Downloads/TerraOS-1.5-maltose-TerraRecovery-1.1.zip"
```

`OTA` — локальный полный архив TerraOS 1.5 c SHA-256 `076aa004714e3adfbce6c2f51f70f7c9e1c5a2c0a4b286eee8ba6d48a88d8bb3`. Второй допустимый архив указан в [описании MediaTek](mtk/README.md). Используйте только свою проверенную копию. В Git не хранятся прошивка, проприетарные компоненты TEE и секретные ключи. Для запуска платформенной сборки достаточно одного из двух ZIP и файлов этой ветки, остальные исходники скачивает Repo.

## 2. Проверить компоненты

```bash
bash ci/check.sh
python3 -B mtk/test.py --ota "$OTA"
```

В репозитории есть проверенный ARM64-файл `bin/terra-rescue`. Для пересборки только интерфейса использовались NDK r27d (27.3.13750724), Pillow 13.0.0 и FreeType 2.14.3. Отличия в растеризации шрифта или компиляторе могут изменить хеш. Сборка ниже не заменяет проверенный бинарный файл.

```bash
export NDK="$HOME/Android/Sdk/ndk/27.3.13750724/toolchains/llvm/prebuilt/linux-x86_64"
python3 -B extract.py "$OTA"
bash build.sh
cmp out/terra-rescue bin/terra-rescue
sha256sum --check port/frontend.sha256
```

Проверка сравнивает с `06e01dccd011dfaa1b662bbf2c811a7d596cc4630afc144c976d109171152225`. Для новой версии сначала проверьте различия, повторите тесты и обновите бинарный файл и его хеш вместе в отдельном коммите.

## 3. Собрать платформу

Вариант для нового каталога. Родитель `$HOME/android` должен существовать, а сам `$TREE` создаст скрипт.

```bash
mkdir -p "$HOME/android"
bash platform.sh all "$TREE" "$OTA"
```

Эту же последовательность можно выполнять поэтапно. Не запускайте её повторно поверх завершённой подготовки.

```bash
bash platform.sh sync "$TREE"
bash host_tests/compile.sh "$NDK" "$TREE/bootable/recovery" "$TREE/system/vold"
bash platform.sh prepare "$TREE" "$OTA"
bash platform.sh compile "$TREE"
```

Команда `host_tests/compile.sh` необязательна. Она проверяет три единицы трансляции ARM64 по заголовкам OrangeFox и vold, с заменой трёх косвенных заголовков Android для автономной проверки. Линковка `ld.lld -r` проверяет связь между объектами. Полную компоновку платформенной libc++ выполняет только сборка Android.

* `sync` использует [манифест OrangeFox](https://gitlab.com/OrangeFox/Manifest/-/tree/57c0eb5f6bba9474940d4009cb54388af89ad716) и [дополнительные ревизии](port/terra.xml). Зависимости вне зафиксированных проектов могут обновляться в исходных ветках.
* `prepare` проверяет исходники и OTA, устанавливает дерево `device/xiaomi/rosemary` и изменяет `bootable/recovery/{Android.mk,data.cpp,twrp.cpp}` в выделенном checkout. Существующее дерево устройства не перезаписывается. Не публикуйте подготовленный checkout с извлечёнными бинарными компонентами.
* `compile` выполняет `lunch twrp_rosemary-bp2a-user` и `m bootimage`. Ожидаемые пути — `out/target/product/rosemary/boot.img` и `out/target/product/rosemary/recovery/root` внутри `TREE`. Ошибка проверки любого компонента означает, что результат не готов для устройства.
* Для просмотра без изменения исходников используйте `python3 -B port/prepare.py --tree "$TREE" --ota "$OTA" --out "$HOME/terra-overlay"` после синхронизации, до установки. Назначение должно быть новым.

## 4. Проверить результат

По умолчанию продукт предназначен только для разработки. Приватный ключ не входит в комплект. Условия подписания приведены в [POLICY.md](port/POLICY.md). Проверка релизного образа требует avbroot и закреплённый публичный ключ. Образ без доверенной подписи эту проверку не пройдёт.

```bash
product="$TREE/out/target/product/rosemary"
python3 -B mtk/verify.py "$TREE/device/xiaomi/rosemary/mtk-local" --ramdisk "$product/recovery/root"
python3 -B port/check_image.py --tree "$TREE" --boot "$product/boot.img" --ramdisk "$product/recovery/root"
```

## Границы проверки

[Отчёт Repo](reports/checkout.log) фиксирует выборочную синхронизацию восьми проектов и успешный запуск `prepare`. [Проверки хоста](reports/ci.log), [компиляция ARM64](reports/native-objects.log), [повторная сборка](reports/rebuild.log), [макет установки OTA](reports/ota.log) и [тест восстановления на временных файлах](reports/restore.log) воспроизводят отдельные операции. Сообщения о некорректном AVB footer в тесте восстановления ожидаются при намеренно повреждённых примерах.

Полная сборка платформы в этой среде не выполнена. Для каждой версии Android 16 и 17 на отдельном тестовом устройстве с сохранённой копией данных нужны проверка запуска SELinux и трёх служб, успешная проверка владельцем своего PIN, отмена ввода без выдачи доступа, чтение контрольного файла, проверка SHA-256 после копирования и проверка блокировки после перезагрузки. В отчётах не должно быть PIN, содержимого личных файлов и ключей.
