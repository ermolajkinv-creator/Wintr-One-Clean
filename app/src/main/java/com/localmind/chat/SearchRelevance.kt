package com.localmind.chat

import java.net.URI
import java.text.Normalizer
import java.util.Locale
import kotlin.math.ceil

/** Select citable passages from the returned text. A URL containing the search string is not evidence. */
internal object SearchRelevance {
    private val token = Regex("""[\p{L}\p{N}]+(?:(?<=\d)\.\d+)*(?:\+\+|#)?""")
    private val quoted = Regex("""["«“]([^"»”]+)["»”]""")
    private val stop = """
        в во к ко у из от для по на с со как что кто чем чего эта это этот эти какие какая какой какое
        каких зачем где когда сколько почему есть ли мне нас мы мой меня о об а и или но же бы без при про через между за до
        такое такой такую пожалуйста подскажи скажи покажи найти найди поищи расскажи объясни можешь можно напиши кратко подробно информацию
        the a an is are was were do does did have has of in at by for from to with on and or as how what
        why when where who which that this me please find show tell about can i my between into search explain briefly could you vs versus
    """.trimIndent().split(Regex("""\s+""")).toSet()
    private val webPreamble = Regex("""(?:найди|поищи|посмотри|проверь|поищите)\s+в\s+(?:интернете|сети)(?=\s|$|[,!?])|\bsearch\s+the\s+web\s+for\b""", RegexOption.IGNORE_CASE)
    private val modifiers = setOf("сегодня", "сейчас", "завтра", "неделю", "дней", "today", "tomorrow", "now")
    private val contextMarkers = setOf("в", "во", "из", "возле", "около", "in", "near")
    private val placeKinds = setOf("г", "городе", "города", "деревне", "селе", "the", "city", "of")
    private val variantNames = setOf("pro", "max", "ultra", "plus", "mini", "lite", "se", "fe", "xl")
    private val structuredId = Regex("""[\p{L}\p{N}]+(?:_[\p{L}\p{N}]+)+""")
    private val alternatives = setOf("vs", "versus", "или", "or", "против")
    private val causalQuestions = setOf("почему", "зачем", "why")
    private val causalEvidence = listOf("почему", "зачем", "причин", "потому", "поэтому", "обусловлен", "объясн",
        "благодаря", "поскольку", "из-за", "приводит к", "вызван", "связан", "механизм", "why", "cause",
        "because", "explains", "reason", "due to", "leads to", "results from")
    private val howToEvidence = listOf("как ", "шаг", "инструкц", "руководств", "способ", "открой", "нажми",
        "выберите", "команд", "перейдите", "how to", "step", "guide", "tutorial", "click", "select", "run the")
    private val infinitiveEnding = Regex("(ить|ать|ять|еть)(ся)?$")
    private enum class Attribution(val verbs: Set<String>, val clues: List<String>) {
        AUTHOR(setOf("написал", "написала", "написаны", "автор", "сочинил", "wrote", "write", "authored", "composed"),
            listOf("автор", "роман", "повесть", "пьеса", "поэма", "песня", "сочинен", "композитор", "written by", "novel", "author", "composer", "play by")),
        INVENTOR(setOf("изобрел", "изобрела", "придумал", "придумала", "invented", "invent", "inventor"),
            listOf("изобрет", "разработ", "созда", "патент", "invent", "patent", "designed", "developed")),
        DISCOVERER(setOf("открыл", "открыла", "обнаружил", "discovered", "discover"),
            listOf("открыт", "открыв", "открыл", "обнаруж", "впервые", "выделен", "discover", "identified", "isolated"))
    }
    private val nameEvidence = Regex("""(?:\p{Lu}[\p{L}'’-]*\s+){1,2}\p{Lu}[\p{L}'’-]*|(?:автор|by)\s*[:—-]?\s+\p{Lu}\p{Ll}+""")
    private val localeTag = Regex("[a-z]{2,3}(?:[-_][a-z0-9]{2,8})*")
    private val numeralCounts = setOf("причин", "советов", "фактов", "примеров", "вариантов", "идей", "лучших",
        "ways", "tips", "examples", "reasons", "facts", "ideas", "best")
    private val trackingKeys = setOf("fbclid", "gclid", "yclid", "msclkid")
    private val russianEnding = Regex(
        "(иями|ией|иям|иях|ями|ами|ого|его|ому|ему|ыми|ими|ах|ях|ов|ев|ам|ям|ом|ем|ой|ей|ую|юю|ая|яя|ое|ее|ые|ие|ый|ий|ых|их|ия|ии|ию|а|я|у|ю|ы|и|е|о|ь)$"
    )
    private val version = Regex("""v(\d+(?:\.\d+)+)""")
    private val number = Regex("""\d+(?:\.\d+)*""")
    private val numberLabels = setOf("version", "error", "code", "status", "year")
    private val russianWord = Regex("[а-я]+")
    private val englishWord = Regex("[a-z]+")

    private fun words(text: String): List<String> {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT).replace('ё', 'е')
        return token.findAll(normalized).map { version.matchEntire(it.value)?.groupValues?.get(1) ?: it.value }.toList()
    }

    private fun stem(word: String): String {
        if (word.length < 4) return word
        if (russianWord.matches(word)) {
            val ending = russianEnding.find(word) ?: return word
            return if (ending.range.first >= 3) word.substring(0, ending.range.first) else word
        }
        if (englishWord.matches(word) && word.endsWith("s") && !word.endsWith("ss") && !word.endsWith("us")) {
            if (word.endsWith("ies") && word.length > 4) return word.dropLast(3) + "y"
            if (listOf("ches", "shes", "sses", "xes", "zzes").any(word::endsWith)) return word.dropLast(2)
            return word.dropLast(1)
        }
        return word
    }

    private class Query(text: String) {
        private val words = words(webPreamble.replace(text, " "))
        private val counts = words.zipWithNext().filter { (n, kind) ->
            n.all(Char::isDigit) && kind in numeralCounts
        }.map { it.first }.toSet()
        private val content = words.filterNot { it in stop || it in counts }
        private val action = words.zipWithNext().firstOrNull { (first, next) ->
            first == "как" && infinitiveEnding.containsMatchIn(next)
        }?.second
        private val actionPrefix = action?.replace(infinitiveEnding, "")?.takeIf { it.length >= 4 }
        private val asksHowTo = action != null || words.zipWithNext().any { it.first == "how" && it.second == "to" }
        private val asksWhy = words.any { it in causalQuestions }
        val language = if (words.any(russianWord::matches)) "ru" else "en"
        private val terms = content.filterNot { it in modifiers }.ifEmpty { content }.map(::stem).toSet()
        private val attribution = if (words.any { it == "кто" || it == "who" }) {
            Attribution.values().firstOrNull { role -> words.any { it in role.verbs } }
        } else null
        private val predicate = attribution?.let { role -> words.first { it in role.verbs } }?.let(::stem)
        private val subjectTerms = terms - setOfNotNull(predicate)
        private val phrases = quoted.findAll(text).map { words(it.groupValues[1]) }.filter { it.isNotEmpty() }.toList() +
            structuredId.findAll(text).map { words(it.value) }.toList()

        // Protect structured identifiers, including "Pixel 8" vs a result about Pixel 7 with 8 GB of RAM.
        // Words on both sides of a decimal number are not necessarily part of a name.
        private val identifiers = words.zipWithNext().filter { (a, b) ->
            number.matches(b) && b !in counts && b.toIntOrNull() !in 1900..2099 &&
                a !in stop && a !in numberLabels && englishWord.matches(a)
        }.map { (a, b) -> listOf(a, b) }
        // A review of Phone 3a may mention Phone 2a in passing. Check the identifier in its heading.
        private val modelPairs = words.zipWithNext().filter { (family, id) ->
            englishWord.matches(family) && family !in stop && family !in numberLabels &&
                id.any(Char::isDigit) && id.any(Char::isLetter)
        }
        // A reference to a related edition in the snippet does not qualify a page titled with a different edition.
        private val editions = words.mapIndexedNotNull { i, word ->
            val names = words.drop(i + 1).takeWhile { it in variantNames }
            if (word.any(Char::isDigit) && names.isNotEmpty()) listOf(word) + names else null
        }
        private val anchors = buildSet {
            words.filter { it !in counts && (it.any(Char::isDigit) || it.endsWith("++") || it.endsWith("#")) }.mapTo(this, ::stem)
            if (words.any { it.any(Char::isDigit) }) words.filter { it in variantNames }.mapTo(this, ::stem)
            for ((i, word) in words.withIndex()) {
                if (word in alternatives) {
                    listOfNotNull(words.getOrNull(i - 1), words.getOrNull(i + 1))
                        .filterNot { it in stop }.mapTo(this, ::stem)
                }
                if (word !in contextMarkers) continue
                val next = words.asSequence().drop(i + 1).firstOrNull { it !in placeKinds } ?: continue
                if (next !in stop && next !in modifiers) add(stem(next))
            }
        }

        fun score(source: WebSource): Double? {
            val title = words(source.title)
            val snippet = words(source.snippet)
            if (modelPairs.any { (family, expected) ->
                val named = title.zipWithNext().filter { (label, id) -> label == family && id.any(Char::isDigit) }
                named.isNotEmpty() && named.none { it.second == expected }
            }) return null
            if (editions.any { edition ->
                val field = if (edition.first() in title) title else snippet
                !field.containsPhrase(edition, fullEdition = true)
            }) return null
            val passage = (source.title + " " + source.snippet).lowercase(Locale.ROOT)
            if (asksWhy && (causalEvidence.none { it in passage } ||
                    snippet.any { it in causalQuestions } && title.containsPhrase(snippet))) return null
            if (asksHowTo && howToEvidence.none { it in passage }) return null
            val titleStems = title.mapTo(mutableSetOf(), ::stem)
            val evidence = snippet.mapTo(titleStems.toMutableSet(), ::stem)
            // Russian headings often use an action noun ("установка") instead of the question's infinitive.
            if (actionPrefix != null && action != null && evidence.any { it.startsWith(actionPrefix) }) {
                evidence.add(stem(action))
            }
            if (attribution != null && predicate != null) {
                if (subjectTerms.isEmpty() || !evidence.containsAll(subjectTerms)) return null
                // An encyclopedia often attributes the subject with a noun ("роман …", "изобретение …").
                // Require a relevant attribution and a name beyond the queried title before relaxing the verb.
                if (predicate !in evidence && attribution.clues.any { it in passage }) {
                    val named = listOf(source.title, source.snippet).any { field ->
                        nameEvidence.findAll(field).any { match ->
                            words(match.value).any { it !in stop && stem(it) !in subjectTerms }
                        }
                    }
                    if (named) evidence.add(predicate)
                }
                if (predicate !in evidence) return null
            }
            if (terms.isEmpty() && phrases.isEmpty()) return null
            if (!evidence.containsAll(anchors)) return null
            if ((phrases + identifiers).any { !title.containsPhrase(it) && !snippet.containsPhrase(it) }) return null
            val matched = terms.count { it in evidence }
            val minimum = if (terms.size <= 3) terms.size else ceil(terms.size * 0.72).toInt()
            if (matched < minimum) return null
            val phraseBonus = if (words.size >= 2 && title.containsPhrase(words)) 1.2 else 0.0
            return phraseBonus + 10.0 * matched / terms.size.coerceAtLeast(1) +
                2.0 * terms.count { it in titleStems } / terms.size.coerceAtLeast(1)
        }
    }

    private fun List<String>.containsPhrase(phrase: List<String>, fullEdition: Boolean = false): Boolean =
        indices.any { start ->
            start + phrase.size <= size && phrase.indices.all { this[start + it] == phrase[it] } &&
                (!fullEdition || getOrNull(start + phrase.size) !in variantNames)
        }

    private data class Candidate(val source: WebSource, val score: Double, val domain: String, val key: String)

    private fun candidate(source: WebSource, query: Query): Candidate? {
        val score = query.score(source) ?: return null
        val uri = runCatching { URI(source.url).normalize() }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme !in setOf("https", "http") || uri.userInfo != null) return null
        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return null
        val port = if (uri.port == -1 || (uri.port == 443 && scheme == "https") || (uri.port == 80 && scheme == "http")) "" else ":${uri.port}"
        val queryParams = uri.rawQuery.orEmpty().split('&')
        fun isLocale(param: String): Boolean = param.substringBefore('=').lowercase(Locale.ROOT) in setOf("hl", "lang") &&
            localeTag.matches(param.substringAfter('=', "").lowercase(Locale.ROOT))
        val locale = queryParams.firstOrNull(::isLocale)?.substringAfter('=')?.lowercase(Locale.ROOT)
        val localePenalty = if (locale != null && locale.split('-', '_').first() != query.language) 0.8 else 0.0
        val params = queryParams.filter { param ->
            val key = param.substringBefore('=').lowercase(Locale.ROOT)
            key.isNotEmpty() && !key.startsWith("utm_") && key !in trackingKeys && !isLocale(param)
        }
        val key = host + port + uri.rawPath.orEmpty().trimEnd('/') + "?" + params.joinToString("&")
        return Candidate(source, score - localePenalty, host, key)
    }

    fun rank(query: String, candidates: List<WebSource>, limit: Int = 3): List<WebSource> {
        if (limit <= 0 || candidates.isEmpty()) return emptyList()
        val request = Query(query)
        val ranked = candidates.mapNotNull { candidate(it, request) }.sortedByDescending { it.score }
            .distinctBy { it.key }.toMutableList()
        val domains = mutableSetOf<String>()
        return buildList {
            while (size < limit && ranked.isNotEmpty()) {
                val next = ranked.maxBy { it.score - if (it.domain in domains) 0.3 else 0.0 }
                add(next.source)
                domains.add(next.domain)
                ranked.remove(next)
            }
        }
    }
}
