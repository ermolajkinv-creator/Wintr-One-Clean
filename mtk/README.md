# Аппаратная аутентификация MT6785 для OrangeFox

Этот каталог готовит локальные входные файлы для recovery Redmi Note 10S (rosemary и maltose). Исходная ветка OrangeFox — `fox_16.0`, ревизия `39d5a53cea572de18dbbfe0de0e19081287e4d20`. В репозитории хранятся скрипты, списки зависимостей и контрольные суммы. Все исполняемые файлы производителя, приложения TEE и их конфигурация остаются на машине сборки. Не публикуйте каталог `mtk-local`.

## Подготовка

На Linux нужны Python 3.11 или новее, GNU readelf из binutils и zstd. Запускайте команды из recovery12 вместе с `audit_ota.py` и `pack/pack.py`. Переменная `TREE` указывает на корень дерева исходников Android, `OTA` — на локальный ZIP. Команды не подключаются к устройству, ничего не прошивают, не запускают извлечённые файлы и не устанавливают пакеты.

```sh
DEVICE="$TREE/device/xiaomi/rosemary"
python3 -B mtk/prepare.py --ota "$OTA" --output "$DEVICE/mtk-local"
python3 -B mtk/verify.py "$DEVICE/mtk-local"
```

Каталог устройства должен существовать. Результат создаётся только в новом каталоге `mtk-local`. Извлечение и проверка выполняются в закрытом временном каталоге на том же разделе. Скрипт отказывается работать с существующим назначением или символьной ссылкой. На диске потребуется около 19 МБ. Сохраните локальный архив для повторной подготовки.

Принимаются только полные файлы с указанными SHA-256. Это фиксация уже проверенных выпусков. Для иных релизов нужны отдельные проверка подписи, аудит vendor и обновление списка совместимости.

| Файл | SHA-256 |
| --- | --- |
| TerraOS-1.5-maltose-experimental.zip | `f44557b51dd6fcd7b35ed0a2214b3eaf7d5ceb6a67c6137a2ed294c64441e994` |
| TerraOS-1.5-maltose-TerraRecovery-1.1.zip | `076aa004714e3adfbce6c2f51f70f7c9e1c5a2c0a4b286eee8ba6d48a88d8bb3` |
| vendor, 785780736 байт, хеш из обоих манифестов | `7feac6f30b056bb08a9b69ca303c654fc22f8a601e715520a9a3547af5416143` |
| system/etc/recovery.fstab в загрузочном образе 1.5 | `37d7392dfad833e88fe4293844e2ae5182b53bea6927cbaa81ba3e1f18a0073f` |

`inputs.json` фиксирует имена, размеры и SHA-256 каждого из 67 используемых файлов vendor, включая восемь файлов с параметрами сборки и запуска. Парсер читает необходимые блоки из payload в памяти. Он не монтирует разделы. По итогам проверки в ramdisk попадают 29 файлов ELF64 AArch64, 29 файлов TA, конфигурация модели TEE, фрагмент VINTF и один файл init.

## Подключение к дереву устройства

В `BoardConfig.mk` сохраните уже существующие корни recovery и добавьте оба пути ровно один раз.

```make
TW_INCLUDE_CRYPTO := true
TARGET_RECOVERY_DEVICE_DIRS += device/xiaomi/rosemary device/xiaomi/rosemary/mtk-local
```

В `device.mk` включите единственный сгенерированный файл.

```make
include device/xiaomi/rosemary/mtk-local/mtk-vendor.mk
```

В `recovery/root/init.recovery.mt6785.rc` добавьте один импорт верхнего уровня. Сам файл подключается из `etc/init.rc` OrangeFox через значение `ro.hardware=mt6785`.

```rc
import /init.recovery.terra_mtk.rc
```

Сборка должна использовать штатный путь Android `TARGET_RECOVERY_DEVICE_DIRS`, который переносит подкаталог `recovery/root` каждого указанного каталога. Отдельно копировать эти ELF через `PRODUCT_COPY_FILES` не требуется. Проверьте, помещаются ли в boot сжатый ramdisk, ядро и DTB. Реальный раздел boot имеет 67108864 байта.

### Службы

| Имя в init | Путь относительно /vendor | Пользователь и группы |
| --- | --- | --- |
| teei_daemon | bin/teei_daemon | system, system |
| vendor.keymaster-4-1-beanpod | bin/hw/android.hardware.keymaster@4.1-service.beanpod | system, system drmrpc |
| vendor.gatekeeper-1-0 | bin/hw/android.hardware.gatekeeper@1.0-service | system, system |

Сохранены аргументы TEE, интерфейсы HIDL, пользователи и группы из `etc/init/microtrust.rc` и двух сервисных файлов. У 12 из 21 идентификатора запуска есть одноимённый файл среди 29 TA в штатном vendor. Для остальных девяти в этом каталоге нет одноимённых файлов. Аргументы сохранены без подмен, доступность сервисов на конкретной версии защищённой прошивки можно подтвердить только на устройстве. Штатный VINTF описывает `@4.1::IKeymasterDevice/default` и `@1.0::IGatekeeper/default` с транспортом hwbinder. Декларации переносятся в отдельный фрагмент. Не добавляйте другие сервисы на эти экземпляры. В проекте отсутствуют команды перепривязки ключей, смены состояния шифрования, инициализации RPMB или создания каталогов на userdata.

При `fs` запускается TEE. Из штатной секции перенесены только владельцы и режимы используемых узлов. Для `/dev/isee_tee0` выбран более узкий режим 0660 system drmrpc без общего доступа. Правила SELinux продолжают действовать. После временного монтирования и размонтирования vendor OrangeFox выставляет `keymaster_ver=4.x` в `partitionmanager.cpp`. Службы HAL запускаются при этом значении, работающем демоне TEE и `hwservicemanager.ready=true`. Не задавайте `OF_DEFAULT_KEYMASTER_VERSION`, `TW_FORCE_KEYMASTER_VER`, `OF_NO_KEYMASTER_VER_4X`. Эти параметры меняют момент или значение события. Свойство процесса running само по себе не подтверждает готовность TEE. Результат определяют штатные вызовы аутентификации.

OrangeFox включает FBE и обработку метаданных по `TW_INCLUDE_CRYPTO`. Нужны Binder, hwbinder, servicemanager, hwservicemanager, keystore2 и рабочий linker64. В ревизии выше см. `Android.mk`, `prebuilt/Android.mk`, `etc/init.rc`, `etc/init/hwservicemanager.rc` и `etc/init/keystore2.rc`. Keymaster 4.1 использует зависимости HIDL 3.0, 4.0, 4.1, библиотеки сообщений и поддержки Keymaster, libTEECommon и криптографические библиотеки. В состав также входит обязательная библиотека libpuresoftkeymasterdevice из DT_NEEDED самой реализации. Отдельный программный сервис не регистрируется. Gatekeeper загружает `android.hardware.gatekeeper@1.0-impl.so` и `gatekeeper.beanpod.so` из `/vendor/lib64/hw`. В оригинальном vendor ссылка `gatekeeper.default.so` ведёт к `libSoftGatekeeper.so`. Оба файла исключены. Обязательное свойство `ro.hardware.gatekeeper=beanpod` и флаг Microtrust берутся из vendor.

Собственные зависимости размещены в `/vendor/lib64/terra_auth` с отдельным путём поиска только у этих трёх служб. Нужна поддержка этого пути штатной конфигурацией динамического компоновщика. В `/system/lib64` дерево сборки предоставляет только пять внешних зависимостей для проверяемых модулей — libc.so, libdl.so, liblog.so, libm.so и libvndksupport.so. Файл `imports.json` перечисляет 338 импортов из системных библиотек.

### Разделы и политика доступа

В `fstab.reference` остаются для сверки строки из vendor. Этот файл не устанавливается. В `/system/etc/recovery.fstab` нужны штатные определения `/dev/block/by-name/md_udc` для `/metadata` ext4, `/dev/block/by-name/userdata` для `/data` f2fs, параметры `inlinecrypt`, `fileencryption=aes-256-xts:aes-256-cts:v2+inlinecrypt_optimized` и `keydirectory=/metadata/vold/metadata_encryption`. Вендорная служба ожидает штатные устройства TEE и RPMB. Библиотека libteei_daemon_vfs ссылается также на `/mnt/vendor/persist/rpmb`. Скрипт не монтирует persist или userdata и не меняет их содержимое. Производственная последовательность из `etc/init/hw/init.mt6785.rc` ожидает Keymaster до позднего монтирования userdata.

Для сборки нужны согласованные с ядром и штатной политикой переходы SELinux для исполняемых файлов `tee_exec`, `hal_keymaster_default_exec` и `hal_gatekeeper_default_exec`. В OEM vendor также присутствуют метки `teei_client_device`, `teei_config_device`, `teei_vfs_device`, `teei_rpmb_device`, `ut_keymaster_device` и контекст свойства `vendor_mtk_soter_teei_prop`. Скрипт не создаёт правил allow, не переводит HAL в общий домен recovery и не отключает SELinux. Наличие требуемых переходов и разрешений следует проверить в собранной политике. Любой отказ TEE или проверки экранной блокировки должен оставлять защищённые данные закрытыми.

## Проверки

```sh
python3 -B mtk/test.py --ota "$OTA"
python3 -B mtk/verify.py "$DEVICE/mtk-local" --ramdisk "$TREE/out/target/product/rosemary/recovery/root"
```

Первый сценарий создаёт временную структуру с пятью реальными системными библиотеками из эталонной прошивки, оригинальным fstab и маркерами наличия исполняемых файлов. Он проверяет граф зависимостей, разрешение символов, отказы при подменах, конфликте сервисов и использовании программного Gatekeeper. После теста временные файлы удаляются.

Второй сценарий проверяет фактическое подготовленное дерево recovery. Он сопоставляет файлы, архитектуру, зависимости, импортируемые символы, конфигурацию, права исполнения и основные конфликты init. Эта проверка не доказывает запуск сервисов или работоспособность аутентификации на телефоне. Нужны отдельная проверка SELinux и тест на согласованном устройстве после нормальной авторизации владельца.

