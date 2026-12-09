package cz.tenerife.doprava.data.local.gtfs

/**
 * Joined projection used to map GTFS timetable rows into departure board items.
 */
data class RawGtfsDepartureRow(
    val tripId: String,
    val routeId: String,
    val routeShortName: String,
    val routeLongName: String,
    val routeType: Int,
    val routeColor: String?,
    val serviceId: String,
    val tripHeadsign: String?,
    val directionId: Int?,
    val stopId: String,
    val stopCode: String?,
    val stopName: String,
    val platformCode: String?,
    val stopSequence: Int,
    val departureTime: String,
    val departureSeconds: Int,
    val lastStopName: String?,
    val lastStopDepartureSeconds: Int?
)

/**
 * Joined projection for every stop along a GTFS trip's route timeline.
 */
data class RawTripStopRow(
    val stopId: String,
    val stopCode: String?,
    val stopName: String,
    val platformCode: String?,
    val stopSequence: Int,
    val arrivalTime: String,
    val departureTime: String,
    val arrivalSeconds: Int,
    val departureSeconds: Int,
    val stopLat: Double? = null,
    val stopLon: Double? = null
)
