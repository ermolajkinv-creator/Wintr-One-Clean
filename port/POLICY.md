# SELinux и подпись boot для rosemary

В отдельном дереве OrangeFox `fox_16.0` после `repo init` и до синхронизации установите локальный манифест. Переменная `KIT` указывает на корень проекта. Команды рассчитаны на новый каталог сборки.

```sh
mkdir -p .repo/local_manifests
cp -n "$KIT/port/terra.xml" .repo/local_manifests/terra.xml
cmp "$KIT/port/terra.xml" .repo/local_manifests/terra.xml && repo sync
```

Манифест использует существующий remote `LineageOS` из OrangeFox. Он добавляет две ревизии для Android 16 из ветки `lineage-23.2`.

| Путь | Ревизия |
| --- | --- |
| `device/mediatek/sepolicy_vndr` | `b1c50f4903504168e7bd0e32b44c72d139d38d09` |
| `device/lineage/sepolicy` | `96a7247e48d7e2e7127c2f090665e856de63247c` |

`BoardConfig.mk` подключает `SEPolicy.mk` MediaTek, который подключает `libperfmgr/sepolicy.mk` LineageOS. Политика MediaTek содержит метки TEEI и Keymaster Beanpod. В `system/sepolicy` OrangeFox определены метка Gatekeeper 1.0 и переходы из init в домены `tee`, `hal_keymaster_default` и `hal_gatekeeper_default`.

После подготовки дерева устройства выберите `lunch twrp_rosemary-bp2a-user` и цель `bootimage`. Система сборки принимает вариант `user`. Отладочные варианты подключают дополнительные правила MediaTek, включая permissive для домена osi. Проверяйте состав итогового ramdisk, режим Enforcing и домены всех трёх служб на тестовом устройстве. Ошибки политики требуют отдельной проверки. Полную сборку Android и запуск служб эти проверки исходников не подтверждают.

## AVB

Политика проекта не выбирает ключ автоматически. По умолчанию цель boot получает хеш AVB без отдельной подписи и предназначена для разработки. Проверка выпуска `port/check_image.py` такой файл отклонит. При явном указании `TERRA_AVB_BOOT_KEY` перед сборкой используется путь к доверенному локальному ключу RSA-2048 без пробелов. Храните ключ вне распространяемого комплекта. Алгоритм — SHA256_RSA2048, индекс отката — 1. Позиция 1 относится к дескриптору boot в родительской vbmeta. Поле позиции внутри самого boot остаётся равным 0.

Собственный ключ не даёт совместимости с подписью TerraOS. Для проверки выпуска требуется совпадение с `terra.avbpubkey`. Проверяйте готовый образ после всех этапов OrangeFox. Сборка boot не создаёт доверенный OTA, не меняет установленную vbmeta и не подтверждает загрузку на телефоне.
