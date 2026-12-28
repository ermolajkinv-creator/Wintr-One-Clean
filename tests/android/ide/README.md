# Проверка TerraCode IDE

Тестовый проект использует настоящие экраны IDE, редактор, файловое хранилище, тему и записи из манифеста TerraOne. Подготовка копирует эти файлы из приложения в каталог сборки. После изменений в приложении повторите подготовку.

Для запуска нужны JDK 21, Android SDK 36, Gradle 9.4.1 и Python 3. Из корня репозитория выполните

```bash
python3 tests/android/ide/prepare.py
gradle -p tests/android/ide testDebugUnitTest
```

Если инструментированные пакеты Android 15 и 16 уже скачаны, можно указать `-ProboSdkDir=/путь/к/robo-sdk`. Снимки экранов находятся в `tests/android/ide/build/screens`.

На телефоне и развёрнутом Fold тесты проверяют открытие стартового проекта, смену файла, сохранение правок при пересоздании экрана, отмену и применение предложений ИИ. На телефоне дополнительно проверяются поворот экрана, поиск с заменой, отмена и повтор правки. Отдельный тест проверяет, что при выделении фрагмента ИИ получает только этот фрагмент и что после применения правки остальной текст сохраняется.

Для запуска страницы проверяется передача проекта и файла в TerraPreview. Отрисовка сайта в WebView и ответ настоящей модели требуют отдельной проверки. В тесте `fixtures/TerraAssistant.kt` возвращает заранее заданный блок кода.

Файловое хранилище можно проверить отдельно на JVM

```bash
kotlinc app/src/main/java/com/localmind/chat/TerraProjects.kt tests/TerraProjectsTest.kt -include-runtime -d projects-test.jar
java -jar projects-test.jar
```

Проверка формирования файлов из чата, запуска JavaScript и отсутствия внешних запросов в Chromium требует Node.js с Playwright. Путь к системному Chromium можно передать в переменной `CHROMIUM`.

```bash
work=$(mktemp -d)
kotlinc app/src/main/java/com/localmind/chat/TerraCode.kt tests/TerraCodeTest.kt -include-runtime -d "$work/check.jar"
java -jar "$work/check.jar" "$work"
node tests/TerraPreviewTest.cjs "$work"
```
