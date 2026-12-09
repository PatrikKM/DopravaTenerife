package cz.tenerife.doprava.core.model

import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.i18n.tr

/**
 * Standardized punctuality classification matching real-time station departure boards:
 * - ON_TIME: 0 min (or early)
 * - SLIGHT_DELAY: +1 to +5 min
 * - MAJOR_DELAY: above +5 min
 */
enum class DelayStatus {
    ON_TIME,
    SLIGHT_DELAY,
    MAJOR_DELAY;

    fun formatLabel(delayMinutes: Int, lang: AppLanguage = AppLanguage.CS): String {
        return when (this) {
            ON_TIME -> tr(lang, "Včas", "On time")
            SLIGHT_DELAY, MAJOR_DELAY -> "+$delayMinutes min"
        }
    }

    companion object {
        fun fromMinutes(delayMinutes: Int): DelayStatus = when {
            delayMinutes <= 0 -> ON_TIME
            delayMinutes <= 5 -> SLIGHT_DELAY
            else -> MAJOR_DELAY
        }
    }
}
