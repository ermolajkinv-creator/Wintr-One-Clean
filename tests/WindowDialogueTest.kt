package games.afterbell.afterstory

import java.io.File

/** Compile with Story, WindowStory and WindowDialogue. No Android runtime or model needed. */
fun main() {
    val personas = routes.associateWith { File("app/src/main/assets/afterstory/" + it.id + ".txt").readText() }
    val visited = mutableSetOf<WindowState>()
    val endings = mutableSetOf<String>()
    val questions = mutableSetOf<String>()
    var prompts = 0

    fun visit(s: WindowState, choice: String?) {
        if (!visited.add(s)) return
        val page = WindowStory.page(s)
        val actors = if (s.id == "all") routes else listOf(routes.single { it.id == s.id })
        val suggestions = actors.map { actor ->
            val persona = personas.getValue(actor)
            val match = if (s.id == "all") null else "Ничья на 36-м ходу."
            val prompt = WindowDialogue.instruction(s, actor, persona, match, choice)
            prompts++
            check(WORLD_RULE in prompt)
            check(prompt.startsWith("Ты " + actor.name) && prompt.length <= 1700 && REPLY_STYLE in prompt)
            check(persona.split("\n\n")[1].substringBefore('.') in prompt)
            check(personas.values.none { it.split("\n\n").last().trim() in prompt })
            check(WindowStory.title(s.id) in prompt && page.text in prompt)
            check(page.choices.none { "«$it»" in prompt })
            if (choice != null) check(choice in prompt)
            if (match != null) check(match in prompt) else check("шахматах" !in prompt)
            if (page.ending == null) check("Финал «" !in prompt)
            else {
                check("Финал «" + page.ending + "»" in prompt)
                endings += page.ending
            }

            val turns = (0..5).map { turn ->
                WindowDialogue.suggestions(s, actor, turn).also { options ->
                    check(options.size in 2..3 && options.distinct() == options)
                    check(options.all { it.isNotBlank() && it.length <= 42 && it !in page.choices })
                }
            }
            check(turns.zipWithNext().all { (a, b) -> a.none { it in b } })
            val allOptions = turns.flatten()
            for (i in 0..2) {
                val clue = WindowStory.clue(s, i)
                val found = s.clues and (1 shl i) != 0
                val question = WindowDialogue.askAbout(WindowStory.inspect(s, i), i)
                check((clue in prompt) == found)
                check((question in allOptions) == found)
                check((WindowDialogue.askAbout(s, i) == question) == found)
                questions += question
            }
            turns.first()
        }
        check(suggestions.distinct().size == actors.size)
        if (page.ending == null) {
            for (i in 0..2) visit(WindowStory.inspect(s, i), choice)
            page.choices.forEachIndexed { index, text -> visit(WindowStory.choose(s, index), text) }
        }
    }

    (routes.map { it.id } + "all").forEach { id ->
        val s = WindowState(id)
        check(WindowDialogue.askAbout(s, -1) == WindowDialogue.askAbout(s, 42))
        visit(s, null)
    }
    check(questions.size == 15 && endings.size == 15)
    check(runCatching { WindowDialogue.instruction(WindowState("mio"), routes.last(), "", null, null) }.isFailure)
    println("PASS: $prompts local scene prompts across " + visited.size + " states, 15 clues, 15 endings and 4 shared-room voices")
}
