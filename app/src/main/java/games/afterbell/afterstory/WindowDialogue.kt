package games.afterbell.afterstory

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
            appendLine("Откликнись на последнюю реплику друга. Говори на «ты», по-русски, от первого лица, в 1–3 фразах без подписи.")
            append("Уважай его выбор. Не раскрывай ненайденные улики, чужие разговоры и будущие события. Не решай за других и не меняй ход игры.")
        }

    private val discoveries = mapOf(
        "mio" to listOf("Окно дописывает букву «З»?", "Откуда точки на ластике?", "Зачем книге два переплёта?"),
        "aki" to listOf("Свет тоже стучит в такт?", "А пятка у тебя тоже в эфире?", "Кто нарисовал крыло на кнопке?"),
        "rin" to listOf("Кто красил доску на скамейке?", "Под пальцем ещё один уголок?", "Почему «05» видно только в зеркале?"),
        "yuna" to listOf("Кого видно сквозь прорезь?", "Когда у ласточки погнулся хвост?", "Для чего две дырочки в плёнке?"),
        "all" to listOf("Мы сидим по эту сторону экрана?", "Звёздочку можно оставить на память?", "Чей почерк на пятом билете?")
    )

    fun askAbout(s: WindowState, spot: Int): String {
        if (spot !in 0..2 || s.clues and (1 shl spot) == 0) return "Присмотримся вместе?"
        return discoveries.getValue(s.id)[spot]
    }

    // A question for the current line rather than a copy of the next story choice.
    private val moments = mapOf(
        "mio" to mapOf(
            "start" to "А ты помнишь обе субботы?",
            "dates" to "Печати всегда так рисовали?",
            "fine" to "А сдачу принимаешь вафлями?",
            "roof" to "На моём было удобнее?",
            "note" to "Мы можем оставить пробел?",
            "chair" to "У меня тоже дрожат. Видишь?",
            "invite" to "А ты куда хочешь?",
            "secret" to "Почему стул растёт задом наперёд?",
            "late" to "Доброе утро. Выспалась?",
            "street" to "Вот так держать зонт удобно?",
            "bonus" to "Сохраним рисунки для Юны?"
        ),
        "aki" to mapOf(
            "start" to "У нас завёлся слушатель?",
            "knock" to "Чих тоже часть пароля?",
            "quiet" to "Давай задержим дыхание вдвоём",
            "sneeze" to "А тоннель был из чего?",
            "yard" to "Узнаёшь свой старый голос?",
            "signal" to "А нам точно рады наверху?",
            "request" to "Я правда так говорю?",
            "broadcast" to "Весь двор услышал. А ты рада?",
            "stairs" to "Можно я тоже шёпотом?",
            "secret" to "В паузах что-нибудь слышно?",
            "bonus" to "Аки, почему провод забыли?"
        ),
        "rin" to mapOf(
            "start" to "Ты отражение тоже считаешь?",
            "hand" to "Кому махнула третья рука?",
            "camera" to "Можно поближе к свету?",
            "heel" to "А ты в чём за мной бежала?",
            "strap" to "Кадр изменился у нас обоих?",
            "caught" to "Что бы ты сказала мне тогда?",
            "timer" to "Ты тоже вернулась за мной?",
            "home" to "Теперь у нас три тени?",
            "now" to "Что ты почувствовала на плече?",
            "secret" to "Записка была между ними всё лето?",
            "bonus" to "Подарим Юне этот кадр?"
        ),
        "yuna" to mapOf(
            "start" to "А с той стороны я был виден?",
            "film" to "Каково это — стать размером с дом?",
            "pin" to "В каком кинотеатре ей понравилось?",
            "camera" to "Ты сама хочешь это увидеть?",
            "loop" to "Хотя бы оценки уцелели?",
            "door" to "Сколько секунд я продержался?",
            "wait" to "Ты сразу поняла, зачем я приходил?",
            "sleep" to "Тебе хватает рукава?",
            "walk" to "Куда летим, ласточка?",
            "secret" to "Нас сейчас кто-то снимает?",
            "bonus" to "Как будем делить первый ряд?"
        ),
        "all" to mapOf(
            "start" to "Кому уступить моё место?",
            "chair" to "Как он проехал по ступенькам?",
            "crowd" to "Кто у нас сегодня за билетёра?",
            "clock" to "Вы тогда тоже смотрели наверх?",
            "school" to "А круг попал на наши лица?",
            "wave" to "Какая из них помахала первой?",
            "ticket" to "Помните, как я бежал обратно?",
            "secret" to "Узнаёшь голос из двора?",
            "summer" to "Ещё раз хором?",
            "show" to "Слышишь, ещё хлопают?",
            "bonus" to "Договорились. Где встречаемся?"
        )
    )

    private val personal = mapOf(
        "mio" to listOf(
            "Что бы ты написала на полях?", "Какой день оставим себе?",
            "Научишь меня читать твои пометки?", "Как ты выбираешь, что запомнить?",
            "Я бы тут загнул уголок", "А мои каракули ещё узнаёшь?"
        ),
        "aki" to listOf(
            "Как звучат пять лет тишины?", "Узнаешь меня по шагам?",
            "Как бы ты объявила нашу встречу?", "Какой звук ты бы сохранила?",
            "Это у тебя голос дрогнул?", "Попробуем минуту без эфира?"
        ),
        "rin" to listOf(
            "А ты попала в общий альбом?", "Что останется за кадром?",
            "Как бы ты назвала этот снимок?", "Можно тебя сфотографировать?",
            "Свет как в тот день, да?", "Что ты заметила первым делом?"
        ),
        "yuna" to listOf(
            "Где твоё любимое место в зале?", "Каким фильмом был бы наш вечер?",
            "Давно ты сама сидела в первом ряду?", "Как бы ты сняла эту встречу?",
            "В твоём кино я хорошо играл?", "Посидим, пока не включили свет?"
        )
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
