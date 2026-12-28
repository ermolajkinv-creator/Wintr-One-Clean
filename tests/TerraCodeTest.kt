package com.localmind.chat

import java.io.File

fun main(args: Array<String>) {
    check(terraCommand("/phone поставь таймер на 5 минут") == ("Телефон" to "поставь таймер на 5 минут"))
    check(terraCommand(" /Телефон   ") == ("Телефон" to ""))
    check(terraCommand("/IDE") == ("IDE" to ""))
    check(terraCommand("текст /phone") == null)
    check(terraCommand("/ide/folder") == null)
    check(terraCommand("/phonebook") == null)
    val raw = "пример\n```html\n<h1>Привет</h1>\n```\n\n```js\nconsole.log(42)\n```"
    val files = TerraCode.fromChat(raw)
    check(files.keys.toList() == listOf("index.html", "main.js"))
    check(files.getValue("main.js") == "console.log(42)\n")
    check(TerraCode.fromChat("plain") == mapOf("code.txt" to "plain"))
    check(TerraCode.proposedCode("OK\n```kotlin\nval n=1\n```") == "val n=1")
    check(runCatching { TerraCode.proposedCode(raw) }.isFailure)
    check(runCatching { TerraCode.proposedCode("```js\nfalse") }.isFailure)
    check(TerraCode.entry("main.js", listOf("index.html")) == "index.html")
    check(TerraCode.entry("main.js", emptyList()) == "main.js")
    check(TerraCode.entry("main.py", listOf("index.html")) == null)
    val starter = TerraCode.starter
    val html = TerraPage.render("index.html", starter.getValue("index.html"), starter)
    check("data:text/javascript" in html && "data:text/css" in html && "connect-src 'none'" in html)
    val isolated = TerraPage.render("index.html", "<script src='../main.js'></script>", starter)
    check("data:text/javascript" !in isolated)
    val solo = mapOf("test.js" to "console.log('hello from JS')")
    val js = TerraPage.render("test.js", "", solo)
    check("data:text/javascript" in js)
    if (args.isNotEmpty()) {
        val dir = File(args[0])
        File(dir,"starter.html").writeText(html)
        File(dir,"js.html").writeText(js)
        File(dir,"no-network.html").writeText(TerraPage.render("index.html",
            """<script src="https://blocked.invalid/test.js"></script><script>fetch("https://blocked.invalid/no").catch(()=>console.log('blocked'))</script>""", emptyMap()))
    }
    println("PASS commands, extraction, suggestion, entry selection, offline web packaging")
}
