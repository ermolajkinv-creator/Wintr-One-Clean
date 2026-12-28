# Команды телефона

Для тестов интерфейса нужны Android SDK 36, JDK 21 и Gradle 9.4.1. Запуск из корня проекта

```bash
python3 tests/android/phone/prepare.py
gradle -p tests/android/phone testDebugUnitTest
```

Robolectric загружает настоящий экран, маршрутизатор и разбор команд. Ответ модели для теста задаётся в `fixtures/TerraAssistant.kt`. Проверки охватывают телефон и складной экран, таймер, будильник, системное меню, карту, черновик SMS, отдельное подтверждение каждого шага и отмену старого плана при редактировании. Проверяется передача запроса Android. Реальная работа приложения часов, камеры или карт зависит от доступных обработчиков устройства. Скриншоты появятся в `tests/android/phone/build/screens`.

Проверка распознавания команд без Android

```bash
kotlinc app/src/main/java/com/localmind/chat/PhonePlan.kt tests/PhonePlanTest.kt -include-runtime -d phone-test.jar
java -jar phone-test.jar
```
