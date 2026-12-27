package games.afterbell.before

import java.io.File

/** Run with BeforeStory.kt on the JVM, from the project root. */
fun main() {
    val assets = File("app/src/main/assets")
    val story = BeforeStory { assets.resolve("before/$it.txt").readText() }
    val start = Moment()
    val trust = setOf("trustM", "trustA", "trustR")
    val finals = setOf("repeat", "canon", "echo", "paper", "tomorrow")
    check(story.endings.map { it.id }.toSet() == finals)
    check(story.endings.map { it.ending }.distinct().size == finals.size)
    check(story.previous(start) == start)
    check(story.walks.getValue("sBooth").puzzle == "knock")
    check(story.walks.getValue("bench").puzzle == "route")
    check(dates.size == 8 && titles.size == dates.size)
    for (bad in listOf(null, "", "meet", "meet:", "meet:-1", "meet:2147483648", "meet:2:4",
        "meet:${story[start].beats.size}", "meet/unknown:0", "meet/meet:0", "tomorrow:0",
        "meet/tomorrow:0", "meet//sFoam:0", "meet/" + "x".repeat(4096) + ":0")) {
        check(story.restore(bad) == null) { "Accepted broken save $bad" }
    }
    for (walk in story.walks.values) {
        for (line in walk.beats) {
            check(line.text.isNotBlank())
            if (line.sound.isNotEmpty())
                check(assets.resolve("sudo/fx/${line.sound}.wav").isFile) { "Missing sound ${line.sound}" }
        }
        check(walk.exits.map { it.to }.distinct().size == walk.exits.size)
        if (walk.ending.isNotEmpty() || walk.puzzle.isNotEmpty()) check(walk.hint.isNotBlank())
    }

    val reached = mutableSetOf<String>()
    val taken = mutableSetOf<Pair<String, String>>()
    val runs = mutableMapOf<String, Int>()
    val solved = mutableSetOf<String>()
    var checked = 0
    var shortest = Int.MAX_VALUE
    var longest = 0

    fun visit(first: Moment, length: Int) {
        val path = first.trail
        val w = story[first]
        check(first.index == 0 && path.size == path.distinct().size) { "Cycle or bad entry $path" }
        reached += w.id
        var m = first
        for (i in w.beats.indices) {
            checked++
            check(m.here == w.id && m.index == i)
            check(story.restore(m.pack()) == m) { "Save failed at ${m.pack()}" }
            check(story.advance(m, "?invalid") == m)
            check(story.last(m) == (i == w.beats.lastIndex))
            check(story.finish(m) == (w.id in finals && i == w.beats.lastIndex))
            if (!story.last(m)) {
                if (w.exits.isNotEmpty()) check(story.advance(m, w.exits.first().to) == m)
                val next = story.advance(m)
                check(story.previous(next) == m)
                m = next
            }
        }
        val count = length + w.beats.size
        if (story.finish(m)) {
            check(story.advance(m) == m && story.advance(m, "meet") == m)
            check(path.containsAll(listOf("sBooth", "bench")))
            if (w.id == "tomorrow") check(path.containsAll(trust) && "room" in path)
            if (w.id == "paper") check("trustM" in path && "room" !in path)
            for (day in 1..8) {
                val index = path.indexOfFirst { story.walks.getValue(it).day == day }
                val rewind = story.rewind(m, day)
                if (day > w.day) check(rewind == m)
                else {
                    check(index >= 0 && rewind == Moment(path.take(index + 1)))
                    check(story.restore(rewind.pack()) == rewind)
                }
            }
            runs[w.id] = (runs[w.id] ?: 0) + 1
            shortest = minOf(shortest, count)
            longest = maxOf(longest, count)
            return
        }

        val roads = w.roads(path)
        val options = roads.map { it.to }
        val choice = roads.any { it.text.isNotEmpty() }
        if (choice) {
            check(roads.size in 2..3 && roads.all { it.text.isNotBlank() })
            check(story.advance(m) == m)
        } else check(roads.size == 1) { "Dead end or ambiguous transition $path" }

        // Conditional choices and automatic detours must also reject forged save paths.
        for (hidden in w.exits.filterNot { it in roads }) {
            check(story.advance(m, hidden.to) == m)
            check(story.restore(Moment(path + hidden.to).pack()) == null)
        }
        when (w.id) {
            "debug" -> check(("room" in options) == path.containsAll(trust))
            "ticket" -> check(options.single() == if ("room" in path) "spare" else "farewell")
            "farewell" -> check(("paper" in options) == ("trustM" in path && "room" !in path))
            "trustM" -> check(("dStairs" in options) == ("walkM" in path))
            "trustA" -> check(("dSugar" in options) == ("walkA" in path))
            "trustR" -> check(("dKettle" in options) == ("walkR" in path))
            "desk" -> {
                val companion = path.single { it == "walkM" || it == "walkA" || it == "walkR" }
                check(options.single() == "window" + companion.last())
            }
        }
        for (road in roads) {
            if (!choice) check(story.advance(m, road.to) == m)
            val action = when (w.puzzle) {
                "knock" -> {
                    for (wrong in listOf("", "...", "--.", "..", "..--", "sudo route show"))
                        check(story.advance(m, wrong) == m)
                    solved += w.puzzle
                    "..-"
                }
                "route" -> {
                    for (wrong in listOf("", "..-", "sudo route", "route show", "sudo route show extra"))
                        check(story.advance(m, wrong) == m)
                    solved += w.puzzle
                    check(story.advance(m, "  SUDO\tRoute  SHOW ") == story.advance(m, "sudo route show"))
                    "sudo route show"
                }
                else -> if (choice) road.to else ""
            }
            val next = story.advance(m, action)
            check(next == Moment(path + road.to)) { "Failed ${w.id} -> ${road.to}" }
            check(story.previous(next) == m)
            taken += w.id to road.to
            visit(next, count)
        }
    }

    visit(start, 0)
    check(reached == story.walks.keys) { "Unreachable scenes ${story.walks.keys - reached}" }
    val edges = story.walks.values.flatMap { w -> w.exits.map { w.id to it.to } }.toSet()
    check(taken == edges) { "Unreachable transitions ${edges - taken}" }
    check(runs.keys == finals && solved == setOf("knock", "route"))
    println("PASS: ${reached.size} scenes, ${taken.size} transitions, $checked saved states, " +
        "${runs.values.sum()} paths ($shortest–$longest lines), endings $runs")
}
