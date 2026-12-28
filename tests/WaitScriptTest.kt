package games.afterbell.wait

import java.io.File

/** Compile with WaitScript.kt and run from the project root on a plain JVM. */
fun main() {
    val assets = File("app/src/main/assets")
    val script = WaitScript(assets.resolve("wait/story.txt").readText())
    val lookup = "sudo check char"
    val purge = "sudo rm -rf /char/girls pid:0002,0003,0004"
    val wait = "sudo wait"
    check(CHECK == lookup && PURGE == purge && WAIT == wait)
    check(contacts == listOf("mio", "aki", "rin"))
    check(endings.keys == setOf("empty", "echo", "stay", "together"))
    val seen = mutableSetOf<Save>()
    val finals = mutableSetOf<String>()
    val masks = mutableSetOf<Int>()
    var orders = 0

    fun visit(s: Save) {
        if (!seen.add(s)) return
        check(script.restore(s.pack()) == s) { "Cannot restore $s" }
        check(s.calls in 0..7)
        for (pid in 2..4) check(s.heard(pid) == (s.calls and (1 shl (pid - 2)) != 0))
        for (pid in listOf(-1, 0, 1, 5, Int.MAX_VALUE)) check(script.call(s, pid) == s)
        if (s.id != "list") for (pid in 2..4) check(script.call(s, pid) == s)
        if (!s.terminal) for (cmd in listOf(lookup, purge, wait)) {
            val r = script.enter(s, cmd)
            check(r.error && r.tip.isNotBlank() && r.state == s) { "Command outside terminal: $s" }
        }
        if (s.terminal || s.ending) {
            check(script.next(s) == s)
            if (s.ending) finals.add(s.result)
        } else {
            val beat = script.beat(s)
            check(beat.who in names && beat.text.isNotBlank())
            if (beat.sound.isNotEmpty()) check(assets.resolve("sudo/fx/${beat.sound}.wav").isFile)
            val removed = contacts.take(script.deleted(s))
            check(beat.who !in removed && (removed.isEmpty() || beat.who != "all")) { "Deleted speaker at $s" }
        }
    }

    fun readScene(start: Save, id: String, dest: String, calls: Int = start.calls): Save {
        check(start.id == id && start.line == 0)
        val lines = script.scene(start).lines
        check(lines.isNotEmpty())
        var s = start
        var removed = when (id) {
            "gone3" -> 1
            "gone4" -> 2
            "empty", "echo" -> 3
            else -> 0
        }
        for ((i, beat) in lines.withIndex()) {
            visit(s)
            check(s == start.copy(line = i) && script.beat(s) == beat)
            check(script.last(s) == (i == lines.lastIndex))
            if (beat.sound == "delete") {
                check(id == "gone${removed + 2}") { "Unexpected deletion at $s" }
                removed++
            }
            check(script.deleted(s) == removed) { "Wrong visible count at $s" }
            s = script.next(s)
        }
        if (id.startsWith("gone")) {
            val pid = id.last().digitToInt()
            check(lines.count { it.sound == "delete" } == 1)
            check(lines.any { it.who == "os" && "000$pid" in it.text && names.getValue(contacts[pid - 2]) in it.text })
            check(lines.any { it.who == contacts[pid - 2] })
        }
        check(s == Save(dest, calls = calls)) { "Wrong destination after $id: $s" }
        visit(s)
        return s
    }

    fun reject(s: Save, vararg commands: String) {
        for (cmd in commands) {
            val r = script.enter(s, cmd)
            check(r.error && r.state == s && r.tip.isNotBlank()) { "Unexpectedly accepted '$cmd' in $s" }
        }
    }

    fun submit(s: Save, cmd: String): Save {
        val r = script.enter(s, cmd)
        check(!r.error) { "Rejected '$cmd' in $s" }
        return r.state
    }

    fun branches(list: Save) {
        check(list.terminal && !list.cleared && list.checkpoint && script.deleted(list) == 0)
        if (!masks.add(list.calls)) return
        check(submit(list, lookup) == list && "0001" in script.enter(list, lookup).tip)
        reject(list, "", "sudo", "help", "sudo check", "sudo check chars", "sudo\nwait",
            " ".repeat(97) + wait, purge + ";", purge + "\n" + wait, purge + " extra",
            purge.dropLast(5), purge.replace("0002", "0001"), purge.replace("0004", "0003"),
            purge.replace("0002,0003", "0003,0002"), purge.replace("/girls", "/other"),
            purge.replace("-rf", "-r"), purge.replace("pid:", "pid="))
        val peaceful = if (list.calls == 7) "together" else "stay"
        check(submit(list, "  SUDO\tWait ") == submit(list, wait))
        val good = readScene(submit(list, wait), peaceful, "end.$peaceful")
        check(!good.cleared && script.deleted(good) == 0)

        val first = submit(list, purge)
        check(submit(list, "  SUDO  rm -rf /char/girls pid:0002 , 0003,  0004  ") == first)
        val second = readScene(first, "gone2", "gone3")
        val third = readScene(second, "gone3", "gone4")
        val alone = readScene(third, "gone4", "empty")
        val empty = readScene(alone, "empty", "end.empty")
        check(empty.cleared && script.deleted(empty) == 3)
        val console = Save("void", calls = empty.calls)
        visit(console)
        check(console.terminal && console.cleared && script.deleted(console) == 3)
        check(submit(console, lookup) == console && "0001" in script.enter(console, lookup).tip)
        reject(console, purge, "sudo wait now")
        val echo = readScene(submit(console, wait), "echo", "end.echo")
        check(echo.cleared && script.deleted(echo) == 3)
    }

    fun call(list: Save, pid: Int): Save {
        val begin = script.call(list, pid)
        check(begin.calls == list.calls)
        val back = readScene(begin, "talk$pid", "list", list.calls or (1 shl (pid - 2)))
        check(back.heard(pid))
        return back
    }

    fun explore(list: Save, remaining: Set<Int>) {
        branches(list)
        if (remaining.isEmpty()) orders++
        for (pid in remaining) {
            val back = call(list, pid)
            check(call(back, pid) == back)
            explore(back, remaining - pid)
        }
    }

    for (bad in listOf(null, "", "intro", "intro:0:", "intro:-1:0", "intro:0:1", "boot:0:2", "found:0:4",
        "list:1:0", "list:0:-1", "list:0:8", "list:0:2147483648", "void:-1:3", "talk1:0:0", "gone5:0:3",
        "end.empty:2:0", "end.void:0:0", "stay:0:7", "end.stay:0:7", "together:0:6", "end.together:0:3",
        "intro:0:0:0", "xyz:0:0", "intro:${script.scene(Save()).lines.size}:0")) {
        check(script.restore(bad) == null) { "Accepted broken save $bad" }
    }
    val start = Save()
    check(script.scene(start).lines.any { it.text == lookup })
    val boot = readScene(start, "intro", "boot")
    check(!boot.checkpoint && boot.terminal)
    reject(boot, wait, purge, "", "sudo check char 0001", "x".repeat(4096))
    val found = submit(boot, lookup)
    check(submit(boot, "  SUDO  check\tChar ") == found)
    for (cmd in listOf(wait, purge)) check(script.scene(found).lines.any { it.text == cmd })
    explore(readScene(found, "found", "list"), setOf(2, 3, 4))
    check(orders == 6 && masks == (0..7).toSet())
    check(finals == endings.keys)
    check(seen.map { it.id }.containsAll(titles.keys))
    println("PASS: ${titles.size} scenes, $orders call orders, ${masks.size} contact masks, " +
        "${finals.size} endings, ${seen.size} distinct restored states")
}
