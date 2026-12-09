package cz.tenerife.doprava.data.local.gtfs

import androidx.room.Dao
import androidx.room.Query

@Dao
interface RoutePlannerDao {

    @Query(
        """
        SELECT
            t.tripId AS tripId,
            r.routeId AS routeId,
            r.routeShortName AS routeShortName,
            r.routeLongName AS routeLongName,
            r.routeColor AS routeColor,
            t.serviceId AS serviceId,
            t.tripHeadsign AS tripHeadsign,
            t.directionId AS directionId,
            sb.stopId AS boardStopId,
            sb.stopCode AS boardStopCode,
            sb.stopName AS boardStopName,
            sb.platformCode AS boardPlatformCode,
            stBoard.stopSequence AS boardSequence,
            stBoard.departureSeconds AS boardDepartureSeconds,
            sa.stopId AS alightStopId,
            sa.stopCode AS alightStopCode,
            sa.stopName AS alightStopName,
            stAlight.stopSequence AS alightSequence,
            stAlight.arrivalSeconds AS alightArrivalSeconds
        FROM gtfs_stop_times stBoard
        INNER JOIN gtfs_stop_times stAlight
            ON stAlight.tripId = stBoard.tripId
           AND stAlight.stopSequence > stBoard.stopSequence
        INNER JOIN gtfs_trips t ON stBoard.tripId = t.tripId
        INNER JOIN gtfs_routes r ON t.routeId = r.routeId
        INNER JOIN gtfs_stops sb ON stBoard.stopId = sb.stopId
        INNER JOIN gtfs_stops sa ON stAlight.stopId = sa.stopId
        WHERE stBoard.stopId IN (:originStopIds)
          AND stAlight.stopId IN (:destinationStopIds)
          AND r.routeType = 3
          AND t.serviceId IN (:serviceIds)
          AND stBoard.departureSeconds BETWEEN :minDepartureSeconds AND :maxDepartureSeconds
          AND stBoard.pickupType != 1
          AND stAlight.dropOffType != 1
        ORDER BY stBoard.departureSeconds ASC, stAlight.arrivalSeconds ASC
        LIMIT :limit
        """
    )
    suspend fun findDirectTripLegs(
        originStopIds: List<String>,
        destinationStopIds: List<String>,
        serviceIds: List<String>,
        minDepartureSeconds: Int,
        maxDepartureSeconds: Int,
        limit: Int = 40
    ): List<RawDirectLegRow>

    @Query(
        """
        SELECT
            t.tripId AS tripId,
            r.routeId AS routeId,
            r.routeShortName AS routeShortName,
            r.routeLongName AS routeLongName,
            r.routeColor AS routeColor,
            t.serviceId AS serviceId,
            t.tripHeadsign AS tripHeadsign,
            t.directionId AS directionId,
            s.stopId AS stopId,
            s.stopCode AS stopCode,
            s.stopName AS stopName,
            s.platformCode AS platformCode,
            st.stopSequence AS stopSequence,
            st.arrivalSeconds AS arrivalSeconds,
            st.departureSeconds AS departureSeconds
        FROM gtfs_stop_times st
        INNER JOIN gtfs_trips t ON st.tripId = t.tripId
        INNER JOIN gtfs_routes r ON t.routeId = r.routeId
        INNER JOIN gtfs_stops s ON st.stopId = s.stopId
        WHERE st.stopId IN (:stopIds)
          AND r.routeType = 3
          AND t.serviceId IN (:serviceIds)
          AND st.departureSeconds BETWEEN :minDepartureSeconds AND :maxDepartureSeconds
          AND st.pickupType != 1
          AND EXISTS (
              SELECT 1 FROM gtfs_stop_times next_st
              WHERE next_st.tripId = st.tripId AND next_st.stopSequence > st.stopSequence
          )
        ORDER BY st.departureSeconds ASC
        LIMIT :limit
        """
    )
    suspend fun getDepartingTripCandidates(
        stopIds: List<String>,
        serviceIds: List<String>,
        minDepartureSeconds: Int,
        maxDepartureSeconds: Int,
        limit: Int = 180
    ): List<RawCandidateTripStopRow>

    @Query(
        """
        SELECT
            t.tripId AS tripId,
            r.routeId AS routeId,
            r.routeShortName AS routeShortName,
            r.routeLongName AS routeLongName,
            r.routeColor AS routeColor,
            t.serviceId AS serviceId,
            t.tripHeadsign AS tripHeadsign,
            t.directionId AS directionId,
            s.stopId AS stopId,
            s.stopCode AS stopCode,
            s.stopName AS stopName,
            s.platformCode AS platformCode,
            st.stopSequence AS stopSequence,
            st.arrivalSeconds AS arrivalSeconds,
            st.departureSeconds AS departureSeconds
        FROM gtfs_stop_times st
        INNER JOIN gtfs_trips t ON st.tripId = t.tripId
        INNER JOIN gtfs_routes r ON t.routeId = r.routeId
        INNER JOIN gtfs_stops s ON st.stopId = s.stopId
        WHERE st.stopId IN (:stopIds)
          AND r.routeType = 3
          AND t.serviceId IN (:serviceIds)
          AND st.departureSeconds BETWEEN :minDepartureSeconds AND :maxDepartureSeconds
          AND st.dropOffType != 1
          AND EXISTS (
              SELECT 1 FROM gtfs_stop_times prev_st
              WHERE prev_st.tripId = st.tripId AND prev_st.stopSequence < st.stopSequence
          )
        ORDER BY st.arrivalSeconds ASC
        LIMIT :limit
        """
    )
    suspend fun getArrivingTripCandidates(
        stopIds: List<String>,
        serviceIds: List<String>,
        minDepartureSeconds: Int,
        maxDepartureSeconds: Int,
        limit: Int = 220
    ): List<RawCandidateTripStopRow>

    @Query(
        """
        SELECT
            st.tripId AS tripId,
            st.stopId AS stopId,
            st.stopSequence AS stopSequence,
            st.arrivalSeconds AS arrivalSeconds,
            st.departureSeconds AS departureSeconds,
            st.pickupType AS pickupType,
            st.dropOffType AS dropOffType
        FROM gtfs_stop_times st
        WHERE st.tripId IN (:tripIds)
        ORDER BY st.tripId ASC, st.stopSequence ASC
        """
    )
    suspend fun getStopTimesForTrips(tripIds: List<String>): List<RawTripStopTimeRow>
}
