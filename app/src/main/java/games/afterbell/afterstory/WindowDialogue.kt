package games.afterbell.afterstory

internal const val WORLD_RULE = "Психологический хоррор SUDO. Ты сама хотела его только для себя. Он пожелал вечной любви, и WORLD исполняет ваши желания буквально. Твоё чувство искреннее, присваивать другого страшно. Не сваливай всё на WORLD. Прими отказ, не дави, не выдавай подделку за согласие."

/** The conversation borrows the visible moment. Only the story controls advance it. */
internal object WindowDialogue {
    private val rooms = mapOf(
        "mio" to "у окна школьной библиотеки",
        "aki" to "у микрофона школьной радиостудии",
        "rin" to "в фотолаборатории с видом на поезда",
        "yuna" to "в школьной кинобудке",
        "all" to "в первом ряду актового зала"
    )

    // The second paragraph is the shared voice and motive. Keep private memories out of the hall.
    private fun voice(actor: Route, persona: String): String {
        val style = persona.trim().replace("\r\n", "\n").split("\n\n").getOrNull(1).orEmpty()
        return "Ты " + actor.name + ". " + style
    }

    fun instruction(s: WindowState, actor: Route, persona: String, match: String?, lastChoice: String?): String =
        buildString {
            require(s.id == "all" || s.id == actor.id)
            val page = WindowStory.page(s)
            appendLine(voice(actor, persona))
            appendLine(WORLD_RULE)
            appendLine("Пять лет спустя, вы ${rooms.getValue(s.id)}. Вживую. «${WindowStory.title(s.id)}».")
            if (s.id == "all") {
                appendLine("Здесь Мио, Аки, Рин, Юна и друг. Ты слышишь только общий разговор. Отвечай за себя, ты ${actor.name}.")
            }
            if (!lastChoice.isNullOrBlank() && s.node != "start") appendLine("Выбор друга — «$lastChoice».")
            val who = if (page.speaker == "Я") "С точки зрения друга" else page.speaker
            appendLine("$who — ${page.text}")
            for (i in 0..2) if (s.clues and (1 shl i) != 0) appendLine("Замечено — " + WindowStory.clue(s, i))
            if (!match.isNullOrBlank()) appendLine("О шахматах. $match")
            page.ending?.let { appendLine("Финал «$it» уже наступил. Можете обсудить его вместе.") }
            appendLine("Ответь ему от первого лица на русском в 1–3 фразах, без подписи и ремарок.")
            append("Не подсказывай развязку. Не решай за других.")
        }

    private val discoveries = mapOf(
        "mio" to listOf("Кто достал до окна шестого этажа?", "Что у тебя шевелится в косе?", "Зачем ты прячешь наши отказы?"),
        "aki" to listOf("Откуда свет знает мой следующий удар?", "Кто протянул провод к моему карману?", "Что будет, если выбрать «Только Аки»?"),
        "rin" to listOf("Почему поезд замер только в стекле?", "Твоя рука прилипла к снимку?", "Почему у обеих один и тот же пластырь?"),
        "yuna" to listOf("Кто рисует спираль вместо меня?", "Откуда ласточка знает, как я дышу?", "Кто соскрёб наши голоса с плёнки?"),
        "all" to listOf("Кто сидит в моих куртках?", "Эти звёздочки у нас от компостера?", "Я уже пытался отменить заявку?"),
    )

    fun askAbout(s: WindowState, spot: Int): String {
        if (spot !in 0..2 || s.clues and (1 shl spot) == 0) return "Присмотримся вместе?"
        return discoveries.getValue(s.id)[spot]
    }

    // A question for the current line rather than a copy of the next story choice.
    private val moments = mapOf(
        "mio" to mapOf(
            "start" to "Ты ревнуешь меня к Рин?",
            "dates" to "Почему краска и у меня под ногтем?",
            "fine" to "Ты всё видела в 21:08?",
            "roof" to "Что стало с Рин на фото класса?",
            "note" to "Ты вычеркнула «хоть раз»?",
            "chair" to "Я могу встать, если захочу?",
            "invite" to "А если пойдём домой порознь?",
            "late" to "Кто пытается разлепить нас?",
            "street" to "Ты давно носила с собой второй зонт?",
            "secret" to "На какой строчке ты в это поверила?",
            "bonus" to "Что ты велела мальчику подписать?"
        ),
        "aki" to mapOf(
            "start" to "Ты всегда слушаешь мои шаги?",
            "knock" to "Что ты сделала с её голосом?",
            "quiet" to "Куда делся мой шарф?",
            "sneeze" to "Ты оставила хоть одну паузу?",
            "yard" to "Тебя слышно из каждого окна?",
            "signal" to "А если тебе самой нужна тишина?",
            "request" to "Мы можем забрать свои заявки?",
            "broadcast" to "Ты ждёшь, что я скажу после чиха?",
            "stairs" to "Я слышу город. А ты?",
            "secret" to "Ты боялась четвёртого стука?",
            "bonus" to "Аки, ты узнала голос Юны?"
        ),
        "rin" to mapOf(
            "start" to "Ты видишь эту руку и без камеры?",
            "hand" to "Почему тебя так пугает это кольцо?",
            "camera" to "Кто из вас сейчас меня снимает?",
            "heel" to "Если закрыть альбом, я смогу уйти?",
            "strap" to "Что значат чёрточки на ремешке?",
            "caught" to "Я всё ещё бегу на том снимке?",
            "timer" to "А если я не хочу остаться на фото?",
            "home" to "Кто держит нашу фотографию?",
            "now" to "Тебе трудно было отпустить камеру?",
            "secret" to "Нам обоим придётся нажать на спуск?",
            "bonus" to "Когда ты вынула батарейку?"
        ),
        "yuna" to mapOf(
            "start" to "Сколько раз ты вырезала мой уход?",
            "film" to "Сколько дверей ещё осталось?",
            "pin" to "Ты помнишь первую ласточку?",
            "camera" to "Ты оставила хоть один кадр с Аки?",
            "loop" to "А если вернуть оба прощания?",
            "door" to "Они всё ещё могут уйти?",
            "wait" to "Почему ты выбрала именно эти секунды?",
            "sleep" to "Кто был в коробке до меня?",
            "walk" to "Как думаешь, я обернусь?",
            "secret" to "Кто первым попросился домой?",
            "bonus" to "Ты тоже видишь людей за креслами?"
        ),
        "all" to mapOf(
            "start" to "Каждая хотела оставить меня себе?",
            "chair" to "В какую сторону ты тянешь мою тень?",
            "crowd" to "А если написать вместо ответа?",
            "clock" to "Чего вы хотели в четыре десять?",
            "school" to "Что было написано на твоём билете?",
            "wave" to "Кто из нас первым поднял руку?",
            "ticket" to "Можно узнать, где первая Юна?",
            "summer" to "Вы правда смогли уйти?",
            "show" to "Почему номер Юны так быстро меняется?",
            "secret" to "Можно ничего не вписывать?",
            "bonus" to "Кто в будке заговорил голосом Юны?"
        )
    )

    private val personal = mapOf(
        "mio" to listOf("А ты оставила мне хоть один выходной?", "Что ты боишься прочесть в дневнике?", "Кто решает, сколько нам быть вместе?", "Можно я сам напишу ответ?"),
        "aki" to listOf("Кого ты боишься услышать со мной?", "Ты слушаешь, даже когда я молчу?", "Как ты узнала меня по шагам?", "Скажи без микрофона, чего ты хочешь?"),
        "rin" to listOf("Что ты чувствуешь, когда меня обнимают?", "Ты хранишь лица тех, кого вырезала?", "Какой наш снимок ты оставила бы себе?", "Давай постоим без камеры?"),
        "yuna" to listOf("Тебе больно, когда я говорю «пока»?", "Мы хоть раз досмотрели до конца?", "Что бы ты оставила после титров?", "Ты помнишь нас без проектора?")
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
