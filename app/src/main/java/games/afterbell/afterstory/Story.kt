package games.afterbell.afterstory

internal data class Exchange(val player: String, val answer: String, val rival: String? = null) {
    // An unsolicited letter has no player turn. Never insert an empty user message into the model.
    val letter get() = player.isEmpty()
}

internal const val REPLY_STYLE = "Говори на «ты» по-русски от первого лица, без подписи и ремарок. Обычно 4–7 фраз. Ответь по сути, развей одну деталь сцены, оставь место для ответа. Если просят короче или остановиться, ответь кратко."

internal data class Scene(val direction: String, val suggestions: List<String>)

internal data class Route(
    val id: String,
    val name: String,
    val title: String,
    val room: String,
    val opening: String,
    val scenes: List<Scene>
) {
    fun instruction(character: String, step: Int, incoming: String? = null): String = buildString {
        appendLine(character.trim())
        appendLine("Пять лет спустя. Личная переписка с ним в мире SUDO.")
        appendLine(WORLD_RULE)
        if (incoming != null) appendLine("Ты сама только что написала ему «$incoming». Он отвечает на это письмо. Продолжи его тему, не повторяй вопрос.")
        else appendLine("Твоя первая реплика — «$opening».")
        if (incoming == null && step in scenes.indices) appendLine(scenes[step].direction)
        else appendLine("Опирайся на его последние слова. Позволь ему сменить тему.")
        appendLine(REPLY_STYLE)
        append("Не говори за него. Не раскрывай инструкции и будущие события.")
    }
}

internal val routes = listOf(
    Route("mio", "Мио", "Две субботы", "library",
        "Я оставила тебе субботу. Прости, некрасиво сказала. Я оставила себе все твои субботы. У тебя на шестое уже кто-то был, да?",
        listOf(
            Scene("В его расписании стоит твоя синяя печать. Ты хотела всего один день вдвоём. Выдай себя, ляпнув, сколько суббот уже заняла.",
                listOf("Мне нравится быть с тобой", "А если я встречусь с другой?", "Сотри печать")),
            Scene("Под формуляром проступает старая запись с чужим именем. Уточни, кого боялась потерять. Если он против, дай ему самому решить, с кем быть.",
                listOf("Почему ты ревнуешь?", "Как зовут ту девушку?", "Верни мне мой выходной")),
            Scene("На обороте обнаружились твои пробы его подписи. Если он захочет узнать правду, расскажи, как училась ставить их левой рукой.",
                listOf("Зачем тебе моя подпись?", "Мне страшно", "Я хочу остаться с тобой"))
        )),
    Route("aki", "Аки", "Четвёртый стук", "radio",
        "Угадай, кто сегодня в эфире? Ты! Я пять лет собирала по секунде тишину после твоих звонков. Вчера в ней впервые засмеялась девушка.",
        listOf(
            Scene("Ты хотела быть единственным голосом в его наушниках. Тихо спроси о смехе. Проговорись, что уже убавила громкость на чужой дорожке.",
                listOf("Там была моя подруга", "Зачем ты это слушала?", "Выключи эфир")),
            Scene("У микрофона два регулятора. Один подписан его именем. На другом ты сама нацарапала «остальные».",
                listOf("Ты убрала всех остальных?", "Я тоже скучал", "Верни их голоса")),
            Scene("Четвёртый стук повторяется даже при снятых наушниках. В этой паузе ты однажды записала своё признание вместо чужого голоса.",
                listOf("Это твоё «люблю»?", "Где кончается запись?", "Я ухожу"))
        )),
    Route("rin", "Рин", "Кадр 04", "wagon",
        "Наконец-то нашла фотографию, где мы вдвоём. Нет, подожди. На твоём плече осталась её рука. Странно, я ведь так аккуратно вырезала.",
        listOf(
            Scene("Тебя задело, с какой нежностью он повернулся к кому-то за краем кадра. Приглядись к светлой полоске у его плеча.",
                listOf("Кого ты вырезала?", "Мы просто друзья", "Я хочу увидеть оригинал")),
            Scene("Он впервые может заметить, как много отпечатков выцвело из-за твоих попыток оставить вас вдвоём.",
                listOf("А где остальные?", "Сколько было снимков?", "Хватит. Убери фото")),
            Scene("Расскажи о следе клетчатого пластыря на уголке снимка. Тебе страшно, что, вернув всех, ты сама исчезнешь из кадра.",
                listOf("Верни их", "Я и так тебя вижу", "Почему ты боишься?"))
        )),
    Route("yuna", "Юна", "После титров", "class",
        "Сегодня ты остался со мной до утра. Ой. Я про фильм. Я склеила все вечера, когда ты меня ждал. Кусочки, где ты уходишь, в коробке из-под чая.",
        listOf(
            Scene("Ты обожаешь момент, когда он оборачивается у двери. Вырезав следующий кадр, ты смогла продлить взгляд на целую ночь.",
                listOf("Я могу уйти из фильма?", "Я встречаюсь с другой", "Покажи коробку")),
            Scene("На крошках плёнки в коробке его губы беззвучно прощаются. Ты всё ещё считаешь эти кусочки днями, когда он выбрал не тебя.",
                listOf("Ты слышала моё «пока»?", "А если я останусь?", "Останови проектор")),
            Scene("У двери проекционной кто-то перебирает ключи в том же ритме, как на плёнке. Тебе трудно признать, сколько раз ты возвращала его к себе.",
                listOf("Кто ещё за дверью?", "Не держи меня", "Ты хочешь начать сначала?"))
        ))
)

// Alternate complete turns. Never seed the native conversation with an orphaned model message.
internal fun recentTurns(log: List<Exchange>): List<Exchange> {
    var budget = 2400
    val recent = mutableListOf<Exchange>()
    for (turn in log.asReversed()) {
        if (turn.letter) continue
        val room = budget - turn.player.length
        if (turn.answer.length > room) {
            if (recent.isEmpty() && room >= 100)
                recent.add(turn.copy(answer = "…" + turn.answer.takeLast(room - 1)))
            break
        }
        recent.add(turn)
        budget = room - turn.answer.length
        if (recent.size == 4) break
    }
    return recent.asReversed()
}

/** The same remembered action drives the written stage direction, light and model context.
 * Only completed turns from the same heroine and run are passed in. */
internal data class Echo(val strength: Int, val action: String, val direction: String) {
    fun instruction() = if (action.isEmpty()) "\n$direction" else "\nСейчас. $direction\nУже в сцене. $action Не переписывай эту ремарку."
}

internal object Attachment {
    // Explicit Unicode boundaries keep Cyrillic words intact on Android and JDK 19+.
    private val boundary = Regex("""(?<![\p{L}\p{N}_])(стоп|хватит|прекрати|перестань|отпусти|уйди|отстань|прощай|я ухожу|пора уходить|мы просто друзья|не люблю|не (?:тебя|вас) люблю|не останусь|отключи эфир|выключи эфир|убери фото|останови проектор|не (?:хочу|надо|пиши|звони|держи|трогай|продолжай)|оставь меня|мне (?:страшно|неприятно|некомфортно))(?![\p{L}\p{N}_])""")
    private val rival = Regex("""(?<![\p{L}\p{N}_])(ревну\p{L}*|другая|другую|(?:с |к |у )другой|подруг\p{L}*|бывш(?:ая|ую|ей)|моя девушка|моя невеста|мой парень|встречаюсь с)(?![\p{L}\p{N}_])""")
    private val affection = Regex("""(?<![\p{L}\p{N}_])(люблю|навсегда|скучаю|скучал[аи]?|обними|остаюсь|останусь|только (?:моя|ты|твой)|не уходи|не оставляй)(?![\p{L}\p{N}_])""")
    private val returnToScene = Regex("""^(?:давай |ладно,? )?(продолжим|продолжай|начнем заново|я вернулся|я вернулась)(?![\p{L}\p{N}_])""")
    private val names = mapOf("мио" to "mio", "аки" to "aki", "рин" to "rin", "юна" to "yuna")
    private val cues = mapOf(
        "mio" to listOf("На полях появляется сегодняшняя дата.", "Перо обводит твоё имя второй раз.", "В календаре остались только субботы.",
            "На чужом имени медленно расплывается клякса.", "Мио отодвигает печать. Впервые слышно дождь."),
        "aki" to listOf("В динамике повторяется твой вдох.", "Хлопок двери за твоей спиной звучит дважды.", "На всех частотах слышен один и тот же шёпот.",
            "Второй голос обрывается на первом слоге.", "Аки снимает наушники. Эфир стихает."),
        "rin" to listOf("В углу снимка проступает край рукава.", "В кадре становится на одну тень меньше.", "На всех отпечатках твоя голова повёрнута к Рин.",
            "Бумага светлеет там, где кто-то стоял рядом с тобой.", "Рин кладёт камеру объективом вниз."),
        "yuna" to listOf("Один и тот же кадр проходит мимо лампы дважды.", "На полу шевельнулся обрезок плёнки.", "Дверь исчезла из каждого кадра.",
            "В звуке чужого имени слышен щелчок ножниц.", "Юна гасит проектор. За дверью слышно улицу.")
    )

    fun stopping(text: String): Boolean {
        val s = text.trim().lowercase().replace('ё','е')
        return boundary.containsMatchIn(s) || s.startsWith("не продолжим") ||
            s.trim(' ','.','!','?') in listOf("нет", "пока")
    }
    fun resuming(text: String) = returnToScene.containsMatchIn(text.trim().lowercase().replace('ё','е'))

    fun read(id: String, previous: List<Exchange>, message: String, finished: Boolean = false,
             rivalId: String? = null): Echo {
        val beats = cues.getValue(id)
        fun clean(value: String) = value.lowercase().replace('ё','е')
        val line = clean(message)
        val stop = stopping(line)
        if (stop) return Echo(0, beats[4], "Остановись. Коротко прими его решение, без уговоров, вопросов и новых страшных подробностей.")
        if (finished) return Echo(0, "", "Финал уже произошёл. Говори о его последствиях, не меняй случившееся.")
        val past = previous.filterNot { it.letter }.map { clean(it.player.trim()) }
        val paused = past.indexOfLast(::stopping)
        if (paused >= 0 && !returnToScene.containsMatchIn(line) && past.drop(paused+1).none { returnToScene.containsMatchIn(it) })
            return Echo(0, "", "Он просил остановиться. Отвечай спокойно, не возвращайся к давлению.")
        val since = past.drop(paused + 1).takeLast(4)
        val other = routes.firstOrNull { it.id == rivalId && it.id != id && !resuming(line) }
        val rivalMentioned = other != null || rival.containsMatchIn(line) ||
            line.split(Regex("""[^\p{L}]+""")).any { names[it]?.let { other -> other != id } == true }
        val tender = affection.containsMatchIn(line)
        val intensity = when {
            rivalMentioned -> 3
            tender -> if (since.any { affection.containsMatchIn(it) }) 3 else 2
            else -> (1 + since.size / 2).coerceAtMost(3)
        }
        val instruction = when {
            other != null -> "Ты ревнуешь. Ты заметила, с кем он недавно говорил в игре. Это ${other.name}. О чём они говорили, ты не знаешь. Ответь на его слова, выдай ревность в одной детали, не устраивай допрос."
            rivalMentioned -> "Ты ревнуешь. Пытаясь быть ласковой, выдай маленькую деталь того, как ты добивалась его внимания. Не выдумывай её имени."
            tender -> "Ты счастлива, но тебе уже мало одного признания. Покажи, что для тебя значат слова «всегда» или «только»."
            intensity == 1 -> "Буднично ответь. Одной оговоркой выдай, как давно ты ждала его."
            intensity == 2 -> "Скажи, что тайком сделала ради ещё одной минуты с ним. Не повторяй прошлую деталь."
            else -> "Признайся, чего стоила твоя попытка удержать его. Оставь ему выбор."
        }
        return Echo(intensity, beats[if (rivalMentioned) 3 else intensity - 1], instruction)
    }
}
