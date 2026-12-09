package cz.tenerife.doprava.feature.planner

import cz.tenerife.doprava.core.model.WalkingMapApp
import cz.tenerife.doprava.data.gtfs.GtfsSyncState
import java.time.ZonedDateTime

enum class ActivePlannerField {
    ORIGIN,
    DESTINATION,
    NONE
}

sealed interface RoutePlanContentState {
    data object Idle : RoutePlanContentState

    data object Loading : RoutePlanContentState

    data class Success(
        val itineraries: List<PlannedItinerary>,
        val selectedItineraryId: String,
        val expandedLegKeys: Set<String> = emptySet()
    ) : RoutePlanContentState

    data class Empty(
        val message: String,
        val canTryTomorrow: Boolean = false
    ) : RoutePlanContentState

    data class Error(
        val message: String
    ) : RoutePlanContentState
}

data class RoutePlannerUiState(
    val originQuery: String = "",
    val destinationQuery: String = "",
    val selectedOrigin: PlannerStopSelection? = null,
    val selectedDestination: PlannerStopSelection? = null,
    val activeField: ActivePlannerField = ActivePlannerField.NONE,
    val stopSuggestions: List<PlannerStopSelection> = emptyList(),
    val timePreset: DepartureTimePreset = DepartureTimePreset.NOW,
    val customDepartureTime: CustomDepartureTime = CustomDepartureTime(),
    val effectiveSearchTime: ZonedDateTime,
    val currentCanaryTime: ZonedDateTime,
    val preferredWalkingApp: WalkingMapApp = WalkingMapApp.GOOGLE_MAPS,
    val hasGtfsData: Boolean = false,
    val gtfsSyncState: GtfsSyncState = GtfsSyncState.Idle,
    val planState: RoutePlanContentState = RoutePlanContentState.Idle
) {
    val canSearch: Boolean
        get() = selectedOrigin != null &&
            selectedDestination != null &&
            selectedOrigin.key != selectedDestination.key &&
            hasGtfsData
}
