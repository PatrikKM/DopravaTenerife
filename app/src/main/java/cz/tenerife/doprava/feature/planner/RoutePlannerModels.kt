package cz.tenerife.doprava.feature.planner

import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.data.gtfs.GtfsTimeParser
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Origin or destination bus stop / interchange selected in the A -> B route planner.
 * Groups all physical stop IDs (opposite directions or interchange platforms) under one target.
 */
data class PlannerStopSelection(
    val key: String,
    val displayName: String,
    val subtitle: String,
    val stopIds: List<String>,
    val stopCodes: List<String>,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val stationId: String? = null
)

enum class ItineraryBadge {
    DIRECT,
    FASTEST,
    TOMORROW
}

enum class DepartureTimePreset(val code: String) {
    NOW("now"),
    PLUS_30M("plus_30m"),
    PLUS_60M("plus_60m"),
    TOMORROW_MORNING("tomorrow_08"),
    CUSTOM("custom");

    fun localizedLabel(lang: AppLanguage): String = when (this) {
        NOW -> tr(lang, "Nyní", "Now")
        PLUS_30M -> "+30 min"
        PLUS_60M -> "+1 h"
        TOMORROW_MORNING -> tr(lang, "Zítra 08:00", "Tomorrow 08:00")
        CUSTOM -> tr(lang, "Vlastní čas", "Custom time")
    }
}

data class CustomDepartureTime(
    val isTomorrow: Boolean = false,
    val hour: Int = 8,
    val minute: Int = 0
)

/**
 * One stop visited by a leg of a planned itinerary.
 */
data class PlannedLegStop(
    val stopId: String,
    val stopCode: String,
    val name: String,
    val time: ZonedDateTime,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isTransferHub: Boolean = false
)

/**
 * One continuous bus ride from [boardingStopName] to [alightingStopName].
 */
data class PlannedRouteLeg(
    val tripId: String,
    val serviceDate: LocalDate,
    val routeId: String,
    val lineNumber: String,
    val routeLongName: String,
    val routeColorHex: Long,
    val headsign: String,
    val boardingStopId: String,
    val boardingStopCode: String,
    val boardingStopName: String,
    val boardingSequence: Int,
    val boardingPlatform: String?,
    val departureTime: ZonedDateTime,
    val alightingStopId: String,
    val alightingStopCode: String,
    val alightingStopName: String,
    val alightingSequence: Int,
    val arrivalTime: ZonedDateTime,
    val durationMinutes: Int,
    val intermediateStopCount: Int,
    val stops: List<PlannedLegStop>
) {
    /**
     * Compatible with [cz.tenerife.doprava.data.repository.GtfsDepartureRepository.getDepartureById].
     */
    val departureId: String
        get() = "gtfs:${GtfsTimeParser.formatGtfsDate(serviceDate)}:$boardingSequence:$tripId"
}

/**
 * Transfer point connecting two consecutive [PlannedRouteLeg]s.
 */
data class PlannedTransfer(
    val arrivalStopId: String,
    val arrivalStopCode: String,
    val arrivalStopName: String,
    val arrivalLat: Double?,
    val arrivalLon: Double?,
    val departureStopId: String,
    val departureStopCode: String,
    val departureStopName: String,
    val departureLat: Double?,
    val departureLon: Double?,
    val departurePlatform: String?,
    val waitMinutes: Int,
    val walkDistanceMeters: Int,
    val isMajorHub: Boolean
) {
    val displayStopName: String
        get() = if (arrivalStopName.equals(departureStopName, ignoreCase = true)) {
            departureStopName
        } else {
            "$arrivalStopName -> $departureStopName"
        }

    val requiresWalk: Boolean
        get() = arrivalStopId != departureStopId && walkDistanceMeters > 20
}

/**
 * Complete planned A -> B bus journey with 0, 1, or 2 transfers.
 */
data class PlannedItinerary(
    val id: String,
    val legs: List<PlannedRouteLeg>,
    val transfers: List<PlannedTransfer>,
    val departureTime: ZonedDateTime,
    val arrivalTime: ZonedDateTime,
    val totalDurationMinutes: Int,
    val totalWaitMinutes: Int,
    val isNextDay: Boolean,
    val badges: List<ItineraryBadge>
) {
    val transferCount: Int
        get() = transfers.size

    val lineChainLabel: String
        get() = legs.joinToString(" -> ") { it.lineNumber }
}

data class RoutePlanResult(
    val itineraries: List<PlannedItinerary>,
    val searchedAt: ZonedDateTime,
    val hasGtfsData: Boolean
)
