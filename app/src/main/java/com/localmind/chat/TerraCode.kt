package com.localmind.chat

/** Only a user-submitted slash command can route a draft to a tool. */
internal fun terraCommand(input: String): Pair<String, String>? {
    val clean = input.trimStart()
    if (!clean.startsWith('/')) return null
    val token = clean.takeWhile { !it.isWhitespace() }
    val screen = when (token.lowercase()) {
        "/ide" -> "IDE"
        "/phone", "/телефон" -> "Телефон"
        else -> return null
    }
    return screen to clean.drop(token.length).trimStart()
}

internal object TerraCode {
    val starter get() = linkedMapOf(
        "index.html" to """<!doctype html>
<html lang="ru">
<head>
  <meta charset="utf-8">
  <meta name="viewport"
    content="width=device-width, initial-scale=1">
  <title>Первая страница</title>
  <link rel="stylesheet" href="style.css">
</head>
<body>
  <main>
    <small>СТУДИЯ / 01</small>
    <h1>Привет, мир!</h1>
    <p>Меняй код и запускай проект.</p>
    <button>Сменить цвет</button>
  </main>
  <script src="main.js"></script>
</body>
</html>
""",
        "style.css" to """body {
  margin: 0;
  display: grid;
  place-items: center;
  min-height: 100vh;
  background: #102927;
  color: #eefff7;
  font: 17px system-ui, sans-serif;
}
main { padding: 28px; }
small { color: #bcffb5; letter-spacing: 3px; }
h1 { font-size: 40px; margin: 16px 0; }
button {
  background: #bcffb5;
  color: #102927;
  padding: 14px 22px;
  border: 0;
  border-radius: 30px;
  font: inherit;
}
""",
        "main.js" to """const colors = ['#553975', '#183e70', '#102927'];
let step = 0;
const button = document.querySelector('button');
button.onclick = () => {
  const color = colors[step++ % colors.length];
  document.body.style.background = color;
  console.log('Цвет фона', color);
};
console.log('Страница готова');
"""
    )

    private val fence = Regex("""(?ms)^[ \t]*```([^\r\n]*)\r?\n(.*?)^[ \t]*```[ \t]*\r?$""")
    fun fromChat(message: String): Map<String, String> {
        val files = linkedMapOf<String, String>()
        fence.findAll(message).take(16).forEach {
            val language = it.groupValues[1].trim().substringBefore(' ').lowercase()
            val name = when (language) {
                "html", "htm" -> "index.html"
                "css" -> "style.css"
                "javascript", "js" -> "main.js"
                "python", "py" -> "main.py"
                "kotlin", "kt" -> "Main.kt"
                "java" -> "Main.java"
                "rust", "rs" -> "main.rs"
                "json" -> "data.json"
                "markdown", "md" -> "README.md"
                else -> "code.txt"
            }
            files[if (name in files) "${files.size + 1}-$name" else name] = it.groupValues[2]
        }
        return files.ifEmpty { mapOf("code.txt" to message) }
    }

    /** Keep explanatory text outside a single fenced change out of the editor. */
    fun proposedCode(reply: String): String {
        val blocks = fence.findAll(reply).take(2).toList()
        require(blocks.size <= 1 && (blocks.isNotEmpty() || !reply.contains("```"))) {
            "Попроси модель вернуть один законченный блок кода."
        }
        return (blocks.singleOrNull()?.groupValues?.get(2)?.removeSuffix("\n")?.removeSuffix("\r")
            ?: reply).also { require(it.isNotBlank()) { "Модель вернула пустой текст." } }
    }

    fun entry(name: String, names: List<String>): String? {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext in listOf("html", "htm")) return name
        if (ext !in listOf("css", "js")) return null
        return names.firstOrNull { it.equals("index.html", true) }
            ?: names.firstOrNull { it.endsWith(".html", true) }
            ?: name.takeIf { ext == "js" }
    }
}

/** Pack only explicit relative script/style dependencies. The preview has no file or network access. */
internal object TerraPage {
    private val attr = Regex("""(?i)(\s)(src|href)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'<>]+))""")
    private val tags = Regex("""(?i)<(?:link|script)\b[^>]*>""")
    private const val policy = "default-src 'none'; script-src 'unsafe-inline' data:; style-src 'unsafe-inline' data:; img-src data:; font-src data:; media-src data:; form-action 'none'; base-uri 'none'; frame-src 'none'; connect-src 'none'; worker-src 'none'"
    fun render(file: String, source: String, files: Map<String, String>): String {
        var packed = 0
        fun url(name: String): String? {
            val content = files[name] ?: return null
            val mime = when (name.substringAfterLast('.').lowercase()) {
                "js" -> "text/javascript"
                "css" -> "text/css"
                else -> return null
            }
            val bytes = content.toByteArray()
            packed += bytes.size
            require(packed <= 2097152) { "Слишком много подключений CSS и JS." }
            return "data:$mime;charset=utf-8;base64," + java.util.Base64.getEncoder().encodeToString(bytes)
        }
        val html = if (file.endsWith(".js", true)) {
            """<body style="font:16px sans-serif;padding:20px">Вывод скрипта в консоли ниже.<script src="${url(file)}"></script></body>"""
        } else tags.replace(source) { tag ->
            attr.replace(tag.value) { match ->
                val path = match.groupValues.drop(3).firstOrNull { it.isNotEmpty() }.orEmpty()
                    .removePrefix("./").substringBefore('?').substringBefore('#')
                val link = url(path)
                if (link == null) match.value else "${match.groupValues[1]}${match.groupValues[2]}=\"$link\""
            }
        }
        return """<!doctype html><meta charset="utf-8"><meta http-equiv="Content-Security-Policy" content="$policy"><meta name="viewport" content="width=device-width, initial-scale=1">""" + html
    }
}
