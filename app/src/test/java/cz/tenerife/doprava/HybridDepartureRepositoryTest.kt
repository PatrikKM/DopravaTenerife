package cz.tenerife.doprava

import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.data.local.gtfs.GtfsCalendarDateEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsCalendarEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsDao
import cz.tenerife.doprava.data.local.gtfs.GtfsMetadataEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsRouteEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsStopEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsStopTimeEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsTripEntity
import cz.tenerife.doprava.data.local.gtfs.RawGtfsDepartureRow
import cz.tenerife.doprava.data.local.gtfs.RawTripStopRow
import cz.tenerife.doprava.data.remote.LiveDepartureEstimate
import cz.tenerife.doprava.data.remote.LiveStopSnapshot
import cz.tenerife.doprava.data.remote.TitsaLiveDataSource
import cz.tenerife.doprava.data.repository.GtfsDepartureRepository
import cz.tenerife.doprava.data.repository.HybridDepartureRepository
import cz.tenerife.doprava.domain.station.DefaultStationRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.ZoneId
import java.time.ZonedDateTime

class HybridDepartureRepositoryTest {

    @Test
    fun switchesBetweenLiveModeAndOfflineGtfsOnFailure() = runTest {
        val now = ZonedDateTime.of(
            2026, 12, 8, 17, 0, 0, 0,
            SystemCanaryClock.CANARY_ZONE_ID
        )
        val clock = object : CanaryClock {
            override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
            override fun now(): ZonedDateTime = now
        }
        val registry = DefaultStationRegistry()
        val gtfsRepo = GtfsDepartureRepository(MinimalFakeDao(now), registry, clock)

        var shouldFail = false
        val fakeLiveSource = object : TitsaLiveDataSource {
            override suspend fun fetchLiveDepartures(station: StationConfig): Result<LiveStopSnapshot> {
                return if (shouldFail) {
                    Result.failure(IOException("Offline"))
                } else {
                    Result.success(
                        LiveStopSnapshot(
                            stopId = "9181",
                            fetchedAt = now,
                            sourceUrl = "https://titsa.com/correspondencias.php?idc=9181",
                            estimates = listOf(
                                LiveDepartureEstimate("014", "LA LAGUNA", 14, false, "9181")
                            )
                        )
                    )
                }
            }
        }

        val hybrid = HybridDepartureRepository(gtfsRepo, fakeLiveSource, registry)
        assertEquals(DataSourceMode.OFFLINE_GTFS, hybrid.dataSourceMode)

        hybrid.refreshDepartures(DefaultStationRegistry.SANTA_CRUZ_ID)
        assertEquals(DataSourceMode.LIVE_TITSA, hybrid.observeDataSourceMode().first())
        val liveList = hybrid.observeDepartures(DefaultStationRegistry.SANTA_CRUZ_ID).first()
        assertTrue(liveList.first().isLiveTracked)
        assertEquals(4, liveList.first().delayMinutes)

        shouldFail = true
        hybrid.refreshDepartures(DefaultStationRegistry.SANTA_CRUZ_ID)
        assertEquals(DataSourceMode.OFFLINE_GTFS, hybrid.observeDataSourceMode().first())
        val offlineList = hybrid.observeDepartures(DefaultStationRegistry.SANTA_CRUZ_ID).first()
        assertFalse(offlineList.first().isLiveTracked)
        assertEquals(0, offlineList.first().delayMinutes)
    }

    private class MinimalFakeDao(now: ZonedDateTime) : GtfsDao {
        private val metadata = MutableStateFlow<GtfsMetadataEntity?>(
            GtfsMetadataEntity(
                lastUpdatedEpochMillis = now.toInstant().toEpochMilli(),
                sourceUrl = "https://www.titsa.com/Google_transit.zip",
                stopsCount = 1,
                routesCount = 1,
                tripsCount = 1,
                stopTimesCount = 2
            )
        )
        private val stop = GtfsStopEntity("9181", "9181", "INTERCAMBIADOR STA. CRUZ", null, null, 0, null, null)
        private val calDate = GtfsCalendarDateEntity("S1", "20261208", 1)
        private val row = RawGtfsDepartureRow(
            tripId = "T1",
            routeId = "R14",
            routeShortName = "014",
            routeLongName = "Santa Cruz - La Laguna",
            routeType = 3,
            routeColor = "16A34A",
            serviceId = "S1",
            tripHeadsign = "La Laguna",
            directionId = 0,
            stopId = "9181",
            stopCode = "9181",
            stopName = "INTERCAMBIADOR STA. CRUZ",
            platformCode = null,
            stopSequence = 1,
            departureTime = "17:10:00",
            departureSeconds = 17 * 3600 + 10 * 60,
            lastStopName = "La Laguna",
            lastStopDepartureSeconds = 17 * 3600 + 40 * 60
        )

        override fun observeMetadata(): Flow<GtfsMetadataEntity?> = metadata
        override suspend fun getMetadata(): GtfsMetadataEntity? = metadata.value
        override suspend fun upsertMetadata(metadata: GtfsMetadataEntity) { this.metadata.value = metadata }
        override suspend fun insertStops(items: List<GtfsStopEntity>) = Unit
        override suspend fun insertRoutes(items: List<GtfsRouteEntity>) = Unit
        override suspend fun insertTrips(items: List<GtfsTripEntity>) = Unit
        override suspend fun insertStopTimes(items: List<GtfsStopTimeEntity>) = Unit
        override suspend fun insertCalendars(items: List<GtfsCalendarEntity>) = Unit
        override suspend fun insertCalendarDates(items: List<GtfsCalendarDateEntity>) = Unit
        override suspend fun clearStops() = Unit
        override suspend fun clearRoutes() = Unit
        override suspend fun clearTrips() = Unit
        override suspend fun clearStopTimes() = Unit
        override suspend fun clearCalendars() = Unit
        override suspend fun clearCalendarDates() = Unit
        override suspend fun findStopsByIdsOrCodesOrParent(keys: List<String>) = listOf(stop)
        override suspend fun findChildStopsByParents(parentIds: List<String>) = emptyList<GtfsStopEntity>()
        override suspend fun findStopsByNameKeyword(keyword: String) = listOf(stop)
        override suspend fun searchStops(query: String, limit: Int) = listOf(stop)
        override suspend fun getAllStops() = listOf(stop)
        override suspend fun findStopsInBoundingBox(
            minLat: Double,
            maxLat: Double,
            minLon: Double,
            maxLon: Double
        ) = listOf(stop)
        override suspend fun getCalendarsForDate(date: String) = emptyList<GtfsCalendarEntity>()
        override suspend fun getBusRoutes() = emptyList<GtfsRouteEntity>()
        override suspend fun getLongestTripIdForRoute(routeId: String): String? = null
        override suspend fun getCalendarDatesForDate(date: String) = listOf(calDate)
        override suspend fun getDeparturesForStopsAndServices(
            stopIds: List<String>,
            serviceIds: List<String>,
            minDepartureSeconds: Int,
            maxDepartureSeconds: Int,
            limit: Int
        ) = listOf(row)

        override suspend fun getDeparturesForRouteAndDirection(
            stopIds: List<String>,
            routeId: String,
            directionId: Int?,
            tripHeadsign: String?,
            serviceIds: List<String>,
            minDepartureSeconds: Int,
            limit: Int
        ) = emptyList<RawGtfsDepartureRow>()

        override suspend fun getTripDepartureRow(tripId: String, stopSequence: Int) = row
        override suspend fun getTripStopsFromSequence(tripId: String, fromStopSequence: Int) = emptyList<RawTripStopRow>()
        override suspend fun getFullTripStops(tripId: String) = emptyList<RawTripStopRow>()
        override suspend fun getStopsWithCoordinates() = emptyList<GtfsStopEntity>()
        override suspend fun getDepartingBusRoutesForStops(stopIds: List<String>) =
            emptyList<cz.tenerife.doprava.data.local.gtfs.RawStopDepartingRouteRow>()
    }
}
