package cz.tenerife.doprava.core.model

import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.i18n.tr

/**
 * Supported automatic live refresh intervals on the departure board.
 */
enum class LiveRefreshInterval(
    val seconds: Int?,
    val label: String
) {
    SECONDS_30(30, "30 s"),
    SECONDS_45(45, "45 s"),
    SECONDS_60(60, "60 s"),
    OFF(null, "Vypnuto");

    fun localizedLabel(lang: AppLanguage = AppLanguage.CS): String {
        return when (this) {
            SECONDS_30, SECONDS_45, SECONDS_60 -> label
            OFF -> tr(lang, "Vypnuto", "Off")
        }
    }

    companion object {
        fun fromSeconds(seconds: Int?): LiveRefreshInterval {
            return entries.firstOrNull { it.seconds == seconds } ?: SECONDS_45
        }
    }
}

enum class WalkingMapApp(val code: String) {
    GOOGLE_MAPS("google_maps"),
    MAPY_COM("mapy_com");

    fun localizedLabel(lang: AppLanguage = AppLanguage.CS): String = when (this) {
        GOOGLE_MAPS -> tr(lang, "Google Mapy", "Google Maps")
        MAPY_COM -> "Mapy.com"
    }

    fun localizedChipLabel(lang: AppLanguage = AppLanguage.CS): String = when (this) {
        GOOGLE_MAPS -> tr(lang, "Google Mapy", "Google Maps")
        MAPY_COM -> "Mapy.com (Mapy.cz)"
    }

    companion object {
        fun fromCode(code: String?): WalkingMapApp {
            return entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
                ?: GOOGLE_MAPS
        }
    }
}

/**
 * Persistent user settings and personalization state backed by Preferences DataStore.
 */
data class AppSettings(
    val selectedStationId: String? = null,
    val favoriteLines: Set<String> = emptySet(),
    val autoGtfsWifiSyncEnabled: Boolean = true,
    val liveRefreshInterval: LiveRefreshInterval = LiveRefreshInterval.SECONDS_45,
    val customStations: List<StationConfig> = emptyList(),
    val language: AppLanguage = AppLanguage.CS,
    val walkingMapApp: WalkingMapApp = WalkingMapApp.GOOGLE_MAPS
) {
    fun isLineFavorite(lineNumber: String): Boolean {
        return normalizeLineKey(lineNumber) in favoriteLines
    }

    companion object {
        fun normalizeLineKey(lineNumber: String): String {
            val cleaned = lineNumber.trim().uppercase()
            return cleaned.trimStart('0').ifEmpty { cleaned }
        }
    }
}
