package games.afterbell.afterstory

/** Compile with Evening.kt. Exercises every solution, including a save after each tap. */
fun main() {
    val answers = mapOf(
        "mio" to listOf("1324", "142635", "16253847"),
        "aki" to listOf("0112", "02112", "012112"),
        "rin" to listOf("5", "37", "258"),
        "yuna" to listOf("231", "3142", "42513"),
        "all" to listOf("2413")
    )
    val won = mutableSetOf<String>()
    val prizes = mutableSetOf<String>()
    var count = 0
    for ((id, paths) in answers) {
        check(Evening.unlocked(won) == (id == "all"))
        val game = Evening.get(id)
        check(game.size == paths.size && prizes.add(game.prize))
        check(game.story.isNotBlank() && game.question.isNotBlank())
        val start = EveningState()
        check(game.restore("1000:0:1") == start && game.restore(null) == start)
        var s = start
        for ((stage, path) in paths.withIndex()) {
            check(s == EveningState(stage) && game.advance(s) == s)
            check(game.play(s, -1) == s && game.play(s, 100) == s)
            check(game.restore("$stage:abc:1") == s)
            s = s.copy(hint = true)
            check(game.restore(s.pack()) == s)
            for (key in path) {
                check(!game.solved(s) && !game.mismatch(s))
                s = game.play(s, key.digitToInt())
                check(game.restore(s.pack()) == s)
            }
            check(game.solved(s) && game.play(s, 1) == s)
            if (id == "mio") {
                val words = game.round(s).labels
                path.chunked(2).forEach {
                    check(words[it[0].digitToInt() - 1] == words[it[1].digitToInt() - 1])
                }
            }
            s = game.advance(s)
            count++
        }
        check(s.stage == game.size && game.restore(s.pack()) == s)
        check(game.advance(s) == s && game.play(s, 1) == s)
        won += id
    }
    val start = EveningState()
    with(Evening.get("mio")) {
        val first = play(start, 1)
        check(play(first, 1) == first)
        val miss = play(first, 2)
        check(mismatch(miss) && restore(miss.pack()) == miss && play(miss, 1) == first)
        val alt = "4231".fold(start) { s, key -> play(s, key.digitToInt()) }
        check(solved(alt))
    }
    with(Evening.get("aki")) {
        check(play(start, 1) == start)
        val miss = play(play(start, 0), 2)
        check(mismatch(miss) && play(miss, 0) == play(start, 0))
    }
    with(Evening.get("rin")) {
        check((1..9).filter { lit(start, it) } == listOf(1, 3, 7, 9))
        for (i in 1..9) check(play(play(start.copy(stage = 1), i), i) == start.copy(stage = 1))
    }
    for (id in listOf("yuna", "all")) with(Evening.get(id)) {
        check(mismatch(play(start, 1)) && !solved(play(start, 1)))
    }
    println("PASS: $count puzzles, save after every move, missteps, alternate solutions, five souvenirs")
}
