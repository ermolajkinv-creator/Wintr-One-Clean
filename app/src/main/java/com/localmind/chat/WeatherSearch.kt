package com.localmind.chat

import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/** Structured evidence for short city forecasts. Other questions use ordinary web search. */
internal object WeatherSearch {
    private val weather = Regex("""^(?:(?:какая |какой )?(?:погода|прогноз погоды)|weather(?: forecast)?)\s+(.+)$""")
    private val location = Regex("""[\p{L}]+(?:[- ][\p{L}]+){0,4}""")
    private val timeWords = Regex("""(?:^|\s)(на сегодня|на завтра|сегодня|завтра|сейчас|today|tomorrow|now)(?=\s|$)""")
    private data class Query(val place: String, val inflected: Boolean, val period: String)

    private fun parseQuery(input: String): Query? {
        val text = input.trim().trimEnd('?', '.', '!').lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ")
        val rest = weather.matchEntire(text)?.groupValues?.get(1) ?: return null
        val time = timeWords.findAll(rest).toList()
        if (time.size > 1) return null
        val day = time.singleOrNull()?.groupValues?.get(1).orEmpty().removePrefix("на ")
        val placeText = timeWords.replace(rest, "").trim()
        val prep = listOf("в ", "во ", "in ").firstOrNull { placeText.startsWith(it) }
        val place = placeText.removePrefix(prep.orEmpty())
        if (!location.matches(place) || place.length !in 2..80) return null
        return Query(place, prep == "в " || prep == "во ", day)
    }

    private fun norm(s: String) = s.lowercase(Locale.ROOT).replace('ё', 'е')
    private fun forms(name: String): Set<String> {
        val word = norm(name)
        if (word.isEmpty()) return emptySet()
        return buildSet {
            add(word)
            when {
                word.endsWith("ия") -> add(word.dropLast(1) + "и")
                word.endsWith("ая") -> add(word.dropLast(2) + "ой")
                word.endsWith("ий") || word.endsWith("ее") -> add(word.dropLast(2) + "ем")
                word.endsWith("ый") || word.endsWith("ое") -> add(word.dropLast(2) + "ом")
                word.endsWith("ь") -> { add(word.dropLast(1) + "и"); add(word.dropLast(1) + "е") }
                word.last() in "аяой" -> add(word.dropLast(1) + "е")
                word.last() in "бвгджзклмнпрстфхцчшщ" -> add(word + "е")
            }
        }
    }

    private fun matches(candidate: String, query: Query): Boolean {
        if (norm(candidate) == norm(query.place)) return true
        if (!query.inflected) return false
        val words = candidate.split('-', ' ')
        val requested = query.place.split('-', ' ')
        return words.size == requested.size && words.indices.all { norm(requested[it]) in forms(words[it]) }
    }

    suspend fun lookup(query: String, read: suspend (URI) -> String): WebResults? {
        val request = parseQuery(query) ?: return null
        // Search the distinctive last word's stem for inflected names (Вичуге → Вичуг).
        // The entire returned city name still has to match, including multiword names.
        val word = request.place.substringAfterLast(' ').substringAfterLast('-')
        val term = if (request.inflected && word.length > 3 && word.last() in "еи")
            word.dropLast(1) else request.place
        val language = if (request.place.any { it in 'а'..'я' || it == 'ё' }) "ru" else "en"
        val geocoding = URI("https://geocoding-api.open-meteo.com/v1/search?name=" +
            URLEncoder.encode(term, "UTF-8") + "&count=30&language=$language&format=json")
        val places = JSONObject(read(geocoding)).optJSONArray("results") ?: return null
        val candidates = (0 until places.length()).mapNotNull { places.optJSONObject(it) }
            .filter { it.optString("feature_code").startsWith("PPL") && matches(it.optString("name"), request) }
        val city = candidates.singleOrNull() ?: return null
        val lat = city.optDouble("latitude")
        val lon = city.optDouble("longitude")
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        val uri = URI("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&timezone=auto&current=temperature_2m" +
            "&daily=temperature_2m_min,temperature_2m_max,precipitation_probability_max,weather_code&forecast_days=2")
        val forecast = JSONObject(read(uri))
        val zone = runCatching { ZoneId.of(forecast.getString("timezone")) }.getOrNull() ?: return null
        val localNow = LocalDateTime.now(zone)
        val today = localNow.toLocalDate()
        val tomorrow = request.period in setOf("завтра", "tomorrow")
        val day = if (tomorrow) today.plusDays(1) else today
        val daily = forecast.optJSONObject("daily") ?: return null
        val dates = daily.optJSONArray("time") ?: return null
        val idx = (0 until dates.length()).firstOrNull { dates.optString(it) == day.toString() } ?: return null
        val min = daily.optJSONArray("temperature_2m_min")?.optDouble(idx) ?: return null
        val max = daily.optJSONArray("temperature_2m_max")?.optDouble(idx) ?: return null
        if (!min.isFinite() || !max.isFinite()) return null
        val current = forecast.optJSONObject("current")
        val now = runCatching { LocalDateTime.parse(current?.optString("time")) }.getOrNull()
            ?.takeIf { it.toLocalDate() == today && !it.isBefore(localNow.minusHours(3)) && !it.isAfter(localNow.plusMinutes(15)) }
        val temp = current?.optDouble("temperature_2m") ?: Double.NaN
        if (request.period in setOf("сейчас", "now") && (now == null || !temp.isFinite())) return null
        val cityLabel = listOf("name", "admin1", "country").map { city.optString(it) }
            .filter { it.isNotBlank() }.distinct().joinToString(", ")
        val snippet = buildString {
            if (!tomorrow && now != null && temp.isFinite()) {
                append("На ${now.toLocalTime()} по местному времени ${degrees(temp)} °C. ")
            }
            append("Прогноз на $day: от ${degrees(min)} до ${degrees(max)} °C")
            conditions(daily.optJSONArray("weather_code")?.optInt(idx, -1))?.let { append(", $it") }
            daily.optJSONArray("precipitation_probability_max")?.optInt(idx, -1)?.takeIf { it in 0..100 }?.let {
                append(", вероятность осадков до $it%")
            }
            append(".")
        }
        return WebResults("Open-Meteo", listOf(WebSource("Погода · $cityLabel · $day", uri.toString(), snippet)))
    }

    private fun degrees(value: Double) = value.toString().removeSuffix(".0").replace('.', ',')

    private fun conditions(code: Int?) = when (code) {
        0 -> "ясно"
        1 -> "преимущественно ясно"
        2 -> "переменная облачность"
        3 -> "пасмурно"
        45, 48 -> "туман"
        51, 53, 55, 56, 57 -> "морось"
        61, 63, 65, 66, 67 -> "дождь"
        71, 73, 75, 77 -> "снег"
        80, 81, 82 -> "ливневый дождь"
        85, 86 -> "снежные заряды"
        95, 96, 99 -> "гроза"
        else -> null
    }
}
