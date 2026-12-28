package games.afterbell.afterstory

/** Each digit denotes a physical button, numbered from one. Zero hides Aki's signal. */
internal data class EveningState(val stage: Int = 0, val moves: String = "", val hint: Boolean = false) {
    fun pack() = "$stage:$moves:" + if (hint) "1" else "0"
}

internal data class EveningRound(
    val line: String,
    val labels: List<String>,
    val order: String,
    val result: String,
    val hint: String
)

internal class Evening(
    val room: String,
    val title: String,
    val rule: String,
    val rounds: List<EveningRound>,
    val prize: String,
    val story: String,
    val question: String
) {
    val size get() = rounds.size
    fun round(s: EveningState) = rounds[s.stage]

    fun restore(raw: String?): EveningState {
        val parts = raw?.split(':') ?: return EveningState()
        if (parts.size != 3 || parts[1].length > 9) return EveningState()
        val level = parts[0].toIntOrNull()?.takeIf { it in 0..size } ?: return EveningState()
        val base = EveningState(level)
        if (level == size) return base
        // Replay only legal actions. In particular a partial match can't be
        // forged from duplicate cards by rotating or loading an old save.
        val state = parts[1].fold(base) { s, key -> play(s, key.digitToIntOrNull() ?: return base) }
        return if (state.moves == parts[1]) state.copy(hint = parts[2] == "1") else base
    }

    private fun paired(r: EveningRound, a: Char, b: Char): Boolean =
        r.order.indexOf(a) / 2 == r.order.indexOf(b) / 2

    fun mismatch(s: EveningState): Boolean {
        val m = s.moves
        if (m.isEmpty() || s.stage == size) return false
        val r = round(s)
        return when (room) {
            "mio" -> m.length % 2 == 0 && !paired(r, m[m.length - 2], m.last())
            "aki" -> m.length > 1 && !r.order.startsWith(m.drop(1))
            "rin" -> false
            else -> !r.order.startsWith(m)
        }
    }

    // A tile and its orthogonal neighbours share the same light switch.
    fun lit(s: EveningState, tile: Int): Boolean {
        val taps = round(s).order + s.moves
        return taps.count {
            val a = it.digitToInt() - 1
            val b = tile - 1
            kotlin.math.abs(a / 3 - b / 3) + kotlin.math.abs(a % 3 - b % 3) <= 1
        } % 2 == 0
    }

    fun solved(s: EveningState): Boolean {
        if (s.stage == size) return false
        val r = round(s)
        return when (room) {
            "mio" -> s.moves.length == r.labels.size && !mismatch(s)
            "aki" -> s.moves == "0" + r.order
            "rin" -> (1..9).all { lit(s, it) }
            else -> s.moves == r.order
        }
    }

    fun advance(s: EveningState) = if (solved(s)) EveningState(s.stage + 1) else s

    fun play(s: EveningState, key: Int): EveningState {
        if (s.stage == size || solved(s)) return s
        val m = s.moves
        val digit = key.toString()
        val moves = when (room) {
            "mio" -> {
                val shown = if (mismatch(s)) m.dropLast(2) else m
                if (key !in 1..round(s).labels.size || digit in shown) return s
                shown + digit
            }
            "aki" -> when {
                key == 0 -> "0"
                key !in 1..2 || m.isEmpty() || mismatch(s) -> return s
                else -> m + digit
            }
            "rin" -> when {
                key !in 1..9 -> return s
                digit in m -> m.replace(digit, "")
                else -> m + digit
            }
            else -> if (key in 1..round(s).labels.size && digit !in m && !mismatch(s))
                m + digit else return s
        }
        return s.copy(moves = moves)
    }

    companion object {
        val rooms = listOf("mio", "aki", "rin", "yuna")
        fun unlocked(won: Set<String>) = won.containsAll(rooms)
        fun get(room: String) = games.getValue(room)
        private val games by lazy { listOf(mio(), aki(), rin(), yuna(), hall()).associateBy { it.room } }
    }
}

private fun mio() = Evening("mio", "На полях",
    "Открывай по две карточки. Найди одинаковые слова. При следующем ходе разные карточки закроются.",
    listOf(
        EveningRound("Тише. В библиотеке кто-то пишет. Слышишь? Я сейчас подниму обе руки.",
            listOf("Зонт", "Ключ", "Зонт", "Ключ"), "1324",
            "На обороте каждой пары один и тот же вопрос. «Ты останешься со мной?» На правой карточке ещё сыро.",
            "Зонт прячется на первой и третьей карточках."),
        EveningRound("Я ставлю точку в конце ответа. Всегда. Взгляни, где здесь точка.",
            listOf("Лето", "Вафля", "Мел", "Лето", "Мел", "Вафля"), "142635",
            "Подношу бумагу к лампе. «Да» занимает две клетки. Точка стоит после третьей. Под ней ещё видна ножка от «т».",
            "Вафли на второй и шестой карточках."),
        EveningRound("Я однажды и сама стёрла твоё «нет». Думала, успею вписать обратно. А теперь вот… Посчитай, сколько у нас пальцев на карандаше.",
            listOf("Парк", "След", "Снег", "Шарф", "След", "Парк", "Шарф", "Снег"), "16253847",
            "Десять моих. Десять её. Из-под манжеты Мио медленно высовывается синий от грифеля двадцать первый.",
            "Снег на третьей и восьмой. След на второй и пятой.")
    ), "Закладка из двух половинок",
    "Соединяю обрывки закладки. «Если я опять скажу да, посмотри, куда я иду».\n\nМио говорит «да» и пятится к выходу. Я отхожу от двери. Она выбегает в коридор.\n\nЗа моей спиной её голос тихо просит подвинуть стул. Кому-то неудобно писать стоя.",
    "Мио, ты уже в коридоре. Кто просил меня подвинуть стул?")

private fun aki() = Evening("aki", "Вечерняя волна",
    "Запомни сигнал слева направо. Закрой образец и передай его точками и тире.",
    listOf(
        EveningRound("Доброй ночи, в эфире… Так. Я только рот открыла. Почему ты уже дослушал до конца?",
            emptyList(), "112",
            "Из динамика доносится смех Аки. Через секунду она смеётся точно так же. На середине зажимает себе рот. Динамик продолжает.",
            "Два коротких стука, один длинный."),
        EveningRound("В выпускной ты попросил меня проехать с тобой хоть одну остановку. Помнишь, что я ответила? Давай левый наушник мне.",
            emptyList(), "2112",
            "У меня в правом Аки радостно кричит «да». В левом она долго объясняет проводнику, что её заперли в вагоне.",
            "Два длинных по краям, два коротких внутри."),
        EveningRound("Я тогда сошла. Ты видел, как я махала с платформы. Слушай, сейчас будем проезжать тоннель. Там у WORLD пропадёт связь.",
            emptyList(), "12112",
            "На две секунды помехи стихают. Слышу собственный шёпот. «Пусть всегда меня любят». Потом стук в стекло. Изнутри.",
            "Тире на втором и пятом местах, остальное — точки.")
    ), "Билет на одну остановку",
    "Из щели приёмника выползает билет. Место у окна. Пять лет в пути.\n\n«Я хочу выйти», — говорит Аки. Я выдёргиваю штекер, прежде чем эфир успевает её поправить.\n\nГде-то в стене с шипением разъезжаются двери. Из пустой розетки пахнет мокрым перроном.",
    "Аки, что ты услышала, когда открылись двери?")

private fun rin() = Evening("rin", "Девять окон",
    "Зажги все девять окон. Касание меняет свет в окне и у соседей сверху, снизу и по бокам.",
    listOf(
        EveningRound("Я снимала из электрички. Девять окон. Обрати внимание на руки у тех, кто машет.",
            emptyList(), "5",
            "За каждым стеклом стоит Рин. Восемь машут мне. Девятая изо всех сил тянет вниз свою правую руку.",
            "Коснись центра креста."),
        EveningRound("Увеличь нижний ряд. Видишь полоску на запястье? Я думала, царапина на негативе.",
            emptyList(), "37",
            "Полоска тянется от её запястья к моему. Я поднимаю снимок поближе. Девять ладоней ударяют в стекло.",
            "Начни заново и нажми верхний правый и нижний левый углы."),
        EveningRound("Ты ведь так хотел, чтобы тебя кто-нибудь провожал. Опусти руку. Пожалуйста. Мне больно.",
            emptyList(), "258",
            "Кладу снимок на стол. Восемь окон пустеют. Девятая Рин осторожно пробует согнуть пальцы. Только сейчас замечаю, что у меня они тоже затекли.",
            "С начала этапа коснись каждого окна в среднем столбце.")
    ), "Негатив с дорожкой света",
    "Рин разрезает дорожку света между нашими руками.\n\n«Сегодня я не поеду тебя провожать».\n\nЯ еду один. Когда за окном мелькает знакомый дом, я сажусь на обе ладони. Все девять окон тёмные.\n\nПо стеклу с моей стороны медленно ползёт отпечаток пальца.",
    "Рин, после разреза ты сама могла поднять руку?")

private fun yuna() = Evening("yuna", "Склейка",
    "Нажимай на кадры в порядке событий. Сверяйся с рассказом Юны.",
    listOf(
        EveningRound("Дверь хлопнула. Потом темнота. Потом месяц на стене. Ой. А где те две секунды, пока я шла к двери?",
            listOf("Месяц", "Дверь", "Темнота"), "231",
            "В месте склейки на плёнке зажат короткий бирюзовый волос. Юна дёргается, когда я трогаю его ногтем.",
            "Сначала дверь, потом темнота."),
        EveningRound("Я заварила чай. Открыла окно. Ветер сдул со стола обрезки. Тут и началась погоня.",
            listOf("Окно", "Погоня", "Чай", "Ветер"), "3142",
            "В каждом обрезке Юна уходит от меня. В одном она успевает сбежать на целых два этажа. Проектор втягивает её обратно по ступенькам.",
            "Сначала чай и окно. За ветром начинается погоня."),
        EveningRound("Гроза. Мы под мостом. У меня слетает ботинок. Ты смеёшься. Белая вспышка. Вот тут останови, пока я опять не согласилась.",
            listOf("Смех", "Мост", "Вспышка", "Гроза", "Ботинок"), "42513",
            "После вспышки я спрашиваю, останется ли она. Юна кивает. При прокрутке вручную видно, что плёнка дважды показывает, как она спотыкается.",
            "Между грозой и ботинком — мост. Смех перед вспышкой.")
    ), "Кадр с белой вспышкой",
    "«Я хочу уйти до конца сеанса». Юна ждёт. Я убираю ногу с порога.\n\nНа экране она всё ещё кивает, всё ниже, пока в кадре не остаётся одна макушка. Потом сверху опускается моя рука и поправляет ей волосы.\n\nВ будке я держу катушку обеими руками.",
    "Юна, что ты видела, пока проектор тянул тебя назад?")

private fun hall() = Evening("all", "Пятый конверт",
    "Выложи четыре улики по порядку, пока надпись не изменилась.",
    listOf(EveningRound(
        "На конверте проступают слова. «Сначала закладка. Билет сразу за негативом. Вспышка в самом конце». Мио отдёргивает руку. «Он пишет с той стороны».",
        listOf("Билет", "Закладка", "Вспышка", "Негатив"), "2413",
        "Внутри четыре фотографии. На каждой я стою у двери и придерживаю её для девочек. Переворачиваю снимки. На всех четырёх я держу дверь за ручку снаружи.",
        "После закладки положи негатив. Потом билет и кадр со вспышкой.")
    ), "Пятая фотография",
    "На пятой фотографии я один в вагоне. У самого уха шевелятся мои губы. «И не отпускают, даже если попрошу».\n\nWORLD спрашивает, хочу ли я остаться. Я говорю «нет». На снимке мой рот послушно выговаривает «да».\n\nМио отпускает ручку двери. Остальные расступаются. Никто не пытается меня удержать. Я выхожу.\n\nИз кармана до самого дома доносится моё счастливое «да».",
    "Как вы поняли, что я хотел уйти, если на записи я сказал «да»?")
