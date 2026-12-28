package com.localmind.chat

/** Standalone JVM test. Compile with PhonePlan.kt. */
fun main() {
    val plan = PhonePlan
    val batch = plan.split("Громкость 40%\nТаймер на 1 час 3 минуты 5 секунд; Открой Wi-Fi и потом Запусти Rustfish")
        .map { checkNotNull(plan.direct(it)) { it } }
    check(batch.size == 4)
    check(batch[0] == PhoneStep(PhoneKind.VOLUME, number = 40))
    check(batch[1] == PhoneStep(PhoneKind.TIMER, number = 3785))
    check(batch[2].kind == PhoneKind.WIFI)
    check(batch[3].text == "Rustfish")
    check(plan.direct("Открой SUDO: After Story")?.text == "SUDO: After Story")
    check(plan.direct("Установи будильник на 07:30")?.number == 450)
    check(plan.direct("Покажи на карте Нижний Новгород")?.text == "Нижний Новгород")
    check(plan.direct("Найди книги о космосе")?.kind == PhoneKind.SEARCH)
    check(plan.direct("Открой Bluetooth")?.kind == PhoneKind.BLUETOOTH)
    check(plan.direct("Громкость 0%")?.number == 0)
    check(plan.direct("Громкость 100%")?.number == 100)
    check(plan.direct("Набери +7 (999) 123-45-67")?.address == "+79991234567")
    val sms = plan.split("СМС +7 (999) 123-45-67: привет; и потом открой камеру").single()
    check(plan.direct(sms) == PhoneStep(PhoneKind.SMS, text = "привет; и потом открой камеру", address = "+79991234567"))
    check(plan.direct("Поделись текстом: Я дома")?.text == "Я дома")
    for (bad in listOf("Громкость 110%", "Громкость -30%", "Громкость 23.5%", "Громкость 2 или 7%",
        "Поставь таймер на 0 минут", "Таймер на 1.5 часа", "Таймер -2 мин", "Таймер 25 часов",
        "Будильник на 25:00", "Будильник на 03:60", "Набери *100#", "СМС 123", "Не открывай камеру")) {
        check(plan.direct(bad) == null) { bad }
    }
    check(runCatching { plan.split("один;два;три;четыре;пять") }.isFailure)
    check(plan.interpret("Покажи где Казань", "MAP|Казань")?.text == "Казань")
    check(plan.interpret("Покажи где Казань", "MAP|Москва") == null)
    check(plan.interpret("Поставь на 14:29", "ALARM")?.number == 869)
    check(plan.interpret("Тише на 25%", "VOLUME|100") == null)
    check(plan.interpret("Не надо", "CAMERA") == null)
    check(plan.interpret("Карта", "CAMERA\nSETTINGS") == null)
    check(plan.interpret("Включи игру", "APP|system") == null)
    check(plan.interpret("Что угодно", "SHELL|любая команда") == null)
    check(plan.interpret("Позвони", "DIAL|555") == null)
    println("PASS PhonePlan: Russian actions, explicit recipients, invalid requests, bounded plans, AI whitelist")
}
