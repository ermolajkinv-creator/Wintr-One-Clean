package games.afterbell.afterstory

import java.io.File

fun main() {
    check(routes.map { it.id }.toSet() == setOf("mio", "aki", "rin", "yuna"))
    val personas = routes.map { File("app/src/main/assets/afterstory/" + it.id + ".txt").readText().trim() }
    routes.forEachIndexed { index, route ->
        check(route.name in personas[index] && route.scenes.size == 3)
        for (step in 0..4) {
            val instruction = route.instruction(personas[index], step)
            check(WORLD_RULE in instruction)
            check(route.opening in instruction)
            check(personas.count { it in instruction } == 1)
            route.scenes.forEachIndexed { i, scene ->
                check((scene.direction in instruction) == (step == i))
                check(scene.suggestions.size >= 2 && scene.suggestions.all { it.isNotBlank() })
            }
        }
    }
    val reactions = mutableSetOf<String>()
    for (actor in routes) {
        fun react(text: String, prior: List<Exchange> = emptyList()) =
            Attachment.read(actor.id, prior, text)
        val ordinary = react("Давай в другой день?")
        check(ordinary.strength == 1)
        check(react("Привет, " + actor.name).strength == 1)
        check(react("Ты мне нравишься, я люблю тебя").strength == 2)
        val jealousy = react("Я встречаюсь с другой")
        check(jealousy.strength == 3 && jealousy.direction.contains("ревнуешь"))
        check(reactions.add(jealousy.action) && jealousy.action in jealousy.instruction())
        check(react("Хватит. Я люблю другую").strength == 0)
        check(react("Я не люблю тебя").strength == 0)
        check(react("Не уходи").strength == 2)
        val pause = listOf(Exchange("Стоп!", "Хорошо.")) + List(6) { Exchange("Сегодня тепло?", "Да.") }
        check(react("Моя девушка",pause).strength == 0)
        check(react("Продолжим",pause).strength > 0)
        check(Attachment.read(actor.id, emptyList(), "Ты ревнуешь?", true).strength == 0)
    }
    val lines = (1..9).map { Exchange("Игрок $it", "Реплика $it") }
    check(recentTurns(lines) == lines.takeLast(4))
    val long = Exchange("Текст", "Р".repeat(1300))
    check(recentTurns(lines + long).last() == long)
    check(recentTurns(lines + Exchange("", "Письмо")) == lines.takeLast(4))
    check(recentTurns(lines + Exchange("Ты тут?", "Р".repeat(4000))).single().answer.length <= 2400)
    check(Attachment.read("mio", emptyList(), "Привет", rivalId = "rin").strength == 3)
    check(Attachment.read("mio", emptyList(), "Хватит", rivalId = "rin").strength == 0)
    check(recentTurns(listOf(Exchange("Текст", "Р".repeat(3100))) + lines.last()) == lines.takeLast(1))
    println("PASS: 4 isolated prompts, progression, follow-up, whole-turn history limits")
}
