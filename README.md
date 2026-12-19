# Wintr One 1.1

**[Скачать Wintr One 1.1 для Android · 668 МиБ](https://github.com/ermolajkinv-creator/Wintr-One/blob/890765c03bc20cd5413d68a4df6d5d162d90896c/Wintr-One-1.1.apk?raw=true)** · [Только Rustfish 0.3.0 · 694 КиБ](https://github.com/ermolajkinv-creator/Wintr-One/blob/890765c03bc20cd5413d68a4df6d5d162d90896c/Rustfish-0.3.0.apk?raw=true)

[Проект для сборки](https://github.com/ermolajkinv-creator/Wintr-One/blob/890765c03bc20cd5413d68a4df6d5d162d90896c/Wintr-One-1.1-project.zip?raw=true) · [Frost и конвертер](https://github.com/ermolajkinv-creator/Wintr-One/blob/890765c03bc20cd5413d68a4df6d5d162d90896c/Frost-0.1.0.zip?raw=true) · [Все файлы](https://github.com/ermolajkinv-creator/Wintr-One/tree/downloads) · [SHA-256](https://github.com/ermolajkinv-creator/Wintr-One/blob/890765c03bc20cd5413d68a4df6d5d162d90896c/SHA256SUMS-1.1)

Войдите на GitHub с доступом к репозиторию. Если вместо скачивания открылась страница файла, нажмите **Download raw file**. Большой APK хранится в Git LFS.

Общее приложение Android с пакетом `dev.wintr.suite`. Минимальная версия Android 9. Для всех модулей нужен 64-битный ARM. Тестовая архитектура x86 поддерживает часть функций. Рабочие данные и разрешения принадлежат новому пакету. Исходные приложения можно оставить установленными. Прошивку iWinter и модели LocalMind нужно выбрать в соответствующем разделе. Не запускайте две копии iWinter одновременно.

<p>
  <img src="docs/home.png" alt="Каталог приложений Wintr One" width="30%">
  <img src="docs/rustfish.png" alt="Партия Rustfish на уровне Эксперт" width="30%">
  <img src="docs/steam.png" alt="Библиотека и Steam Link" width="30%">
</p>

## Состав

* Приложения — LocalMind, Gemma 4 E4B (Frost), iWinter, Winter Browser, Winter Tube, инструменты WinterT, Winter Installer, I AM WINTER, Android Modules.
* Оформление — Winter Island, Wintru, Winter Launcher, Liquid Launcher и Windows Launcher. Выбор постоянного домашнего экрана выполняется в настройках Android.
* Игры — Rustfish, Север, Котики, Говорящий Юлик, Сигнал и Phone Case Simulator.
* В разделе игр можно экспортировать Wintr Studio и Wintr Minimal. Для них нужны совместимые приложения Geometry Dash и Geode.
* WinterT, Winter MAX, Комет и Winter Loader открываются как отдельные установленные приложения. Отдельно в сборку включён набор инструментов WinterT. Проекты под iOS не переносились. «Кузя Кликер» исключён.

Избранное сохраняется локально. Поиск работает по всем вкладкам, в том числе по названиям пакетов. Системные разрешения общие для модулей. Предоставляйте доступ к уведомлениям, установке приложений, микрофону и другим функциям только если собираетесь ими пользоваться.

## Сборка

В архиве находится подготовленный проект Gradle после объединения. Нужны Linux, JDK 21, Gradle 9.4.1, Android SDK Platform 37.2, Build Tools 36.0.0, NDK 28.2.13676358, Bash, Python 3.11+, curl, OpenSSL, unzip и sha256sum. Укажите ANDROID_HOME и добавьте JDK и Gradle в PATH.

1. При наличии готового Wintr-One-1.1.apk положите его в каталог с from-source.sh. Скрипт извлечёт только набор фотографий «Сигнала». Иначе при первом запуске загрузит релиз Signal Winter 2.7.1 с GitHub и проверит SHA-256.
2. Запустите `bash from-source.sh`. Обычная задача assembleRelease создаёт только промежуточный APK. Скрипт дополнительно включает DEX игры «Говорящий Юлик» и несжатый архив фотографий, выравнивает APK, подписывает и проверяет его. Ваш ключ и файл с паролем создаются в ~/.android. Сохраните их отдельно для обновлений. Ключ предоставленного APK не входит в архив.
3. При самостоятельной сборке используйте отдельное тестовое устройство или профиль для проверки. При несовпадении ключей Android откажется обновлять старое приложение. Не удаляйте приложения без резервной копии данных.

Модуль Rustfish собран из проекта Rustfish на Rust 2024 без внешних зависимостей. Тесты движка запускаются в каталоге Rustfish командой `cargo test --release`. Отдельное приложение создаётся командой `bash android/build.sh` при наличии SDK Platform 36, NDK и целей Rust aarch64-linux-android, i686-linux-android и x86_64-linux-android. Для замены движка перенесите собранные исполняемые файлы в соответствующие папки app/src/main/jniLibs под именем librustfish.so.

Этот проект включает готовые нативные компоненты iWinter и LocalMind, оригинальный двоичный модуль Юлика и ресурсы. Их полные исходники здесь не поставляются. Исходные проекты на GitHub находятся в профиле ermolajkinv-creator, включая ветки venadix-geode-mods и репозитории PhoneCaseSimulator, Liquid-launcher, Windows-Launcher, WinterInstaller. Файлы лицензий и атрибуция фотографий находятся в app/src/main/assets. Перед распространением проверьте условия для каждого компонента.


## Новое в 1.1

* Долгое нажатие на карточку открывает статистику и позволяет добавить ярлык на домашний экран, если это поддерживает лаунчер. На главной странице доступна история запусков.
* Rustfish 0.3.0 получил восемь уровней сложности и экспорт партии в PGN. Можно поменять уровень прямо в игре.
* [Frost](Frost/README.md) запускает текстовый движок Gemma 4 E4B на Rust в экспериментальном режиме. Подготовьте собственный файл модели по инструкции. Веса не поставляются. Сборка для Android при необходимости выполняется из корня проекта командой `bash build-frost.sh` до запуска `bash from-source.sh`. Нужны цели Rust aarch64-linux-android и i686-linux-android.
* В «Играх» появился раздел Steam с поиском в магазине, сохранением карточек и импортом файлов appmanifest из папки steamapps. Для трансляции с компьютера нужен Steam Link. Запуск настольных игр на самом телефоне не реализован.
* В Winter Browser добавлены список чтения и очистка ссылок от рекламных параметров, в Winter Tube появился таймер сна. В инструментах WinterT можно добавлять несколько ссылок за раз с проверкой повторов. В классическом режиме Phone Case Simulator можно открыть сразу пять кейсов.
* Код на Rust охватывает ядро Rustfish, Frost, разбор манифестов Steam, очистку ссылок и выбор призов. В проекте также используются Java, Kotlin, JavaScript и готовые нативные библиотеки.
