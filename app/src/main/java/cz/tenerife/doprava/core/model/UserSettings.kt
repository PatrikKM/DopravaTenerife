package cz.tenerife.doprava.core.model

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

    companion object {
        fun fromSeconds(seconds: Int?): LiveRefreshInterval {
            return entries.firstOrNull { it.seconds == seconds } ?: SECONDS_45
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
    val customStations: List<StationConfig> = emptyList()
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
