package games.afterbell.afterstory

import java.io.File

/** Compile with Story.kt, WindowStory.kt and WindowDialogue.kt. Run from the project's root directory. */
fun main() {
    val stories = listOf("mio", "aki", "rin", "yuna", "all")
    check(routes.map { it.id } == stories.dropLast(1))
    val voices = routes.map { it.name } + "Я"
    val allClues = mutableSetOf<String>()
    val allFinals = mutableSetOf<String>()
    val visited = mutableSetOf<WindowState>()
    val found = stories.associateWith { mutableSetOf<String>() }

    fun visit(state: WindowState, steps: Int) {
        if (!visited.add(state)) return
        val page = WindowStory.page(state)
        check(steps <= 5 && WindowStory.restore(state.pack()) == state)
        check(page.speaker in voices && page.text.isNotBlank())
        check(WindowStory.choose(state, -1) == state)
        check(WindowStory.choose(state, page.choices.size) == state)
        check(WindowStory.inspect(state, 3) == state)
        if (page.ending != null) {
            check(page.choices.isEmpty() && page.ending.isNotBlank())
            found.getValue(state.id).add(page.ending)
            allFinals.add(page.ending)
            if (state.node == "bonus") check(state.clues == 7)
            return
        }
        check(state.originalTake == null)
        check(page.choices.size in 1..3)
        check(page.choices.size == page.choices.toSet().size)
        for (i in 0..2) {
            val next = WindowStory.inspect(state, i)
            check(next.clues == state.clues or (1 shl i))
            check(WindowStory.inspect(next, i) == next)
            check(WindowStory.clue(next, i).isNotBlank())
            allClues.add(WindowStory.clue(next, i))
            visit(next, steps)
        }
        page.choices.indices.forEach { index ->
            val next = WindowStory.choose(state, index)
            check(next.clues == state.clues && next.node != state.node && next.id == state.id)
            visit(next, steps + 1)
        }
    }

    for (id in stories) {
        check(WindowStory.title(id).isNotBlank() && WindowStory.item(id).isNotBlank())
        val start = WindowState(id)
        visit(start, 0)
        check(found.getValue(id).size == 3)
        val ordinary = (0..1).map { choice ->
            var s = start
            repeat(4) {
                val p = WindowStory.page(s)
                check(p.choices.size == 2 && p.ending == null)
                s = WindowStory.choose(s, choice)
            }
            checkNotNull(WindowStory.page(s).ending)
        }
        check(ordinary[0] != ordinary[1])
        val inspected = listOf(2, 1, 0).fold(start, WindowStory::inspect)
        val bonus = WindowStory.choose(WindowStory.choose(inspected, 2), 0)
        check(WindowStory.page(bonus).ending in found.getValue(id) - ordinary.toSet())
    }
    // 1.30.0 uses the node names for resumes and the Russian ending titles for the album.
    // In particular, changing an overwritten ending's title would lock an existing WORLD record.
    val previousRuns = mapOf(
        "mio" to "start dates fine roof note chair invite late street secret bonus",
        "aki" to "start knock quiet sneeze yard signal request broadcast stairs secret bonus",
        "rin" to "start hand camera heel strap caught timer home now secret bonus",
        "yuna" to "start film pin camera loop door wait sleep walk secret bonus",
        "all" to "start chair crowd clock school wave ticket summer show secret bonus"
    )
    val previousEndings = mapOf(
        "mio" to setOf("Продлено до утра", "Один на двоих", "Пятый стул"),
        "aki" to setOf("Прямой эфир", "Без записи", "Сторона Б"),
        "rin" to setOf("За краем кадра", "Десять секунд", "Кадр 05"),
        "yuna" to setOf("Тихий сеанс", "Снаружи", "Премьера"),
        "all" to setOf("Длинной дорогой", "Пять теней", "До завтра")
    )
    previousRuns.forEach { (id, nodes) ->
        check(found.getValue(id).containsAll(previousEndings.getValue(id)))
        for (node in nodes.split(' ')) {
            val mask = if (node == "secret" || node == "bonus") 7 else 5
            val state = WindowStory.restore("$id:$node:$mask")
            check(state == WindowState(id, node, mask))
        }
    }
    val originals = visited.filter { it.originalTake != null }
    check(originals.map { it.id }.toSet() == stories.toSet())
    check(originals.map { it.originalTake }.toSet().size == 5)
    check(WindowStory.overwritten("unknown") == null)
    for (ending in originals) {
        val take = checkNotNull(WindowStory.overwritten(ending.id))
        check(take.originalTake == ending.originalTake)
        check(WindowStory.page(take).ending == WindowStory.page(ending).ending)
    }
    check(originals.map { it.node }.toSet() == setOf("late", "home", "broadcast", "sleep", "show"))
    check(allClues.size == 15 && allFinals.size == 15)
    check(WindowStory.unlocked(setOf("aki", "yuna"), 0))
    check(!WindowStory.unlocked(setOf("all", "rin", "fake"), 5))
    check(WindowStory.unlocked(emptySet(), 6))
    for (bad in listOf(null, "", "rin:-1", "x:start:0", "aki:secret:6", "all:bonus:2", "rin:no:7",
        "mio:start:10", "yuna:start:-1", "yuna:start:0:20")) check(WindowStory.restore(bad) == null)
    val profile = File("app/src/main/assets/afterstory/yuna.txt").readText()
    val yuna = routes.last()
    check(yuna.name in profile && yuna.scenes.size == 3)
    check(yuna.opening in yuna.instruction(profile, 0))
    println("PASS: " + visited.size + " window states, 15 clues, 15 endings, upgrades and Yuna")
}
