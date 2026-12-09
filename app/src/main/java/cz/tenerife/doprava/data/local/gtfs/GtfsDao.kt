package cz.tenerife.doprava.data.local.gtfs

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GtfsDao {

    @Query("SELECT * FROM gtfs_metadata WHERE id = ${GtfsMetadataEntity.SINGLETON_ID} LIMIT 1")
    fun observeMetadata(): Flow<GtfsMetadataEntity?>

    @Query("SELECT * FROM gtfs_metadata WHERE id = ${GtfsMetadataEntity.SINGLETON_ID} LIMIT 1")
    suspend fun getMetadata(): GtfsMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetadata(metadata: GtfsMetadataEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStops(items: List<GtfsStopEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutes(items: List<GtfsRouteEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrips(items: List<GtfsTripEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStopTimes(items: List<GtfsStopTimeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCalendars(items: List<GtfsCalendarEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCalendarDates(items: List<GtfsCalendarDateEntity>)

    @Query("DELETE FROM gtfs_stops")
    suspend fun clearStops()

    @Query("DELETE FROM gtfs_routes")
    suspend fun clearRoutes()

    @Query("DELETE FROM gtfs_trips")
    suspend fun clearTrips()

    @Query("DELETE FROM gtfs_stop_times")
    suspend fun clearStopTimes()

    @Query("DELETE FROM gtfs_calendar")
    suspend fun clearCalendars()

    @Query("DELETE FROM gtfs_calendar_dates")
    suspend fun clearCalendarDates()

    @Query(
        """
        SELECT * FROM gtfs_stops
        WHERE stopId IN (:keys) OR stopCode IN (:keys) OR parentStation IN (:keys)
        """
    )
    suspend fun findStopsByIdsOrCodesOrParent(keys: List<String>): List<GtfsStopEntity>

    @Query("SELECT * FROM gtfs_stops WHERE parentStation IN (:parentIds)")
    suspend fun findChildStopsByParents(parentIds: List<String>): List<GtfsStopEntity>

    @Query("SELECT * FROM gtfs_stops WHERE UPPER(stopName) LIKE '%' || UPPER(:keyword) || '%'")
    suspend fun findStopsByNameKeyword(keyword: String): List<GtfsStopEntity>

    @Query(
        """
        SELECT * FROM gtfs_stops
        WHERE UPPER(stopName) LIKE '%' || UPPER(:query) || '%'
           OR UPPER(stopId) LIKE '%' || UPPER(:query) || '%'
           OR UPPER(COALESCE(stopCode, '')) LIKE '%' || UPPER(:query) || '%'
        ORDER BY
            CASE
                WHEN UPPER(stopId) = UPPER(:query) OR UPPER(COALESCE(stopCode, '')) = UPPER(:query) THEN 0
                WHEN UPPER(stopName) LIKE UPPER(:query) || '%' THEN 1
                ELSE 2
            END,
            stopName ASC
        LIMIT :limit
        """
    )
    suspend fun searchStops(query: String, limit: Int = 40): List<GtfsStopEntity>

    @Query("SELECT * FROM gtfs_stops ORDER BY stopName ASC")
    suspend fun getAllStops(): List<GtfsStopEntity>

    @Query("SELECT * FROM gtfs_stops WHERE stopLat IS NOT NULL AND stopLon IS NOT NULL")
    suspend fun getStopsWithCoordinates(): List<GtfsStopEntity>

    @Query(
        """
        SELECT * FROM gtfs_stops
        WHERE stopLat BETWEEN :minLat AND :maxLat
          AND stopLon BETWEEN :minLon AND :maxLon
        """
    )
    suspend fun findStopsInBoundingBox(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double
    ): List<GtfsStopEntity>

    @Query("SELECT * FROM gtfs_routes WHERE routeType = 3 ORDER BY routeShortName ASC")
    suspend fun getBusRoutes(): List<GtfsRouteEntity>

    @Query(
        """
        SELECT t.tripId
        FROM gtfs_trips t
        INNER JOIN gtfs_stop_times st ON t.tripId = st.tripId
        WHERE t.routeId = :routeId
        GROUP BY t.tripId
        ORDER BY COUNT(st.stopSequence) DESC
        LIMIT 1
        """
    )
    suspend fun getLongestTripIdForRoute(routeId: String): String?

    @Query("SELECT * FROM gtfs_calendar WHERE startDate <= :date AND endDate >= :date")
    suspend fun getCalendarsForDate(date: String): List<GtfsCalendarEntity>

    @Query("SELECT * FROM gtfs_calendar_dates WHERE date = :date")
    suspend fun getCalendarDatesForDate(date: String): List<GtfsCalendarDateEntity>

    @Query(
        """
        SELECT
            t.tripId AS tripId,
            r.routeId AS routeId,
            r.routeShortName AS routeShortName,
            r.routeLongName AS routeLongName,
            r.routeType AS routeType,
            r.routeColor AS routeColor,
            t.serviceId AS serviceId,
            t.tripHeadsign AS tripHeadsign,
            t.directionId AS directionId,
            s.stopId AS stopId,
            s.stopCode AS stopCode,
            s.stopName AS stopName,
            s.platformCode AS platformCode,
            st.stopSequence AS stopSequence,
            st.departureTime AS departureTime,
            st.departureSeconds AS departureSeconds,
            (
                SELECT s2.stopName
                FROM gtfs_stop_times st2
                INNER JOIN gtfs_stops s2 ON st2.stopId = s2.stopId
                WHERE st2.tripId = t.tripId
                ORDER BY st2.stopSequence DESC
                LIMIT 1
            ) AS lastStopName,
            (
                SELECT st2.departureSeconds
                FROM gtfs_stop_times st2
                WHERE st2.tripId = t.tripId
                ORDER BY st2.stopSequence DESC
                LIMIT 1
            ) AS lastStopDepartureSeconds
        FROM gtfs_stop_times st
        INNER JOIN gtfs_trips t ON st.tripId = t.tripId
        INNER JOIN gtfs_routes r ON t.routeId = r.routeId
        INNER JOIN gtfs_stops s ON st.stopId = s.stopId
        WHERE st.stopId IN (:stopIds)
          AND t.serviceId IN (:serviceIds)
          AND st.departureSeconds >= :minDepartureSeconds
          AND st.departureSeconds <= :maxDepartureSeconds
          AND st.pickupType != 1
          AND EXISTS (
              SELECT 1 FROM gtfs_stop_times next_st
              WHERE next_st.tripId = st.tripId AND next_st.stopSequence > st.stopSequence
          )
        ORDER BY st.departureSeconds ASC
        LIMIT :limit
        """
    )
    suspend fun getDeparturesForStopsAndServices(
        stopIds: List<String>,
        serviceIds: List<String>,
        minDepartureSeconds: Int,
        maxDepartureSeconds: Int,
        limit: Int
    ): List<RawGtfsDepartureRow>

    @Query(
        """
        SELECT
            t.tripId AS tripId,
            r.routeId AS routeId,
            r.routeShortName AS routeShortName,
            r.routeLongName AS routeLongName,
            r.routeType AS routeType,
            r.routeColor AS routeColor,
            t.serviceId AS serviceId,
            t.tripHeadsign AS tripHeadsign,
            t.directionId AS directionId,
            s.stopId AS stopId,
            s.stopCode AS stopCode,
            s.stopName AS stopName,
            s.platformCode AS platformCode,
            st.stopSequence AS stopSequence,
            st.departureTime AS departureTime,
            st.departureSeconds AS departureSeconds,
            (
                SELECT s2.stopName
                FROM gtfs_stop_times st2
                INNER JOIN gtfs_stops s2 ON st2.stopId = s2.stopId
                WHERE st2.tripId = t.tripId
                ORDER BY st2.stopSequence DESC
                LIMIT 1
            ) AS lastStopName,
            (
                SELECT st2.departureSeconds
                FROM gtfs_stop_times st2
                WHERE st2.tripId = t.tripId
                ORDER BY st2.stopSequence DESC
                LIMIT 1
            ) AS lastStopDepartureSeconds
        FROM gtfs_stop_times st
        INNER JOIN gtfs_trips t ON st.tripId = t.tripId
        INNER JOIN gtfs_routes r ON t.routeId = r.routeId
        INNER JOIN gtfs_stops s ON st.stopId = s.stopId
        WHERE st.stopId IN (:stopIds)
          AND t.routeId = :routeId
          AND (
              (:directionId IS NOT NULL AND t.directionId = :directionId)
              OR (:directionId IS NULL AND :tripHeadsign IS NOT NULL AND UPPER(TRIM(t.tripHeadsign)) = UPPER(TRIM(:tripHeadsign)))
              OR (:directionId IS NULL AND :tripHeadsign IS NULL)
          )
          AND t.serviceId IN (:serviceIds)
          AND st.departureSeconds >= :minDepartureSeconds
          AND st.pickupType != 1
          AND EXISTS (
              SELECT 1 FROM gtfs_stop_times next_st
              WHERE next_st.tripId = st.tripId AND next_st.stopSequence > st.stopSequence
          )
        ORDER BY st.departureSeconds ASC
        LIMIT :limit
        """
    )
    suspend fun getDeparturesForRouteAndDirection(
        stopIds: List<String>,
        routeId: String,
        directionId: Int?,
        tripHeadsign: String?,
        serviceIds: List<String>,
        minDepartureSeconds: Int,
        limit: Int
    ): List<RawGtfsDepartureRow>

    @Query(
        """
        SELECT
            t.tripId AS tripId,
            r.routeId AS routeId,
            r.routeShortName AS routeShortName,
            r.routeLongName AS routeLongName,
            r.routeType AS routeType,
            r.routeColor AS routeColor,
            t.serviceId AS serviceId,
            t.tripHeadsign AS tripHeadsign,
            t.directionId AS directionId,
            s.stopId AS stopId,
            s.stopCode AS stopCode,
            s.stopName AS stopName,
            s.platformCode AS platformCode,
            st.stopSequence AS stopSequence,
            st.departureTime AS departureTime,
            st.departureSeconds AS departureSeconds,
            (
                SELECT s2.stopName
                FROM gtfs_stop_times st2
                INNER JOIN gtfs_stops s2 ON st2.stopId = s2.stopId
                WHERE st2.tripId = t.tripId
                ORDER BY st2.stopSequence DESC
                LIMIT 1
            ) AS lastStopName,
            (
                SELECT st2.departureSeconds
                FROM gtfs_stop_times st2
                WHERE st2.tripId = t.tripId
                ORDER BY st2.stopSequence DESC
                LIMIT 1
            ) AS lastStopDepartureSeconds
        FROM gtfs_stop_times st
        INNER JOIN gtfs_trips t ON st.tripId = t.tripId
        INNER JOIN gtfs_routes r ON t.routeId = r.routeId
        INNER JOIN gtfs_stops s ON st.stopId = s.stopId
        WHERE st.tripId = :tripId
          AND st.stopSequence = :stopSequence
        LIMIT 1
        """
    )
    suspend fun getTripDepartureRow(tripId: String, stopSequence: Int): RawGtfsDepartureRow?

    @Query(
        """
        SELECT
            s.stopId AS stopId,
            s.stopCode AS stopCode,
            s.stopName AS stopName,
            s.platformCode AS platformCode,
            st.stopSequence AS stopSequence,
            st.arrivalTime AS arrivalTime,
            st.departureTime AS departureTime,
            st.arrivalSeconds AS arrivalSeconds,
            st.departureSeconds AS departureSeconds,
            s.stopLat AS stopLat,
            s.stopLon AS stopLon
        FROM gtfs_stop_times st
        INNER JOIN gtfs_stops s ON st.stopId = s.stopId
        WHERE st.tripId = :tripId
          AND st.stopSequence >= :fromStopSequence
        ORDER BY st.stopSequence ASC
        """
    )
    suspend fun getTripStopsFromSequence(tripId: String, fromStopSequence: Int): List<RawTripStopRow>

    @Query(
        """
        SELECT
            s.stopId AS stopId,
            s.stopCode AS stopCode,
            s.stopName AS stopName,
            s.platformCode AS platformCode,
            st.stopSequence AS stopSequence,
            st.arrivalTime AS arrivalTime,
            st.departureTime AS departureTime,
            st.arrivalSeconds AS arrivalSeconds,
            st.departureSeconds AS departureSeconds,
            s.stopLat AS stopLat,
            s.stopLon AS stopLon
        FROM gtfs_stop_times st
        INNER JOIN gtfs_stops s ON st.stopId = s.stopId
        WHERE st.tripId = :tripId
        ORDER BY st.stopSequence ASC
        """
    )
    suspend fun getFullTripStops(tripId: String): List<RawTripStopRow>

    @Query(
        """
        SELECT
            st.stopId AS stopId,
            t.routeId AS routeId,
            r.routeShortName AS routeShortName,
            r.routeLongName AS routeLongName,
            r.routeType AS routeType,
            r.routeColor AS routeColor,
            t.directionId AS directionId,
            t.tripHeadsign AS tripHeadsign,
            st.tripId AS tripId,
            st.stopSequence AS boardingSequence
        FROM gtfs_stop_times st
        INNER JOIN gtfs_trips t ON st.tripId = t.tripId
        INNER JOIN gtfs_routes r ON t.routeId = r.routeId
        WHERE st.stopId IN (:stopIds)
          AND r.routeType = 3
          AND st.pickupType != 1
          AND EXISTS (
              SELECT 1 FROM gtfs_stop_times next_st
              WHERE next_st.tripId = st.tripId AND next_st.stopSequence > st.stopSequence
          )
        GROUP BY st.stopId, t.routeId, COALESCE(t.directionId, -1), COALESCE(t.tripHeadsign, '')
        """
    )
    suspend fun getDepartingBusRoutesForStops(stopIds: List<String>): List<RawStopDepartingRouteRow>
}
