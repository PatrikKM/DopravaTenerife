package cz.tenerife.doprava.data.local.gtfs

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "gtfs_stops",
    indices = [
        Index(value = ["stopCode"]),
        Index(value = ["parentStation"]),
        Index(value = ["stopName"])
    ]
)
data class GtfsStopEntity(
    @PrimaryKey val stopId: String,
    val stopCode: String?,
    val stopName: String,
    val stopLat: Double?,
    val stopLon: Double?,
    val locationType: Int?,
    val parentStation: String?,
    val platformCode: String?
)

@Entity(
    tableName = "gtfs_routes",
    indices = [
        Index(value = ["routeShortName"])
    ]
)
data class GtfsRouteEntity(
    @PrimaryKey val routeId: String,
    val routeShortName: String,
    val routeLongName: String,
    val routeType: Int,
    val routeColor: String?,
    val routeTextColor: String?
)

@Entity(
    tableName = "gtfs_trips",
    indices = [
        Index(value = ["routeId"]),
        Index(value = ["serviceId"]),
        Index(value = ["routeId", "directionId"])
    ]
)
data class GtfsTripEntity(
    @PrimaryKey val tripId: String,
    val routeId: String,
    val serviceId: String,
    val tripHeadsign: String?,
    val directionId: Int?
)

@Entity(
    tableName = "gtfs_stop_times",
    primaryKeys = ["tripId", "stopSequence"],
    indices = [
        Index(value = ["departureTime"]),
        Index(value = ["stopId", "departureSeconds"])
    ]
)
data class GtfsStopTimeEntity(
    val tripId: String,
    val stopSequence: Int,
    val arrivalTime: String,
    val departureTime: String,
    val arrivalSeconds: Int,
    val departureSeconds: Int,
    val stopId: String,
    val pickupType: Int,
    val dropOffType: Int
)

@Entity(
    tableName = "gtfs_calendar",
    indices = [
        Index(value = ["startDate", "endDate"])
    ]
)
data class GtfsCalendarEntity(
    @PrimaryKey val serviceId: String,
    val monday: Boolean,
    val tuesday: Boolean,
    val wednesday: Boolean,
    val thursday: Boolean,
    val friday: Boolean,
    val saturday: Boolean,
    val sunday: Boolean,
    val startDate: String,
    val endDate: String
)

@Entity(
    tableName = "gtfs_calendar_dates",
    primaryKeys = ["serviceId", "date"],
    indices = [
        Index(value = ["date"]),
        Index(value = ["serviceId"])
    ]
)
data class GtfsCalendarDateEntity(
    val serviceId: String,
    val date: String,
    val exceptionType: Int
)

@Entity(tableName = "gtfs_metadata")
data class GtfsMetadataEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val lastUpdatedEpochMillis: Long,
    val sourceUrl: String,
    val stopsCount: Int,
    val routesCount: Int,
    val tripsCount: Int,
    val stopTimesCount: Int
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
