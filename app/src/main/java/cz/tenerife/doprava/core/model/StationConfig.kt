package cz.tenerife.doprava.core.model

/**
 * Metadata for an individual boarding bay (Dársena) at a configured bus station.
 */
data class PlatformInfo(
    val number: String,
    val label: String,
    val zone: String? = null,
    val description: String? = null
)

/**
 * Declarative station configuration stored in [cz.tenerife.doprava.domain.station.StationRegistry].
 * Adding a new Tenerife city or interchange requires only adding a new [StationConfig] entry.
 *
 * [platformMap] maps line numbers (e.g., "014", "110") to default Dársena bay numbers when
 * GTFS stops.txt omits `platform_code`.
 */
data class StationConfig(
    val id: String,
    val city: String,
    val stationName: String,
    val titsaStopIds: List<String>,
    val platforms: Map<String, PlatformInfo> = emptyMap(),
    val platformMap: Map<String, String> = emptyMap(),
    val zoneId: String = "Atlantic/Canary",
    val subtitle: String? = null,
    val gtfsNameKeywords: List<String> = emptyList(),
    val isCustom: Boolean = false
) {
    fun resolvePlatformLabel(platformNumber: String): String {
        return platforms[platformNumber]?.label ?: "Dársena $platformNumber"
    }

    fun resolvePlatformZone(platformNumber: String): String? {
        return platforms[platformNumber]?.zone
    }

    /**
     * Two-tier platform resolution:
     * 1. GTFS `platform_code` if provided.
     * 2. Extensible [platformMap] for the given line number.
     * 3. Fallback to the GTFS stop code.
     */
    fun resolvePlatformForLine(
        gtfsPlatformCode: String?,
        lineNumber: String,
        fallbackStopCode: String
    ): Pair<String, String> {
        val cleanedGtfs = gtfsPlatformCode?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanedGtfs != null) {
            return cleanedGtfs to resolvePlatformLabel(cleanedGtfs)
        }

        val normalized = lineNumber.trim()
        val unpadded = normalized.trimStart('0').ifEmpty { normalized }
        val padded = normalized.padStart(3, '0')
        val mappedBay = platformMap[normalized]
            ?: platformMap[unpadded]
            ?: platformMap[padded]

        if (!mappedBay.isNullOrBlank()) {
            return mappedBay to resolvePlatformLabel(mappedBay)
        }

        return fallbackStopCode to "Zast. $fallbackStopCode"
    }
}
