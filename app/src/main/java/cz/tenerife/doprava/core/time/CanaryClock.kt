package cz.tenerife.doprava.core.time

import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.i18n.tr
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

        fun formatCountdown(
            minutesUntil: Long,
            lang: AppLanguage = AppLanguage.CS
        ): String {
            return when {
                minutesUntil <= 0L -> tr(lang, "Nyní", "Now")
                minutesUntil < 60L -> tr(lang, "za $minutesUntil min", "in $minutesUntil min")
                else -> {
                    val hours = minutesUntil / 60L
                    val mins = minutesUntil % 60L
                    if (mins == 0L) {
                        tr(lang, "za $hours h", "in $hours h")
                    } else {
                        tr(lang, "za $hours h $mins min", "in $hours h $mins min")
                    }
                }
            }
        }
    }
}
