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
    val lines = (1..9).map { Exchange("Игрок $it", "Реплика $it") }
    check(recentTurns(lines) == lines.takeLast(4))
    check(recentTurns(lines + Exchange("Текст", "Р".repeat(1300))).isEmpty())
    check(recentTurns(listOf(Exchange("Текст", "Р".repeat(1300))) + lines.last()) == lines.takeLast(1))
    println("PASS: 4 isolated prompts, progression, follow-up, whole-turn history limits")
}
