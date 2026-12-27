package games.afterbell.sudo

import java.io.File
import java.util.PriorityQueue

private val actors = setOf("none", "mio", "aki", "rin", "mioFear", "akiFear", "rinFear")
private val sounds = setOf("", "knock", "shutter", "train", "door", "steps", "glitch", "shock",
    "key", "power", "boot", "mio", "aki", "rain", "delete", "error")
private val russianWord = Regex("[А-Яа-яЁё]+(?:-[А-Яа-яЁё]+)*")
private val chapterEntries = listOf("a01", "b01", "c01")
private fun chapterIndex(id: String) = if (id.getOrNull(1)?.isDigit() == true) "abc".indexOf(id.first()) else -1

// Each puzzle branch, including every failed attempt, must rejoin the story.
private fun Book.checkChapters() {
    val exits = listOf("locker", "hub", "server")
    for ((index, start) in chapterEntries.withIndex()) {
        val path = mutableSetOf<String>()
        val done = mutableSetOf<String>()
        fun walk(id: String) {
            if (id == exits[index] || id in done) return
            check(chapterIndex(id) == index && path.add(id)) { "Зацикливание или неверный выход у $id" }
            val scene = scenes.getValue(id).single()
            check(!scene.knock)
            if (scene.next != "") walk(scene.next)
            for (choice in scene.choices) walk(choice.id)
            path.remove(id)
            done.add(id)
        }
        walk(start)
        check(done == scenes.keys.filter { chapterIndex(it) == index }.toSet())
    }
}

private fun Book.validate() {
    check(endings.size == 20 && secrets.size == 8)
    check(secrets.values.map { it.cmd }.distinct().size == secrets.size)
    for ((id, ending) in endings) {
        check(ending.art in rooms || ending.art in actors) { "Иллюстрация финала $id" }
        check(listOf(ending.title, ending.story, ending.clue).none { it.isBlank() })
    }
    for ((id, versions) in scenes) {
        for (scene in versions) {
            check(scene.room in rooms && scene.lines.isNotEmpty()) { "Пустая сцена или неверный фон $id" }
            for ((i, line) in scene.lines.withIndex()) {
                check(line.who in names && line.text.isNotBlank() && line.text.length <= 205 && line.actor in actors &&
                    line.sound in sounds && (line.room.isEmpty() || line.room in rooms)) { "Реплика $id/$i" }
            }
            check(listOf(scene.knock, scene.next != "", scene.choices.isNotEmpty()).count { it } == 1) {
                "Противоречивые переходы $id"
            }
            check(scene.choices.size <= 4 && scene.choices.all {
                it.label.isNotBlank() && it.label.length <= 40 && it.id.isNotBlank()
            }) { "Некорректные варианты ответа в $id" }
            val targets = scene.choices.map { it.id } + listOfNotNull(scene.next.ifEmpty { null })
            for (to in targets) {
                check(to in scenes || to in setOf("@shell", "@school", "@hangup") ||
                    (to.startsWith('!') && to.drop(1) in endings)) { "Нет перехода $id → $to" }
            }
        }
    }

    // Include old saves and alternate variants that need a previous ending.
    val conditional = scenes.filterValues { it.size > 1 || it.first().condition.isNotEmpty() }
    val seen = mutableSetOf<Scene>()
    val ownership = listOf("", "friend", "taken")
    val prev = setOf("") + endings.keys.distinctBy {
        val s = State(run = 2, prev = it)
        listOf(s.value("prevM"), s.value("prevA"), s.value("prevR"))
    }
    for (last in prev) for (a in ownership) for (m in ownership)
    for (gone in listOf("", "mio", "aki")) for (item in listOf("", "stub", "case"))
    for (flags in 0..15) {
        val s = State(run = if (last == "") 1 else 2, prev = last, kept = item,
            photo = flags and 1 != 0, note = flags and 2 != 0, tape = flags and 4 != 0,
            wrong = flags shr 3)
        if (a != "") s.keys["aki"] = a
        if (m != "") s.keys["mio"] = m
        if (gone != "") s.removed.add(gone)
        for ((id, versions) in conditional) {
            val variant = versions.singleOrNull { it.matches(s) }
            checkNotNull(variant) { "Неоднозначный или отсутствующий вариант $id" }
            seen += variant
        }
    }
    for ((id, versions) in conditional) check(versions.all { it in seen }) { "Условие недостижимо в $id" }
}

// Fork the game state without sharing mutable collections across choices.
private fun State.fork() = copy(keys = keys.toMutableMap(), removed = removed.toMutableList(),
    history = history.toMutableList(), logs = logs.toMutableList())

private fun Engine.readScene() {
    while (!last) {
        check(choices.isEmpty() && !knock)
        val old = line
        check("{run}" !in old.text && act() && s.history.last() == old && s.history.size <= 70)
    }
    check("{run}" !in line.text && hint.isNotEmpty())
}

private fun Engine.choose(id: String) {
    readScene()
    check(act(id)) { "Не удалось выполнить переход из ${s.node} в $id" }
}

private fun Engine.unchanged(input: String, mode: String = "") {
    val old = s.fork()
    val reply = command(input)
    check(reply.mode == mode && reply.secret.isEmpty() && old == s) { "Проверка команды в ${s.node}" }
}

private fun Book.interactions() {
    val replay = Engine(this, State(run = 12, prev = "quiet"))
    replay.readScene()
    check(replay.s.history.any { "12" in it.text })
    repeat(80) { replay.remember() }
    check(replay.s.history.size == 70)

    val fresh = Engine(this, State())
    check(!fresh.act("deny") && !fresh.act("@shell"))
    fresh.unchanged("sudo power on")
    fresh.unchanged("sudo delete mio")
    fresh.unchanged("sudo revoke admin")
    fresh.unchanged("sudo play 2347")
    fresh.unchanged("sudo power on && help")
    fresh.unchanged("clear", "clear")
    fresh.unchanged("help")
    fresh.readScene()
    check(fresh.command("  SUDO   power ON ").mode == "move" && fresh.s.power)
    fresh.choose("deny")
    fresh.readScene()
    check(fresh.command("sudo unlock classroom").mode == "move" && fresh.s.opened)
    fresh.unchanged("sudo cameras", "cameras")

    for ((id, secret) in secrets) {
        val e = Engine(this, State())
        if (id == "root") e.unchanged(secret.cmd, "confirm")
        val reply = e.command(secret.cmd, confirmed = id == "root")
        check(reply.secret == id) { "Секрет $id" }
    }
    val call = Engine(this, State())
    check(call.act())
    val resume = call.s.node to call.s.i
    check(call.command("Samsung Galaxy S3").secret == "s3")
    check(call.command(" Samsung Galaxy ZFold8 Ultra ").secret == "fold")
    call.choose("@hangup")
    check(call.s.node to call.s.i == resume && call.s.phoneNode == "")

    val radio = Engine(this, State(node = "knocks", opened = true, kept = "stub"))
    repeat(2) { radio.choose("bad"); check(radio.s.node == "knocks") }
    val fail = Engine(this, radio.s.fork())
    fail.choose("bad")
    check(fail.s.node == "air")
    for (step in listOf("akiVisit", "akiDial", "next", "runOutside", "@school")) fail.choose(step)
    check(fail.s.node == "hub" && fail.s.kept == "stub" && fail.s.power)
    fail.unchanged("sudo cameras", "cameras")
    fail.choose("radio")
    fail.readScene()
    check(fail.command("sudo power off").mode == "move")
    fail.choose("next")
    fail.choose("bad")
    check(fail.s.node == "knocks" && fail.s.wrong == 1) { "Не сброшен счётчик попыток после возвращения" }
    radio.choose("..-")
    check(radio.s.node == "choiceA")
    val locked = Engine(this, State(node = "runOutside", power = true))
    locked.choose("@school")
    check(locked.s.node == "deny")
    val photo = Engine(this, State(node = "tray"))
    for (step in listOf("smudge", "tray", "drip", "develop")) photo.choose(step)
    photo.readScene()
    check(photo.command("sudo develop 04").mode == "move" && photo.s.photo)
    for ((item, correct) in mapOf("stub" to "dial13", "case" to "dial04")) {
        val test = Engine(this, State(node = "evidence", kept = item))
        for (step in listOf("dial67", "evidence", correct, "next")) test.choose(step)
        check(test.s.node == "plan")
    }

    val server = Engine(this, State(node = "console", stageDone = true))
    server.s.keys.putAll(mapOf("mio" to "friend", "aki" to "friend"))
    server.readScene()
    server.unchanged("sudo play", "code")
    server.unchanged("sudo play 2348", "code")
    server.unchanged("sudo revoke admin")
    for (code in listOf("23:47", "23 47", "2347")) {
        val copy = Engine(this, server.s.fork())
        check(copy.command("sudo play $code").mode == "move" && copy.s.tape)
        copy.choose("next")
        copy.readScene()
        copy.unchanged("sudo play 2347")
        check(copy.command("sudo revoke admin").mode == "move")
    }
    server.unchanged("sudo world reset", "confirm")
    for (profile in listOf("mio", "aki")) {
        val cmd = "sudo delete $profile"
        server.unchanged(cmd, "confirm")
        check(server.command(cmd, true).mode == "move" && profile !in server.s.active)
        server.choose("next")
        server.readScene()
        server.unchanged(cmd)
        server.unchanged("sudo play 2347")
    }
    check(server.s.ending == "unknown" && !server.act())
    server.unchanged("sudo world reset")
}

// Visit the full game state, not just scene IDs. Choices, automatic transitions,
// calls, knocks and the terminal all go through the same Engine as in the app.
private data class Route(val state: State, val words: Int = 0, val chapters: Int = 0,
    val chapterWords: List<Int> = listOf(0, 0, 0), val lines: Int = 0)

private fun Book.explore() {
    val lengths = scenes.values.flatten().associateWith { scene ->
        scene.lines.sumOf { russianWord.findAll(it.text).count() }
    }
    val queue = PriorityQueue(compareBy<Route> { it.words })
    val reached = mutableSetOf<Pair<State, Int>>()
    val visited = mutableSetOf<String>()
    val ends = mutableMapOf<String, Route>()
    queue += Route(State())
    while (queue.isNotEmpty()) {
        val route = queue.remove()
        val state = route.state
        if (!reached.add(state to route.chapters)) continue
        if (state.ending != "") {
            check(state.ending in endings)
            ends.putIfAbsent(state.ending, route)
            if (state.ending == "dawn") {
                check(route.chapters == 3 && state.pair && state.tape && state.removed.isEmpty())
            }
            continue
        }
        check(reached.size <= 100_000) { "Неограниченный рост числа состояний" }
        visited += state.node
        val e = Engine(this, state.fork())
        val scene = e.scene
        val entry = chapterEntries.indexOf(scene.id)
        if (entry >= 0) check(route.chapters == entry) { "Порядок глав возле ${scene.id}" }
        val chapters = route.chapters + if (entry >= 0) 1 else 0
        if (scene.id == "server") check(chapters == 3 && state.stageDone && state.keys.size == 2)
        // The only nonzero resume point is a return from a phone call.
        val lines = scene.lines.size - state.i
        val words = lengths.getValue(scene) - scene.lines.take(state.i).sumOf { russianWord.findAll(it.text).count() }
        val chapter = chapterIndex(scene.id)
        val part = route.chapterWords.mapIndexed { i, n -> if (i == chapter) n + words else n }
        e.readScene()
        var exits = 0
        fun enqueue(next: State) {
            // Neither log affects available actions. Keep the queue keys immutable.
            next.logs.clear()
            next.history.clear()
            queue += Route(next, route.words + words, chapters, part, route.lines + lines)
            exits++
        }
        fun action(id: String) {
            val child = Engine(this, e.s.fork())
            check(child.act(id)) { "Переход ${scene.id} → $id не выполнен" }
            enqueue(child.s)
        }
        if (scene.next != "") action("next")
        if (e.knock) {
            action("..-")
            action("bad")
        }
        for (choice in e.choices) if (choice.id != "@shell") action(choice.id)
        // Global commands independent of plot state need only one starting point.
        val cmds = e.commands().filterNot {
            it.id == "status" || it.id.startsWith("sudo locate ") || it.id == "sudo cameras" ||
                it.id == "sudo world reset" && state.node != "wake"
        }.toMutableList()
        if (state.node == "wake") for (id in listOf("root", "fold", "s3")) {
            cmds += Action(secrets.getValue(id).cmd, "", if (id == "root") "red" else "")
        }
        val before = exits
        for (cmd in cmds) {
            val child = Engine(this, e.s.fork())
            val code = if (cmd.id == "sudo play") "sudo play 2347" else cmd.id
            if (cmd.tone == "red") child.unchanged(code, "confirm")
            check(child.command(code, confirmed = cmd.tone == "red").mode == "move") {
                "Команда не сработала в ${state.node}"
            }
            enqueue(child.s)
        }
        check(exits > 0) { "Тупик ${state.node}" }
        if (e.choices.any { it.id == "@shell" }) {
            check(exits > before && cmds.any { it.id != "sudo world reset" && it.id !in secrets.values.map { s -> s.cmd } })
        }
    }
    check(visited == scenes.keys) { "Пропущенные сцены: ${scenes.keys - visited}" }
    check(ends.keys == endings.keys) { "Недоступные финалы: ${endings.keys - ends.keys}" }
    val dawn = ends.getValue("dawn")
    check(dawn.chapterWords.all { it >= 3900 }) { "Объём новых глав: ${dawn.chapterWords}" }
    println("Проверено сцен: ${visited.size}, состояний: ${reached.size}, финалов: ${ends.size}, секретов: ${secrets.size}.")
    println("Кратчайший основной путь: ${dawn.words} русских слов, ${dawn.lines} реплик. В новых главах: ${dawn.chapterWords}.")
}

fun main() {
    val book = Book { File("app/src/main/assets/sudo/novel/$it.txt").readText() }
    book.validate()
    book.checkChapters()
    book.interactions()
    book.explore()
}
