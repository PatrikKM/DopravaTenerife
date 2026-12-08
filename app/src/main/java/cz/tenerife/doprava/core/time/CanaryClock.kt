package cz.tenerife.doprava.core.time

import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Provides current date and time in the Canary Islands timezone (`Atlantic/Canary`).
 * Abstracted behind an interface so repositories, ViewModels, and tests share a single
 * deterministic time source.
 */
interface CanaryClock {
    val zoneId: ZoneId
    fun now(): ZonedDateTime
}

class SystemCanaryClock(
    override val zoneId: ZoneId = CANARY_ZONE_ID
) : CanaryClock {

    override fun now(): ZonedDateTime = ZonedDateTime.now(zoneId)

    companion object {
        val CANARY_ZONE_ID: ZoneId = ZoneId.of("Atlantic/Canary")
        val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        val TIME_SECONDS_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
        val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        val DATE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

        fun minutesUntil(target: ZonedDateTime, now: ZonedDateTime): Long {
            val targetMinute = target.withZoneSameInstant(now.zone).truncatedTo(ChronoUnit.MINUTES)
            val currentMinute = now.truncatedTo(ChronoUnit.MINUTES)
            return ChronoUnit.MINUTES.between(currentMinute, targetMinute).coerceAtLeast(0L)
        }

        fun formatCountdown(minutesUntil: Long): String {
            return when {
                minutesUntil <= 0L -> "Nyní"
                minutesUntil < 60L -> "za $minutesUntil min"
                else -> {
                    val hours = minutesUntil / 60L
                    val mins = minutesUntil % 60L
                    if (mins == 0L) "za $hours h" else "za $hours h $mins min"
                }
            }
        }
    }
}
