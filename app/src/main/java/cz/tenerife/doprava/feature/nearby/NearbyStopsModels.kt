package cz.tenerife.doprava.feature.nearby

import cz.tenerife.doprava.core.model.WalkingMapApp
import cz.tenerife.doprava.data.location.GeoPoint
import cz.tenerife.doprava.feature.lines.RouteDiagramStop

enum class NearbyLocationMode {
    REAL_TENERIFE,
    DEMO_RANDOM
}

data class LineBadgeInfo(
    val shortName: String,
    val colorHex: Long
)

/**
 * One bus line + direction departing from a nearby stop together with its onward stops.
 */
data class ReachableRoute(
    val key: String,
    val routeId: String,
    val shortName: String,
    val longName: String,
    val colorHex: Long,
    val destinationName: String,
    val estimatedMinutes: Int?,
    val onwardStops: List<RouteDiagramStop>,
    val keyStops: List<RouteDiagramStop>
)

/**
 * Logical departing bus stop ranked by walking proximity to the user (or Demo position).
 */
data class NearbyStopItem(
    val rank: Int,
    val primaryStopId: String,
    val stopCode: String,
    val allStopIds: List<String>,
    val allStopCodes: List<String>,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,
    val walkingMinutes: Int,
    val isTransferHub: Boolean,
    val isBidirectional: Boolean,
    val lineBadges: List<LineBadgeInfo>,
    val reachableRoutes: List<ReachableRoute> = emptyList(),
    val isLoadingRoutes: Boolean = false,
    val routesLoaded: Boolean = false
)

sealed interface NearbyStopsStatus {
    data object Initial : NearbyStopsStatus
    data object Locating : NearbyStopsStatus
    data object PermissionRequired : NearbyStopsStatus
    data object LocationDisabled : NearbyStopsStatus
    data class OutsideTenerife(
        val userPoint: GeoPoint,
        val distanceToTenerifeKm: Int
    ) : NearbyStopsStatus

    data class Ready(
        val mode: NearbyLocationMode,
        val currentPoint: GeoPoint,
        val areaLabel: String,
        val stops: List<NearbyStopItem>,
        val isOfflineFallback: Boolean
    ) : NearbyStopsStatus

    data class Error(val message: String) : NearbyStopsStatus
}

data class NearbyStopsUiState(
    val status: NearbyStopsStatus = NearbyStopsStatus.Initial,
    val expandedStopId: String? = null,
    val selectedRouteKey: String? = null,
    val isDiagramFullScreen: Boolean = false,
    val preferredWalkingMapApp: WalkingMapApp = WalkingMapApp.GOOGLE_MAPS
)
