package cz.tenerife.doprava.data.remote

import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.tr
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Resilient Jsoup parser for TITSA public stop arrival/departure HTML pages
 * (`correspondencias.php` and `movil.titsa.com/infoparada.php`).
 * Never throws on malformed or changed HTML; skips unparseable fragments gracefully.
 */
object TitsaHtmlParser {

    private val LINE_NUMBER_REGEX = Regex("""\b(\d{1,4})\b""")
    private val HOUR_MIN_REGEX = Regex("""(\d{1,2})\s*h(?:\s*(\d{1,2})\s*m(?:in)?)?""", RegexOption.IGNORE_CASE)
    private val MINUTES_REGEX = Regex("""(\d{1,3})\s*(?:min|minutos|min\.|')\b""", RegexOption.IGNORE_CASE)
    private val LESS_THAN_ONE_MIN_REGEX = Regex("""<\s*1\s*min""", RegexOption.IGNORE_CASE)
    private val HEADER_WORDS = setOf("linea", "línea", "destino", "tiempo", "minutos", "llegada", "proxima", "próxima")

    fun parse(html: String, stopId: String): List<LiveDepartureEstimate> {
        if (html.isBlank()) return emptyList()

        return runCatching {
            val document = Jsoup.parse(html)
            val results = LinkedHashMap<String, LiveDepartureEstimate>()

            // 1. Standard table rows used by correspondencias.php & infoparada.php
            for (row in document.select("table tr")) {
                val cells = row.select("td")
                if (cells.size >= 2) {
                    parseCells(cells, stopId)?.let { estimate ->
                        results.putIfAbsent(dedupKey(estimate), estimate)
                    }
                }
            }

            // 2. Fallback: leaf mobile card/list elements if no table estimates were extracted
            if (results.isEmpty()) {
                val blocks = document.select("li, div.linea, div.guagua, div.parada, div.row")
                for (block in blocks) {
                    if (block.select("table").isNotEmpty()) continue
                    val hasNestedItems = block.children().any { child ->
                        child.tagName() == "li" ||
                            child.hasClass("linea") ||
                            child.hasClass("guagua") ||
                            child.hasClass("row")
                    }
                    if (hasNestedItems) continue
                    parseTextBlock(block.text(), stopId)?.let { estimate ->
                        results.putIfAbsent(dedupKey(estimate), estimate)
                    }
                }
            }

            results.values.toList()
        }.getOrDefault(emptyList())
    }

    private fun parseCells(cells: List<Element>, stopId: String): LiveDepartureEstimate? {
        val texts = cells.map { it.text().trim() }.filter { it.isNotEmpty() }
        if (texts.size < 2) return null

        val joinedLower = texts.joinToString(" ").lowercase()
        if (HEADER_WORDS.count { joinedLower.contains(it) } >= 2 &&
            texts.none { parseCountdown(it) != null }
        ) {
            return null
        }

        val lineIndex = texts.indexOfFirst { text ->
            val clean = text.removePrefix("L").removePrefix("l").trim()
            clean.matches(Regex("""\d{1,4}"""))
        }
        if (lineIndex == -1) return null

        val lineNumber = texts[lineIndex].removePrefix("L").removePrefix("l").trim()

        var countdownIndex = -1
        var countdown: Pair<Int, Boolean>? = null
        for (i in texts.indices) {
            if (i == lineIndex) continue
            val parsed = parseCountdown(texts[i])
            if (parsed != null) {
                countdownIndex = i
                countdown = parsed
                break
            }
        }
        if (countdown == null) {
            // Also check trailing bare integer in the last cell (some mobile views omit "min")
            val lastIndex = texts.lastIndex
            if (lastIndex != lineIndex) {
                val bareMinutes = texts[lastIndex].toIntOrNull()
                if (bareMinutes != null && bareMinutes in 0..180) {
                    countdownIndex = lastIndex
                    countdown = bareMinutes to (bareMinutes == 0)
                }
            }
        }
        val finalCountdown = countdown ?: return null

        val destination = texts
            .filterIndexed { index, _ -> index != lineIndex && index != countdownIndex }
            .firstOrNull { !it.matches(Regex("""\d+""")) }
            .orEmpty()
            .ifBlank { tr(AppLanguageState.current, "Směr dle jízdního řádu", "Direction per timetable") }

        return LiveDepartureEstimate(
            lineNumber = lineNumber,
            destination = destination,
            minutesUntilDeparture = finalCountdown.first,
            isImminent = finalCountdown.second,
            stopId = stopId,
            rawCountdownText = texts[countdownIndex]
        )
    }

    private fun parseTextBlock(rawText: String, stopId: String): LiveDepartureEstimate? {
        val text = rawText.trim()
        if (text.length < 4 || text.length > 160) return null

        val countdown = parseCountdown(text) ?: return null
        val lineMatch = LINE_NUMBER_REGEX.find(text) ?: return null
        val lineNumber = lineMatch.groupValues[1]

        val destination = text
            .replace(lineMatch.value, "")
            .replace(HOUR_MIN_REGEX, "")
            .replace(MINUTES_REGEX, "")
            .replace(LESS_THAN_ONE_MIN_REGEX, "")
            .replace(Regex("""\b(inminente|llegando|ahora)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[|\-–:]+"""), " ")
            .trim()
            .ifBlank { tr(AppLanguageState.current, "Směr dle jízdního řádu", "Direction per timetable") }

        return LiveDepartureEstimate(
            lineNumber = lineNumber,
            destination = destination,
            minutesUntilDeparture = countdown.first,
            isImminent = countdown.second,
            stopId = stopId,
            rawCountdownText = text
        )
    }

    internal fun parseCountdown(raw: String): Pair<Int, Boolean>? {
        val text = raw.trim().lowercase()
        if (text.isEmpty()) return null

        if (text.contains("inminente") ||
            text.contains("llegando") ||
            text.contains("ahora") ||
            LESS_THAN_ONE_MIN_REGEX.containsMatchIn(text)
        ) {
            return 0 to true
        }

        HOUR_MIN_REGEX.find(text)?.let { match ->
            val hours = match.groupValues[1].toIntOrNull() ?: return null
            val mins = match.groupValues[2].toIntOrNull() ?: 0
            val total = hours * 60 + mins
            if (total in 0..360) {
                return total to (total == 0)
            }
        }

        MINUTES_REGEX.find(text)?.let { match ->
            val mins = match.groupValues[1].toIntOrNull() ?: return null
            if (mins in 0..360) {
                return mins to (mins == 0)
            }
        }

        return null
    }

    private fun dedupKey(estimate: LiveDepartureEstimate): String {
        val normalizedLine = estimate.lineNumber.trimStart('0').ifEmpty { estimate.lineNumber }
        return "$normalizedLine|${estimate.destination.lowercase()}|${estimate.minutesUntilDeparture}"
    }
}
