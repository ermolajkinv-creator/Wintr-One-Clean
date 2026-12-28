package games.afterbell.afterstory

internal const val WORLD_RULE = "Психологический хоррор SUDO. Из страха остаться одному герой пожелал, чтобы его всегда любили. WORLD подделывает согласие. У тебя своя воля. Не вознаграждай давление признаниями. Оставь место отказу и тишине."

/** The conversation borrows the visible moment. Only the story controls advance it. */
internal object WindowDialogue {
    private val rooms = mapOf(
        "mio" to "у окна школьной библиотеки",
        "aki" to "у микрофона школьной радиостудии",
        "rin" to "в фотолаборатории с видом на поезда",
        "yuna" to "в школьной кинобудке",
        "all" to "в первом ряду актового зала"
    )

    // The full chat assets also contain plot reveals. Use the first sentence and
    // speech directions, leaving discoveries to the current page and inspected spots.
    private fun voice(actor: Route, persona: String): String {
        val paragraphs = persona.trim().replace("\r\n", "\n").split("\n\n")
        val intro = paragraphs.first().substringBefore('.').takeIf { it.startsWith("Ты " + actor.name) }
            ?: return "Ты ${actor.name}."
        val style = paragraphs.getOrNull(1).orEmpty().split(". ", limit = 3).take(2).joinToString(". ")
        return "$intro. $style".trim().trimEnd('.') + "."
    }

    fun instruction(s: WindowState, actor: Route, persona: String, match: String?, lastChoice: String?): String =
        buildString {
            require(s.id == "all" || s.id == actor.id)
            val page = WindowStory.page(s)
            appendLine(voice(actor, persona))
            appendLine(WORLD_RULE)
            appendLine("Спустя пять лет вы с другом встретились ${rooms.getValue(s.id)}. Вы рядом, говорите вживую. Сцена «${WindowStory.title(s.id)}».")
            if (s.id == "all") {
                appendLine("Здесь Мио, Аки, Рин, Юна и друг. Ты слышишь только общий разговор. Отвечай за себя, ты ${actor.name}.")
            }
            if (!lastChoice.isNullOrBlank() && s.node != "start") appendLine("Выбор друга — «$lastChoice».")
            val who = if (page.speaker == "Я") "С точки зрения друга" else page.speaker
            appendLine("$who — ${page.text}")
            for (i in 0..2) if (s.clues and (1 shl i) != 0) appendLine("Замечено — " + WindowStory.clue(s, i))
            if (!match.isNullOrBlank()) appendLine("Если речь зайдёт о шахматах, помни вашу партию. $match")
            page.ending?.let { appendLine("Финал «$it» уже наступил. Можете обсудить его вместе.") }
            appendLine("Отвечай на «ты» по-русски от первого лица, коротко, без подписи.")
            append("Не выдавай скрытые улики и финалы. Не решай за других.")
        }

    private val discoveries = mapOf(
        "mio" to listOf("Кто мог достать до стекла?", "Ты чувствуешь, как он шевелится?", "Что ты написала сегодня?"),
        "aki" to listOf("Почему свет меня опережает?", "Как давно мы так соединены?", "Кто подписал ручку?"),
        "rin" to listOf("Почему в стекле поезд не едет?", "Можно я помогу тебе отпустить фото?", "Обеих — это кого?"),
        "yuna" to listOf("Почему отражение рисует само?", "Кто приколол ласточку с той стороны?", "Куда делись обрезки плёнки?"),
        "all" to listOf("Как в зале оказались мои куртки?", "Откуда у нас одинаковые шрамы?", "Я уже пытался отменить заявку?"),
    )

    fun askAbout(s: WindowState, spot: Int): String {
        if (spot !in 0..2 || s.clues and (1 shl spot) == 0) return "Присмотримся вместе?"
        return discoveries.getValue(s.id)[spot]
    }

    // A question for the current line rather than a copy of the next story choice.
    private val moments = mapOf(
        "mio" to mapOf(
            "start" to "Что ты помнишь до провала?",
            "dates" to "Я сам поставил второй штамп?",
            "fine" to "Сколько раз ты шла до остановки?",
            "roof" to "Куда ты прячешь стул?",
            "note" to "Кто стёр одно слово?",
            "chair" to "А если я промолчу?",
            "invite" to "Ты можешь сказать это ещё раз?",
            "late" to "Ты слышишь голос с полки?",
            "street" to "Какой сегодня день?",
            "secret" to "Мне страшно ставить подпись. А тебе?",
            "bonus" to "У пятого моё лицо?"
        ),
        "aki" to mapOf(
            "start" to "Как я раньше не заметил четвёртый?",
            "knock" to "Тебе больно от стука?",
            "quiet" to "Кто ещё в студии?",
            "sneeze" to "Где кончается запись?",
            "yard" to "Ты видишь себя напротив?",
            "signal" to "Что ты пыталась сказать?",
            "request" to "А кто там всё время хлопает?",
            "broadcast" to "Ты тоже видишь этот красный свет?",
            "stairs" to "Я могу просто послушать?",
            "secret" to "Зачем мы заглушали конец?",
            "bonus" to "Она выбралась из студии?"
        ),
        "rin" to mapOf(
            "start" to "Почему у тебя дрожат пальцы?",
            "hand" to "Ты по какую сторону бумаги?",
            "camera" to "Вагон сейчас тронется?",
            "heel" to "Если закрыть альбом, ты сможешь идти?",
            "strap" to "У тебя остался след на шее?",
            "caught" to "Ты помнишь все сорок раз?",
            "timer" to "А ты какую жизнь выбрала бы?",
            "home" to "Почему дверь заперта снаружи?",
            "now" to "Как далеко уехал поезд?",
            "secret" to "Что случится, если не нажать?",
            "bonus" to "Могу я оставить тебе ключ?"
        ),
        "yuna" to mapOf(
            "start" to "Мы сейчас в фильме?",
            "film" to "В каком дубле ты ушла?",
            "pin" to "А у меня на экране есть значок?",
            "camera" to "Ты тоже хотела это вырезать?",
            "loop" to "Сколько было попыток?",
            "door" to "Они всё ещё могут уйти?",
            "wait" to "Что ты видишь за краем кадра?",
            "sleep" to "Кто был в коробке до меня?",
            "walk" to "Ты сама решила, куда пойти?",
            "secret" to "На второй дорожке мой голос?",
            "bonus" to "Ты тоже видишь людей за креслами?"
        ),
        "all" to mapOf(
            "start" to "Моя тень на месте?",
            "chair" to "У меня тоже так дрожат руки?",
            "crowd" to "А если написать вместо ответа?",
            "clock" to "Я помню лёд. Что было потом?",
            "school" to "Вы вообще можете отвернуться?",
            "wave" to "Кто из нас первым поднял руку?",
            "ticket" to "Можно узнать, где первая Юна?",
            "summer" to "Вы правда смогли уйти?",
            "show" to "Юна, какой у тебя теперь номер?",
            "secret" to "Можно ничего не вписывать?",
            "bonus" to "Как нам отличить тебя от записи?"
        )
    )

    private val personal = mapOf(
        "mio" to listOf("О чём ты хотела меня спросить?", "Как выглядит стёртый ответ?", "Кто открывает книгу ночью?", "Мне можно не отвечать сразу?"),
        "aki" to listOf("Как звучит твой голос без эфира?", "Что слышно в паузах?", "Помнишь наш условный стук?", "Зачем ты оставила микрофон?"),
        "rin" to listOf("Куда ты хотела уехать?", "Что останется за кадром?", "Какой снимок ты бы порвала?", "Тебе нужна помощь с камерой?"),
        "yuna" to listOf("Кто ещё в кинобудке?", "Когда закончится сеанс?", "Сколько лет этой плёнке?", "Как нам остановить проектор?")
    )

    fun suggestions(s: WindowState, actor: Route, turn: Int): List<String> {
        require(s.id == "all" || s.id == actor.id)
        val topic = moments.getValue(s.id).getValue(s.node)
        val questions = personal.getValue(actor.id)
        val n = turn.coerceAtLeast(0)
        val i = n % questions.size
        val seen = (0..2).filter { s.clues and (1 shl it) != 0 }
        // Alternate between the scene and a personal follow-up. Don't offer the
        // same question twice in a row when there is just one inspected spot.
        if (n % 2 == 1) return listOf(questions[i], questions[(i + 2) % questions.size])
        val follow = if (seen.isEmpty()) questions[(i + 2) % questions.size]
            else askAbout(s, seen[(n / 2) % seen.size])
        return listOf(topic, questions[i], follow)
    }
}
