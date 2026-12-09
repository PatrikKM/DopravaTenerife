package cz.tenerife.doprava.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe navigation destinations for Jetpack Compose Navigation.
 */
@Serializable
data object DepartureBoardDestination

@Serializable
data class DepartureDetailDestination(
    val stationId: String,
    val departureId: String
)

@Serializable
data object SettingsDestination

@Serializable
data object TitsaLinesDestination

@Serializable
data object NearbyStopsDestination

@Serializable
data object HelpDestination

@Serializable
data class RoutePlannerDestination(
    val initialOriginStationId: String? = null
)
