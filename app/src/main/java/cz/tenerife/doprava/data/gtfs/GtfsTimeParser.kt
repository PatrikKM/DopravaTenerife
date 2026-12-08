package cz.tenerife.doprava.data.gtfs

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/**
 * Parses GTFS time strings (including >= 24:00:00 post-midnight service times),
 * GTFS yyyyMMdd dates, and route hex colors.
 */
object GtfsTimeParser {

    val GTFS_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE

    private val FALLBACK_ROUTE_COLORS = listOf(
        0xFF16A34A,
        0xFF0284C7,
        0xFFD97706,
        0xFF0D9488,
        0xFFDC2626,
        0xFF7C3AED,
        0xFF2563EB,
        0xFFDB2777
    )

    fun parseSecondsOrNull(raw: String?): Int? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null

        val parts = value.split(':')
        if (parts.size !in 2..3) return null

        val hours = parts[0].toIntOrNull() ?: return null
        val minutes = parts[1].toIntOrNull() ?: return null
        val seconds = if (parts.size == 3) parts[2].toIntOrNull() ?: return null else 0

        if (hours < 0 || minutes !in 0..59 || seconds !in 0..59) return null
        return hours * 3600 + minutes * 60 + seconds
    }

    fun toZonedDateTime(
        serviceDate: LocalDate,
        secondsSinceMidnight: Int,
        zoneId: ZoneId
    ): ZonedDateTime {
        val safeSeconds = secondsSinceMidnight.coerceAtLeast(0)
        val dayOffset = (safeSeconds / 86_400).toLong()
        val timeOfDaySeconds = (safeSeconds % 86_400).toLong()
        return serviceDate
            .plusDays(dayOffset)
            .atStartOfDay(zoneId)
            .plusSeconds(timeOfDaySeconds)
    }

    fun formatGtfsDate(date: LocalDate): String = date.format(GTFS_DATE_FORMATTER)

    fun parseRouteColor(rawColor: String?, lineNumber: String): Long {
        val cleaned = rawColor?.trim()?.removePrefix("#").orEmpty()
        if (cleaned.length == 6) {
            val rgb = cleaned.toLongOrNull(16)
            if (rgb != null) {
                return 0xFF000000L or rgb
            }
        }
        val index = abs(lineNumber.hashCode()) % FALLBACK_ROUTE_COLORS.size
        return FALLBACK_ROUTE_COLORS[index]
    }
}
