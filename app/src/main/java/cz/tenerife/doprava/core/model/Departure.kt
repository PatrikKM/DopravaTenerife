package cz.tenerife.doprava.core.model

import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.time.SystemCanaryClock
import java.time.ZonedDateTime

enum class LineType(val displayLabel: String) {
    URBAN("Městská"),
    METROPOLITAN("Metropolitní"),
    INTERURBAN("Meziměstská"),
    EXPRESS("Express"),
    AIRPORT("Letištní");

    fun localizedLabel(lang: AppLanguage = AppLanguage.CS): String = when (this) {
        URBAN -> tr(lang, "Městská", "Urban")
        METROPOLITAN -> tr(lang, "Metropolitní", "Metropolitan")
        INTERURBAN -> tr(lang, "Meziměstská", "Interurban")
        EXPRESS -> "Express"
        AIRPORT -> tr(lang, "Letištní", "Airport")
    }
}

/**
 * One of the subsequent departures of the same line and direction shown in Departure Detail.
 */
data class UpcomingTrip(
    val tripId: String,
    val scheduledDeparture: ZonedDateTime,
    val delayMinutes: Int,
    val stops: List<RouteStop>,
    val dayNote: String? = null,
    val travelDurationMinutes: Int? = null,
    val platformLabel: String? = null,
    val destination: String? = null,
    val isLiveTracked: Boolean = false
) {
    val estimatedDeparture: ZonedDateTime
        get() = scheduledDeparture.plusMinutes(delayMinutes.coerceAtLeast(0).toLong())

    val delayStatus: DelayStatus
        get() = DelayStatus.fromMinutes(delayMinutes)

    fun minutesUntilDeparture(now: ZonedDateTime): Long =
        SystemCanaryClock.minutesUntil(estimatedDeparture, now)
}

/**
 * Primary departure domain model. Designed with modular optional attributes so future phases
 * (operator alerts, accessibility, tariff zones, favorites) integrate without structural changes.
 */
data class Departure(
    val id: String,
    val stationId: String,
    val lineNumber: String,
    val lineColorHex: Long,
    val originStationName: String,
    val destination: String,
    val platform: String,
    val platformLabel: String,
    val scheduledDeparture: ZonedDateTime,
    val delayMinutes: Int,
    val travelDurationMinutes: Int,
    val tags: List<DepartureTag> = emptyList(),
    val operatorNote: String? = null,
    val lineType: LineType = LineType.INTERURBAN,
    val tariffZone: String? = null,
    val isWheelchairAccessible: Boolean = true,
    val isFavorite: Boolean = false,
    val hasAlert: Boolean = false,
    val isLastTripOfDay: Boolean = false,
    val isLiveTracked: Boolean = false,
    val stops: List<RouteStop>,
    val upcomingTrips: List<UpcomingTrip>
) {
    val estimatedDeparture: ZonedDateTime
        get() = scheduledDeparture.plusMinutes(delayMinutes.coerceAtLeast(0).toLong())

    val delayStatus: DelayStatus
        get() = DelayStatus.fromMinutes(delayMinutes)

    fun minutesUntilDeparture(now: ZonedDateTime): Long =
        SystemCanaryClock.minutesUntil(estimatedDeparture, now)
}
