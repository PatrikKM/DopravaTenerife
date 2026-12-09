package cz.tenerife.doprava.data.local.gtfs

/**
 * Direct A -> B trip leg projection returned by Room for a single GTFS trip
 * visiting an origin stop before a destination stop.
 */
data class RawDirectLegRow(
    val tripId: String,
    val routeId: String,
    val routeShortName: String,
    val routeLongName: String,
    val routeColor: String?,
    val serviceId: String,
    val tripHeadsign: String?,
    val directionId: Int?,
    val boardStopId: String,
    val boardStopCode: String?,
    val boardStopName: String,
    val boardPlatformCode: String?,
    val boardSequence: Int,
    val boardDepartureSeconds: Int,
    val alightStopId: String,
    val alightStopCode: String?,
    val alightStopName: String,
    val alightSequence: Int,
    val alightArrivalSeconds: Int
)

/**
 * Candidate boarding or alighting trip stop used to stitch multi-leg transfer journeys.
 */
data class RawCandidateTripStopRow(
    val tripId: String,
    val routeId: String,
    val routeShortName: String,
    val routeLongName: String,
    val routeColor: String?,
    val serviceId: String,
    val tripHeadsign: String?,
    val directionId: Int?,
    val stopId: String,
    val stopCode: String?,
    val stopName: String,
    val platformCode: String?,
    val stopSequence: Int,
    val arrivalSeconds: Int,
    val departureSeconds: Int
)

/**
 * Compact stop_time row fetched in batch for transfer intersection and bridge discovery.
 */
data class RawTripStopTimeRow(
    val tripId: String,
    val stopId: String,
    val stopSequence: Int,
    val arrivalSeconds: Int,
    val departureSeconds: Int,
    val pickupType: Int,
    val dropOffType: Int
)
