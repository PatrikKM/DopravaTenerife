package cz.tenerife.doprava.core.model

import cz.tenerife.doprava.core.time.SystemCanaryClock
import java.time.ZonedDateTime

/**
 * UI-ready detail aggregate holding the base [Departure] along with whichever trip
 * (the original departure or one of the 5 upcoming departures) is currently focused on the timeline.
 */
data class DepartureDetail(
    val station: StationConfig,
    val departure: Departure,
    val activeTripId: String,
    val activeScheduledDeparture: ZonedDateTime,
    val activeDelayMinutes: Int,
    val activeStops: List<RouteStop>,
    val upcomingTrips: List<UpcomingTrip>,
    val activeTravelDurationMinutes: Int = departure.travelDurationMinutes,
    val activePlatformLabel: String = departure.platformLabel,
    val activeDestination: String = departure.destination,
    val activeDayNote: String? = null,
    val isLastTripOfDay: Boolean = departure.isLastTripOfDay,
    val activeIsLiveTracked: Boolean = departure.isLiveTracked
) {
    val activeEstimatedDeparture: ZonedDateTime
        get() = activeScheduledDeparture.plusMinutes(activeDelayMinutes.coerceAtLeast(0).toLong())

    val activeDelayStatus: DelayStatus
        get() = DelayStatus.fromMinutes(activeDelayMinutes)

    val isShowingOriginalTrip: Boolean
        get() = activeTripId == departure.id

    fun minutesUntilActiveDeparture(now: ZonedDateTime): Long =
        SystemCanaryClock.minutesUntil(activeEstimatedDeparture, now)
}
