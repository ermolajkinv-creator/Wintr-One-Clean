package games.afterbell.before

internal data class Beat(val who: String, val text: String, val sound: String = "")
internal data class Road(val to: String, val text: String, val condition: String) {
    fun open(trail: List<String>) = condition.isEmpty() || condition.split(',').all {
        (it.removePrefix("!") in trail) != it.startsWith("!")
    }
}
internal data class Walk(val id: String, val day: Int, val place: String) {
    val beats = mutableListOf<Beat>()
    val exits = mutableListOf<Road>()
    var puzzle = ""
    var hint = ""
    var ending = ""
    fun roads(path: List<String>): List<Road> {
        val options = exits.filter { it.open(path) }
        return if (options.firstOrNull()?.text == "") options.take(1) else options
    }
}
internal data class Moment(val trail: List<String> = listOf("meet"), val index: Int = 0) {
    val here get() = trail.last()
    fun pack() = trail.joinToString("/") + ":" + index
}

internal val dates = listOf("04", "06", "10", "24", "26", "28", "30", "31")
internal val titles = listOf("Длинной дорогой", "У телефона", "Один зонт", "На полях",
    "Монтаж", "С краю", "Пятый на скамейке", "Последний рейс")
internal val who = mapOf("me" to "Я", "mio" to "Мио", "aki" to "Аки", "rin" to "Рин",
    "n" to "", "os" to "WORLD OS", "all" to "Вместе", "voice" to "Голос")
internal val places = mapOf("yard" to "Синий дом", "shop" to "Киоск", "hill" to "На холме",
    "shore" to "Набережная", "rain" to "Остановка", "green" to "У Рин", "red" to "У Аки",
    "blue" to "У Мио", "sunset" to "Терраса", "lobby" to "Школа", "class" to "Кабинет 3-Б",
    "station" to "Вокзал", "wagon" to "Вагон", "library" to "Библиотека", "radio" to "Радиорубка",
    "server" to "Серверная", "photo" to "Фотолаборатория", "hall" to "Коридор", "cover" to "На холме")

/** The transcript, checks for previous choices and chapter rewind all use the same path. */
internal class BeforeStory(read: (String) -> String) {
    val walks = linkedMapOf<String,Walk>()
    val endings get() = walks.values.filter { it.ending.isNotEmpty() }

    init {
        for (file in listOf("summer", "dusk", "night")) {
            lateinit var scene: Walk
            for (raw in read(file).lineSequence()) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val fields = line.drop(1).split('|')
                when (line.first()) {
                    '@' -> {
                        val (id, day, place) = line.drop(1).split(' ')
                        scene = Walk(id, day.toInt(), place)
                        require(walks.put(id, scene) == null) { "Repeated scene $id" }
                    }
                    '?' -> scene.exits.add(Road(fields[0], fields[1], fields.getOrElse(2){""}))
                    '>' -> scene.exits.add(Road(fields[0], "", fields.getOrElse(1){""}))
                    '!' -> { scene.ending = fields[0]; scene.hint = fields[1] }
                    '%' -> {
                        scene.puzzle = fields[0]; scene.hint = fields[2]
                        scene.exits.add(Road(fields[1], "", ""))
                    }
                    else -> {
                        val p = line.split('|')
                        require(p[0] in who && p.size in 2..3 && p[1].isNotEmpty()) { line }
                        scene.beats.add(Beat(p[0], p[1], p.getOrElse(2){""}))
                    }
                }
            }
        }
        for (w in walks.values) {
            require(w.day in 1..8 && w.place in places && w.beats.isNotEmpty()) { w.id }
            require((w.ending != "") == w.exits.isEmpty()) { w.id }
            require(w.puzzle in listOf("", "knock", "route"))
            w.exits.forEach { e ->
                require(walks.getValue(e.to).day in w.day..(w.day + 1)) { e.to }
                if (e.condition.isNotEmpty()) require(e.condition.split(',').all { it.removePrefix("!") in walks })
            }
        }
    }

    operator fun get(m: Moment) = walks.getValue(m.here)
    fun last(m: Moment) = m.index == this[m].beats.lastIndex
    fun finish(m: Moment) = last(m) && this[m].ending.isNotEmpty()
    fun restore(data: String?): Moment? {
        if (data.isNullOrBlank() || data.length > 4096) return null
        val path = data.substringBefore(':').split('/')
        val line = data.substringAfter(':').toIntOrNull() ?: return null
        if (path.first() != "meet" || path.size > walks.size || line !in walks[path.last()]?.beats?.indices.orEmptyRange()) return null
        for (i in 1..path.lastIndex) {
            val prefix = path.subList(0, i)
            if (walks[prefix.last()]?.roads(prefix)?.none { it.to == path[i] } != false) return null
        }
        return Moment(path, line)
    }
    private fun IntRange?.orEmptyRange() = this ?: IntRange.EMPTY

    fun advance(m: Moment, action: String = ""): Moment {
        val w = this[m]
        if (!last(m)) return if (action == "") m.copy(index = m.index+1) else m
        if (finish(m)) return m
        val exits = w.roads(m.trail)
        val road = when(w.puzzle) {
            "knock" -> exits.singleOrNull()?.takeIf { action == "..-" }
            "route" -> exits.singleOrNull()?.takeIf { action.trim().lowercase().split(Regex("\\s+")) == listOf("sudo","route","show") }
            else -> if (exits.firstOrNull()?.text == "") exits.first().takeIf { action.isEmpty() }
                    else exits.firstOrNull { it.to == action }
        } ?: return m
        return Moment(m.trail + road.to)
    }
    fun rewind(m: Moment, day: Int): Moment {
        val pos = m.trail.indexOfFirst { walks.getValue(it).day == day }
        return if (pos == -1) m else Moment(m.trail.take(pos+1))
    }
    fun previous(m: Moment) = when {
        m.index > 0 -> m.copy(index = m.index-1)
        m.trail.size == 1 -> m
        else -> Moment(m.trail.dropLast(1), walks.getValue(m.trail[m.trail.lastIndex-1]).beats.lastIndex)
    }
}
