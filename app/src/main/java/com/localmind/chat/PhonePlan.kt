package com.localmind.chat

/** Closed command vocabulary. Model output never becomes an intent, component, URL or shell string. */
internal enum class PhoneKind(val title: String) {
    WIFI("Настройки Wi-Fi"), BLUETOOTH("Настройки Bluetooth"), DISPLAY("Настройки экрана"),
    BATTERY("Экономия заряда"), SOUND("Настройки звука"), SETTINGS("Настройки Android"),
    CAMERA("Открыть камеру"), APP("Запустить приложение"), MAP("Найти на карте"),
    SEARCH("Поиск в интернете"), SHARE("Поделиться текстом"), DIAL("Открыть набор номера"),
    SMS("Черновик SMS"), VOLUME("Громкость медиа"), TIMER("Таймер"), ALARM("Будильник")
}

internal data class PhoneStep(val kind: PhoneKind, val text: String = "", val number: Int = 0, val address: String = "") {
    val detail: String get() = when (kind) {
        PhoneKind.VOLUME -> "$number % · музыка и видео"
        PhoneKind.TIMER -> listOf(number / 3600, number / 60 % 60, number % 60)
            .zip(listOf("ч", "мин", "с")).filter { it.first > 0 }.joinToString(" ") { (n, unit) -> "$n $unit" }
        PhoneKind.ALARM -> "%02d:%02d".format(java.util.Locale.ROOT, number / 60, number % 60)
        PhoneKind.DIAL -> address
        PhoneKind.SMS -> "$address\n$text"
        PhoneKind.WIFI, PhoneKind.BLUETOOTH, PhoneKind.DISPLAY, PhoneKind.BATTERY,
        PhoneKind.SOUND, PhoneKind.SETTINGS -> "Изменения выберешь в системном меню."
        PhoneKind.CAMERA -> "Снимок сделаешь сам."
        else -> text
    }
}

internal object PhonePlan {
    const val instruction = """Классифицируй одну просьбу о телефоне. Ответь ровно одной строкой, без пояснений.
Допустимые ответы: WIFI, BLUETOOTH, DISPLAY, BATTERY, SOUND, SETTINGS, CAMERA, VOLUME, TIMER, ALARM, DIAL, SMS.
Для APP|название, MAP|место, SEARCH|запрос, SHARE|текст после | дословно скопируй фрагмент просьбы.
Примеры: «Хочу глянуть ролики в YouTube» → APP|YouTube. «Где находится Казань» → MAP|Казань.
Для остальных просьб, отрицаний и неоднозначных команд ответь NONE. Ничего не выполняй."""
    private val separator = Regex("""\s*(?:;|\n|,?\s+(?:и\s+)?(?:потом|затем)\s+)\s*""", RegexOption.IGNORE_CASE)
    private val time = Regex("""(?<![\d:])(\d{1,2})[:.](\d\d)(?![\d:])""")
    private val percent = Regex("""(?<![\d.,+\-])(\d{1,3})\s*(?:%|процент(?:а|ов)?(?![\p{L}\d]))""")
    private val duration = Regex("""(?<![\d.,+\-])(\d{1,5})\s*(час(?:а|ов)?|ч|минут(?:у|ы)?|мин|м|секунд(?:у|ы)?|сек|с)(?![\p{L}\d])""")
    private val phone = Regex("""^\+?[\d(][\d ()-]*\d$""")
    private val negative = Regex("""(?:^|\s)(?:не|отмени|отмена|нельзя|запрети)(?:\s|$)""", RegexOption.IGNORE_CASE)
    private val commands = listOf(
        PhoneKind.MAP to Regex("""(?:найди |покажи |открой )?(?:на карт[ае]х?|карт[аы]|маршрут до|как добраться до|где находится)\s*:?\s+(.+)"""),
        PhoneKind.SHARE to Regex("""(?:поделись|поделиться|отправь текст)(?: текстом)?\s*:?\s+(.+)"""),
        PhoneKind.SEARCH to Regex("""(?:найди|поищи|загугли|поиск)(?: в интернете| в сети)?\s*:?\s+(.+)"""),
        PhoneKind.APP to Regex("""(?:открой|запусти|открыть|запустить|включи)(?: приложение| игру)?\s+(.+)""")
    )

    fun split(input: String): List<String> {
        require(input.none { it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069' || it == '\u0000' }) {
            "Удали невидимые управляющие символы из команды."
        }
        val lines = input.trim().lines().map { it.trim() }.filter { it.isNotBlank() }
        val parts = lines.flatMap { line ->
            // Preserve message text, including semicolons and words such as "затем".
            if (line.lowercase().startsWith("подел") || line.contains("sms", true) || line.contains("смс", true)) listOf(line)
            else separator.split(line)
        }
        require(parts.size in 1..4 && parts.none { it.isBlank() }) { "Введи от одной до четырёх команд, каждую с новой строки." }
        return parts
    }

    private fun tail(s: String) = s.trim().trim('«', '»', '"').trim()

    private fun numeric(kind: PhoneKind, source: String): PhoneStep? {
        val n = when (kind) {
            PhoneKind.VOLUME -> {
                val match = percent.findAll(source).singleOrNull() ?: return null
                if (source.removeRange(match.range).any(Char::isDigit)) return null
                match.groupValues[1].toInt().takeIf { it <= 100 } ?: return null
            }
            PhoneKind.ALARM -> {
                val match = time.findAll(source).singleOrNull() ?: return null
                if (source.removeRange(match.range).any(Char::isDigit)) return null
                val h = match.groupValues[1].toInt()
                val m = match.groupValues[2].toInt()
                if (h > 23 || m > 59) return null
                h * 60 + m
            }
            PhoneKind.TIMER -> {
                if (duration.replace(source, "").any(Char::isDigit)) return null
                val seconds = duration.findAll(source).sumOf { match ->
                    match.groupValues[1].toLong() * when (match.groupValues[2].first()) {
                        'ч' -> 3600
                        'м' -> 60
                        else -> 1
                    }
                }
                if (seconds !in 1..86400) return null
                seconds.toInt()
            }
            else -> return null
        }
        return PhoneStep(kind, number = n)
    }

    private fun contact(kind: PhoneKind, source: String): PhoneStep? {
        val raw = source.substringBefore(':').dropWhile { !it.isDigit() && it != '+' && it != '(' }.trim()
        if (!phone.matches(raw)) return null
        val digits = raw.filter(Char::isDigit)
        if (digits.length !in 3..15 || digits.any { it !in '0'..'9' }) return null
        val address = (if (raw.startsWith('+')) "+" else "") + digits
        val body = source.substringAfter(':', "").trim()
        if ((kind == PhoneKind.SMS) != body.isNotBlank()) return null
        return PhoneStep(kind, text = body, address = address)
    }

    fun direct(source: String): PhoneStep? {
        val input = source.trim().removePrefix("Пожалуйста, ").removePrefix("пожалуйста, ")
        val s = input.lowercase().replace('ё','е')
        if (s.startsWith("подел") || s.startsWith("отправь текст")) {
            val value = commands.first { it.first == PhoneKind.SHARE }.second.matchEntire(s)?.groups?.get(1) ?: return null
            return PhoneStep(PhoneKind.SHARE, tail(input.substring(value.range))).takeIf { it.text.isNotBlank() }
        }
        if (negative.containsMatchIn(s.substringBefore(':'))) return null
        if (Regex("""^(?:(?:отправь|напиши|подготовь) )?(?:смс|sms)\s+""").containsMatchIn(s))
            return contact(PhoneKind.SMS, input)
        if (Regex("""^(?:позвони|набери|набрать|вызов)\s+""").containsMatchIn(s))
            return contact(PhoneKind.DIAL, input)
        val topic = s.removeSuffix(".").replace(Regex("""^(?:(?:включи|выключи|открой|покажи|запусти|открыть) )?(?:настройки )?"""), "")
        val kind = when (topic) {
            "wi-fi", "wifi", "вайфай", "вай-фай", "вай фай" -> PhoneKind.WIFI
            "bluetooth", "блютуз", "блютус" -> PhoneKind.BLUETOOTH
            "экран", "экрана", "яркость", "дисплей" -> PhoneKind.DISPLAY
            "батарея", "батареи", "экономию заряда", "энергосбережение" -> PhoneKind.BATTERY
            "звук", "звука", "громкость" -> PhoneKind.SOUND
            "настройки", "android" -> PhoneKind.SETTINGS
            "камеру", "камера" -> PhoneKind.CAMERA
            else -> null
        }
        if (kind != null) return PhoneStep(kind)
        if (s.contains("таймер")) return numeric(PhoneKind.TIMER, s)
        if (s.contains("будильник") || s.startsWith("разбуди")) return numeric(PhoneKind.ALARM, s)
        if (s.contains("громкост") || s.startsWith("звук ")) return numeric(PhoneKind.VOLUME, s)
        for ((target, pattern) in commands) {
            val match = pattern.matchEntire(s)?.groups?.get(1) ?: continue
            val value = tail(input.substring(match.range))
            return PhoneStep(target, value).takeIf { value.isNotBlank() }
        }
        return null
    }

    /** Validate all parameters against the user's words, including digits and message content. */
    fun interpret(source: String, reply: String): PhoneStep? {
        if (negative.containsMatchIn(source.substringBefore(':'))) return null
        val answer = reply.trim()
        if ('\n' in answer || '\r' in answer || answer.count { it == '|' } > 1) return null
        val kind = PhoneKind.values().find { it.name == answer.substringBefore('|').trim() } ?: return null
        if (kind in listOf(PhoneKind.APP, PhoneKind.MAP, PhoneKind.SEARCH, PhoneKind.SHARE)) {
            val arg = answer.substringAfter('|', "").trim()
            if (arg.isBlank() || !source.contains(arg)) return null
            return PhoneStep(kind, arg)
        }
        if ('|' in answer) return null
        return when (kind) {
            PhoneKind.TIMER, PhoneKind.VOLUME, PhoneKind.ALARM -> numeric(kind, source.lowercase())
            PhoneKind.DIAL, PhoneKind.SMS -> contact(kind, source)
            else -> PhoneStep(kind)
        }
    }
}
