package cz.tenerife.doprava

import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.core.model.StopRole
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
import cz.tenerife.doprava.data.repository.GtfsDepartureRepository
import cz.tenerife.doprava.domain.station.DefaultStationRegistry
import cz.tenerife.doprava.domain.station.StationRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class GtfsDepartureRepositoryTest {

    @Test
    fun resolvesParentChildStopsPostMidnightTripsAndDetailTimeline() = runTest {
        val now = ZonedDateTime.of(
            2026, 12, 9, 0, 10, 0, 0,
            SystemCanaryClock.CANARY_ZONE_ID
        )
        val clock = object : CanaryClock {
            override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
            override fun now(): ZonedDateTime = now
        }
        val fakeDao = FakeGtfsDao(now)
        val registry = DefaultStationRegistry()
        val repository = GtfsDepartureRepository(fakeDao, registry, clock)

        val departures = repository.observeDepartures(DefaultStationRegistry.SANTA_CRUZ_ID).first()
        assertEquals(2, departures.size)
        assertEquals("014", departures[0].lineNumber)
        assertEquals("Dársena 2", departures[0].platformLabel)
        assertEquals(0, departures[0].scheduledDeparture.hour)
        assertEquals(15, departures[0].scheduledDeparture.minute)

        val detail = repository.getDepartureById(DefaultStationRegistry.SANTA_CRUZ_ID, departures[0].id)
        assertNotNull(detail)
        assertEquals(3, detail!!.stops.size)
        assertEquals(StopRole.PRECEDING, detail.stops[0].role)
        assertEquals(StopRole.ORIGIN, detail.stops[1].role)
        assertEquals(StopRole.DESTINATION, detail.stops[2].role)
        assertEquals(30, detail.travelDurationMinutes)
        assertEquals(1, detail.upcomingTrips.size)
        assertEquals("Zítra", detail.upcomingTrips.first().dayNote)
        assertTrue(detail.isLastTripOfDay)
    }

    @Test
    fun filtersOppositeDirectionByHeadsignAndCalculatesOvernightDuration() = runTest {
        val now = ZonedDateTime.of(
            2026, 12, 8, 23, 30, 0, 0,
            SystemCanaryClock.CANARY_ZONE_ID
        )
        val clock = object : CanaryClock {
            override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
            override fun now(): ZonedDateTime = now
        }
        val fakeDao = FakeGtfsDao(now, includeLateEveningTrips = true)
        val registry = DefaultStationRegistry()
        val repository = GtfsDepartureRepository(fakeDao, registry, clock)

        val departures = repository.observeDepartures(DefaultStationRegistry.SANTA_CRUZ_ID).first()
        val lateOutbound = departures.first { it.id.contains("T_LATE_OUT") }
        val detail = repository.getDepartureById(DefaultStationRegistry.SANTA_CRUZ_ID, lateOutbound.id)!!

        // 23:45:00 -> 24:20:00 (00:20 next day) = 35 minutes
        assertEquals(35, detail.travelDurationMinutes)
        assertEquals(0, detail.stops.last().scheduledTime.hour)
        assertEquals(20, detail.stops.last().scheduledTime.minute)

        // Opposite direction trip ("Santa Cruz") must be excluded from upcoming trips
        assertTrue(detail.upcomingTrips.none { it.tripId.contains("T_REVERSE") })
        assertTrue(detail.isLastTripOfDay)
        assertEquals("Zítra", detail.upcomingTrips.first().dayNote)
    }

    @Test
    fun fallsBackToFullLastStopNameWhenTripHeadsignIsTruncatedWithEllipsis() = runTest {
        val now = ZonedDateTime.of(
            2026, 12, 9, 0, 10, 0, 0,
            SystemCanaryClock.CANARY_ZONE_ID
        )
        val clock = object : CanaryClock {
            override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
            override fun now(): ZonedDateTime = now
        }
        val fakeDao = FakeGtfsDao(now, headsignOverride = "INTERCAMBIAD...")
        val repository = GtfsDepartureRepository(fakeDao, DefaultStationRegistry(), clock)

        val departures = repository.observeDepartures(DefaultStationRegistry.SANTA_CRUZ_ID).first()
        assertEquals("INTERCAMBIADOR LA LAGUNA", departures.first().destination)
    }

    @Test
    fun customStationWithSingleStopIdResolvesOppositeDirectionSiblingWithin500Meters() = runTest {
        val now = ZonedDateTime.of(
            2026, 12, 8, 12, 0, 0, 0,
            SystemCanaryClock.CANARY_ZONE_ID
        )
        val clock = object : CanaryClock {
            override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
            override fun now(): ZonedDateTime = now
        }
        val customSanAndres = StationConfig(
            id = "custom_1590",
            city = "Vlastní zastávka",
            stationName = "SAN ANDRES",
            titsaStopIds = listOf("1590"),
            isCustom = true
        )
        val customRegistry = object : StationRegistry {
            override fun getStations(): List<StationConfig> = listOf(customSanAndres)
            override fun getDefaultStation(): StationConfig = customSanAndres
            override fun getStationById(stationId: String): StationConfig? =
                if (stationId == customSanAndres.id) customSanAndres else null
        }

        val fakeDao = FakeGtfsDao(now, includeBidirectionalSanAndres = true)
        val repository = GtfsDepartureRepository(fakeDao, customRegistry, clock)

        val departures = repository.observeDepartures(customSanAndres.id).first()
        val destinations = departures.map { it.destination }.toSet()
        assertEquals(setOf("INTERCAMBIADOR STA.CRUZ", "TAGANANA"), destinations)
        assertTrue(departures.none { it.tripIdOrNull().contains("FAR") })

        val liveCodes = repository.resolveLiveStopCodes(customSanAndres)
        assertTrue("1590" in liveCodes)
        assertTrue("9328" in liveCodes)
        assertTrue("9999" !in liveCodes)
    }

    private fun cz.tenerife.doprava.core.model.Departure.tripIdOrNull(): String = id

    private class FakeGtfsDao(
        now: ZonedDateTime,
        includeLateEveningTrips: Boolean = false,
        headsignOverride: String? = null,
        includeBidirectionalSanAndres: Boolean = false
    ) : GtfsDao {
        private val metadataFlow = MutableStateFlow<GtfsMetadataEntity?>(
            GtfsMetadataEntity(
                lastUpdatedEpochMillis = now.toInstant().toEpochMilli(),
                sourceUrl = "https://www.titsa.com/Google_transit.zip",
                stopsCount = 4,
                routesCount = 1,
                tripsCount = 4,
                stopTimesCount = 10
            )
        )

        private val stops = buildList {
            add(GtfsStopEntity("9180", "9180", "DEPOT SUR", null, null, 0, null, null))
            add(GtfsStopEntity("9181", "9181", "INTERCAMBIADOR STA. CRUZ", null, null, 1, null, null))
            add(GtfsStopEntity("9181_D2", "9181", "INTERCAMBIADOR STA. CRUZ (D2)", null, null, 0, "9181", "2"))
            add(GtfsStopEntity("2625", "2625", "INTERCAMBIADOR LA LAGUNA", null, null, 0, null, "1"))
            if (includeBidirectionalSanAndres) {
                add(GtfsStopEntity("1590", "1590", "SAN ANDRES", 28.5048, -16.1932, 0, null, null))
                add(GtfsStopEntity("9328", "9328", "SAN ANDRÉS", 28.5056, -16.1924, 0, null, null))
                add(GtfsStopEntity("9999", "9999", "SAN ANDRES", 28.3500, -16.3600, 0, null, null))
            }
        }

        private val calendarDates = listOf(
            GtfsCalendarDateEntity("SVC_DEC08", "20261208", 1),
            GtfsCalendarDateEntity("SVC_DEC09", "20261209", 1)
        )

        private val rows = buildList {
            if (includeBidirectionalSanAndres) {
                add(
                    RawGtfsDepartureRow(
                        tripId = "T_SA_SC",
                        routeId = "R_946",
                        routeShortName = "946",
                        routeLongName = "Santa Cruz - Almáciga",
                        routeType = 3,
                        routeColor = null,
                        serviceId = "SVC_DEC08",
                        tripHeadsign = "INTERCAMBIADOR STA.CRUZ",
                        directionId = 0,
                        stopId = "1590",
                        stopCode = "1590",
                        stopName = "SAN ANDRES",
                        platformCode = null,
                        stopSequence = 10,
                        departureTime = "13:05:00",
                        departureSeconds = 13 * 3600 + 5 * 60,
                        lastStopName = "INTERCAMBIADOR STA.CRUZ",
                        lastStopDepartureSeconds = 13 * 3600 + 25 * 60
                    )
                )
                add(
                    RawGtfsDepartureRow(
                        tripId = "T_SA_TAG",
                        routeId = "R_946",
                        routeShortName = "946",
                        routeLongName = "Santa Cruz - Almáciga",
                        routeType = 3,
                        routeColor = null,
                        serviceId = "SVC_DEC08",
                        tripHeadsign = "TAGANANA",
                        directionId = 1,
                        stopId = "9328",
                        stopCode = "9328",
                        stopName = "SAN ANDRÉS",
                        platformCode = null,
                        stopSequence = 5,
                        departureTime = "13:20:00",
                        departureSeconds = 13 * 3600 + 20 * 60,
                        lastStopName = "TAGANANA",
                        lastStopDepartureSeconds = 13 * 3600 + 50 * 60
                    )
                )
                add(
                    RawGtfsDepartureRow(
                        tripId = "T_SA_FAR",
                        routeId = "R_999",
                        routeShortName = "999",
                        routeLongName = "Far Town",
                        routeType = 3,
                        routeColor = null,
                        serviceId = "SVC_DEC08",
                        tripHeadsign = "FAR AWAY",
                        directionId = 0,
                        stopId = "9999",
                        stopCode = "9999",
                        stopName = "SAN ANDRES",
                        platformCode = null,
                        stopSequence = 1,
                        departureTime = "13:25:00",
                        departureSeconds = 13 * 3600 + 25 * 60,
                        lastStopName = "FAR AWAY",
                        lastStopDepartureSeconds = 13 * 3600 + 45 * 60
                    )
                )
            }
            if (includeLateEveningTrips) {
                add(
                    RawGtfsDepartureRow(
                        tripId = "T_LATE_OUT",
                        routeId = "R_014",
                        routeShortName = "014",
                        routeLongName = "Santa Cruz - La Laguna",
                        routeType = 3,
                        routeColor = "16A34A",
                        serviceId = "SVC_DEC08",
                        tripHeadsign = "La Laguna",
                        directionId = null,
                        stopId = "9181_D2",
                        stopCode = "9181",
                        stopName = "INTERCAMBIADOR STA. CRUZ (D2)",
                        platformCode = "2",
                        stopSequence = 1,
                        departureTime = "23:45:00",
                        departureSeconds = 23 * 3600 + 45 * 60,
                        lastStopName = "INTERCAMBIADOR LA LAGUNA",
                        lastStopDepartureSeconds = 24 * 3600 + 20 * 60
                    )
                )
                add(
                    RawGtfsDepartureRow(
                        tripId = "T_REVERSE",
                        routeId = "R_014",
                        routeShortName = "014",
                        routeLongName = "Santa Cruz - La Laguna",
                        routeType = 3,
                        routeColor = "16A34A",
                        serviceId = "SVC_DEC08",
                        tripHeadsign = "Santa Cruz",
                        directionId = null,
                        stopId = "9181_D2",
                        stopCode = "9181",
                        stopName = "INTERCAMBIADOR STA. CRUZ (D2)",
                        platformCode = "2",
                        stopSequence = 1,
                        departureTime = "23:55:00",
                        departureSeconds = 23 * 3600 + 55 * 60,
                        lastStopName = "INTERCAMBIADOR STA. CRUZ",
                        lastStopDepartureSeconds = 23 * 3600 + 59 * 60
                    )
                )
            } else {
                add(
                    RawGtfsDepartureRow(
                        tripId = "T_NIGHT",
                        routeId = "R_014",
                        routeShortName = "014",
                        routeLongName = "Santa Cruz - La Laguna",
                        routeType = 3,
                        routeColor = "16A34A",
                        serviceId = "SVC_DEC08",
                        tripHeadsign = headsignOverride ?: "La Laguna",
                        directionId = 0,
                        stopId = "9181_D2",
                        stopCode = "9181",
                        stopName = "INTERCAMBIADOR STA. CRUZ (D2)",
                        platformCode = "2",
                        stopSequence = 2,
                        departureTime = "24:15:00",
                        departureSeconds = 24 * 3600 + 15 * 60,
                        lastStopName = "INTERCAMBIADOR LA LAGUNA",
                        lastStopDepartureSeconds = 24 * 3600 + 45 * 60
                    )
                )
            }
            add(
                RawGtfsDepartureRow(
                    tripId = "T_MORNING",
                    routeId = "R_014",
                    routeShortName = "014",
                    routeLongName = "Santa Cruz - La Laguna",
                    routeType = 3,
                    routeColor = "16A34A",
                    serviceId = "SVC_DEC09",
                    tripHeadsign = "La Laguna",
                    directionId = if (includeLateEveningTrips) null else 0,
                    stopId = "9181_D2",
                    stopCode = "9181",
                    stopName = "INTERCAMBIADOR STA. CRUZ (D2)",
                    platformCode = "2",
                    stopSequence = 2,
                    departureTime = "06:00:00",
                    departureSeconds = 6 * 3600,
                    lastStopName = "INTERCAMBIADOR LA LAGUNA",
                    lastStopDepartureSeconds = 6 * 3600 + 30 * 60
                )
            )
        }

        override fun observeMetadata(): Flow<GtfsMetadataEntity?> = metadataFlow
        override suspend fun getMetadata(): GtfsMetadataEntity? = metadataFlow.value
        override suspend fun upsertMetadata(metadata: GtfsMetadataEntity) { metadataFlow.value = metadata }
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

        override suspend fun findStopsByIdsOrCodesOrParent(keys: List<String>): List<GtfsStopEntity> =
            stops.filter { it.stopId in keys || it.stopCode in keys || it.parentStation in keys }

        override suspend fun findChildStopsByParents(parentIds: List<String>): List<GtfsStopEntity> =
            stops.filter { it.parentStation in parentIds }

        override suspend fun findStopsByNameKeyword(keyword: String): List<GtfsStopEntity> =
            stops.filter { it.stopName.contains(keyword, ignoreCase = true) }

        override suspend fun searchStops(query: String, limit: Int): List<GtfsStopEntity> =
            stops.filter {
                it.stopName.contains(query, ignoreCase = true) ||
                    it.stopId.contains(query, ignoreCase = true)
            }.take(limit)

        override suspend fun getAllStops(): List<GtfsStopEntity> = stops

        override suspend fun findStopsInBoundingBox(
            minLat: Double,
            maxLat: Double,
            minLon: Double,
            maxLon: Double
        ): List<GtfsStopEntity> = stops.filter { stop ->
            val lat = stop.stopLat ?: return@filter false
            val lon = stop.stopLon ?: return@filter false
            lat in minLat..maxLat && lon in minLon..maxLon
        }

        override suspend fun getCalendarsForDate(date: String): List<GtfsCalendarEntity> = emptyList()
        override suspend fun getBusRoutes(): List<GtfsRouteEntity> = emptyList()
        override suspend fun getLongestTripIdForRoute(routeId: String): String? = null

        override suspend fun getCalendarDatesForDate(date: String): List<GtfsCalendarDateEntity> =
            calendarDates.filter { it.date == date }

        override suspend fun getDeparturesForStopsAndServices(
            stopIds: List<String>,
            serviceIds: List<String>,
            minDepartureSeconds: Int,
            maxDepartureSeconds: Int,
            limit: Int
        ): List<RawGtfsDepartureRow> = rows.filter {
            it.stopId in stopIds &&
                it.serviceId in serviceIds &&
                it.departureSeconds in minDepartureSeconds..maxDepartureSeconds
        }.take(limit)

        override suspend fun getDeparturesForRouteAndDirection(
            stopIds: List<String>,
            routeId: String,
            directionId: Int?,
            tripHeadsign: String?,
            serviceIds: List<String>,
            minDepartureSeconds: Int,
            limit: Int
        ): List<RawGtfsDepartureRow> = rows.filter {
            it.stopId in stopIds &&
                it.routeId == routeId &&
                (
                    (directionId != null && it.directionId == directionId) ||
                        (directionId == null && tripHeadsign != null && it.tripHeadsign.equals(tripHeadsign, ignoreCase = true)) ||
                        (directionId == null && tripHeadsign == null)
                    ) &&
                it.serviceId in serviceIds &&
                it.departureSeconds >= minDepartureSeconds
        }.take(limit)

        override suspend fun getTripDepartureRow(tripId: String, stopSequence: Int): RawGtfsDepartureRow? =
            rows.firstOrNull { it.tripId == tripId && it.stopSequence == stopSequence }

        override suspend fun getTripStopsFromSequence(tripId: String, fromStopSequence: Int): List<RawTripStopRow> =
            getFullTripStops(tripId).filter { it.stopSequence >= fromStopSequence }

        override suspend fun getFullTripStops(tripId: String): List<RawTripStopRow> {
            val baseRow = rows.firstOrNull { it.tripId == tripId } ?: return emptyList()
            val endSeconds = baseRow.lastStopDepartureSeconds ?: baseRow.departureSeconds
            return if (baseRow.stopSequence == 2) {
                listOf(
                    RawTripStopRow(
                        stopId = "9180",
                        stopCode = "9180",
                        stopName = "DEPOT SUR",
                        platformCode = null,
                        stopSequence = 1,
                        arrivalTime = "00:05:00",
                        departureTime = "00:05:00",
                        arrivalSeconds = baseRow.departureSeconds - 600,
                        departureSeconds = baseRow.departureSeconds - 600
                    ),
                    RawTripStopRow(
                        stopId = baseRow.stopId,
                        stopCode = baseRow.stopCode,
                        stopName = baseRow.stopName,
                        platformCode = baseRow.platformCode,
                        stopSequence = 2,
                        arrivalTime = baseRow.departureTime,
                        departureTime = baseRow.departureTime,
                        arrivalSeconds = baseRow.departureSeconds,
                        departureSeconds = baseRow.departureSeconds
                    ),
                    RawTripStopRow(
                        stopId = "2625",
                        stopCode = "2625",
                        stopName = "INTERCAMBIADOR LA LAGUNA",
                        platformCode = "1",
                        stopSequence = 3,
                        arrivalTime = baseRow.departureTime,
                        departureTime = baseRow.departureTime,
                        arrivalSeconds = endSeconds,
                        departureSeconds = endSeconds
                    )
                )
            } else {
                listOf(
                    RawTripStopRow(
                        stopId = baseRow.stopId,
                        stopCode = baseRow.stopCode,
                        stopName = baseRow.stopName,
                        platformCode = baseRow.platformCode,
                        stopSequence = 1,
                        arrivalTime = baseRow.departureTime,
                        departureTime = baseRow.departureTime,
                        arrivalSeconds = baseRow.departureSeconds,
                        departureSeconds = baseRow.departureSeconds
                    ),
                    RawTripStopRow(
                        stopId = "2625",
                        stopCode = "2625",
                        stopName = "INTERCAMBIADOR LA LAGUNA",
                        platformCode = "1",
                        stopSequence = 2,
                        arrivalTime = baseRow.departureTime,
                        departureTime = baseRow.departureTime,
                        arrivalSeconds = endSeconds,
                        departureSeconds = endSeconds
                    )
                )
            }
        }

        override suspend fun getStopsWithCoordinates() = stops.filter { it.stopLat != null && it.stopLon != null }
        override suspend fun getDepartingBusRoutesForStops(stopIds: List<String>) =
            emptyList<cz.tenerife.doprava.data.local.gtfs.RawStopDepartingRouteRow>()
    }
}
