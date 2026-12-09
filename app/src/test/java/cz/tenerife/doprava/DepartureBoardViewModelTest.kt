package cz.tenerife.doprava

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
import cz.tenerife.doprava.data.repository.MockDepartureRepository
import cz.tenerife.doprava.domain.station.DefaultStationRegistry
import cz.tenerife.doprava.feature.board.DepartureBoardUiState
import cz.tenerife.doprava.feature.board.DepartureBoardViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class DepartureBoardViewModelTest {

    private val fixedNow = ZonedDateTime.of(
        2026, 12, 8, 17, 30, 0, 0,
        SystemCanaryClock.CANARY_ZONE_ID
    )
    private val clock = object : CanaryClock {
        override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
        override fun now(): ZonedDateTime = fixedNow
    }

    private fun createViewModel(testScope: TestScope): DepartureBoardViewModel {
        val registry = DefaultStationRegistry()
        val repository = MockDepartureRepository(registry, clock)
        return DepartureBoardViewModel(
            stationRegistry = registry,
            departureRepository = repository,
            canaryClock = clock,
            coroutineScopeOverride = testScope.backgroundScope,
            enableClockTicker = false
        )
    }

    @Test
    fun startsUnselectedAndBackButtonResetsSelectedStationAndFilters() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = createViewModel(this)
        val uiCollector = backgroundScope.launch { viewModel.uiState.collect {} }
        val chromeCollector = backgroundScope.launch { viewModel.chromeState.collect {} }
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value is DepartureBoardUiState.NoStationSelected)
        assertNull(viewModel.chromeState.value.selectedStation)

        viewModel.onSelectStation(DefaultStationRegistry.SANTA_CRUZ_ID)
        advanceUntilIdle()
        val loaded = viewModel.uiState.first { it is DepartureBoardUiState.Success } as DepartureBoardUiState.Success
        assertEquals(6, loaded.filteredDepartures.size)

        viewModel.onSearchQueryChange("110")
        viewModel.onToggleFavoritesOnlyFilter()
        advanceUntilIdle()
        assertEquals("110", viewModel.chromeState.value.searchQuery)
        assertTrue(viewModel.chromeState.value.onlyFavoritesFilter)

        viewModel.onBackToSearch()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value is DepartureBoardUiState.NoStationSelected)
        assertNull(viewModel.chromeState.value.selectedStation)
        assertEquals("", viewModel.chromeState.value.searchQuery)
        assertFalse(viewModel.chromeState.value.onlyFavoritesFilter)

        uiCollector.cancel()
        chromeCollector.cancel()
    }

    @Test
    fun filtersByLineNumberAndDestinationAndHandlesEmptySearch() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = createViewModel(this)
        val uiCollector = backgroundScope.launch { viewModel.uiState.collect {} }
        val chromeCollector = backgroundScope.launch { viewModel.chromeState.collect {} }
        advanceUntilIdle()

        viewModel.onSelectStation(DefaultStationRegistry.SANTA_CRUZ_ID)
        advanceUntilIdle()

        val initial = viewModel.uiState.first { it is DepartureBoardUiState.Success } as DepartureBoardUiState.Success
        assertEquals(6, initial.filteredDepartures.size)
        assertFalse(initial.isFilteredEmpty)

        viewModel.onSearchQueryChange("110")
        advanceUntilIdle()
        val byLine = viewModel.uiState.value as DepartureBoardUiState.Success
        assertEquals(1, byLine.filteredDepartures.size)
        assertEquals("110", byLine.filteredDepartures.first().lineNumber)

        viewModel.onSearchQueryChange("Teresitas")
        advanceUntilIdle()
        val byDestination = viewModel.uiState.value as DepartureBoardUiState.Success
        assertEquals(1, byDestination.filteredDepartures.size)
        assertEquals("910", byDestination.filteredDepartures.first().lineNumber)

        viewModel.onSearchQueryChange("neexistujici_cil_xyz")
        advanceUntilIdle()
        val noMatches = viewModel.uiState.value as DepartureBoardUiState.Success
        assertTrue(noMatches.isFilteredEmpty)
        assertTrue(noMatches.filteredDepartures.isEmpty())

        viewModel.onClearSearch()
        advanceUntilIdle()
        val cleared = viewModel.uiState.value as DepartureBoardUiState.Success
        assertEquals(6, cleared.filteredDepartures.size)

        uiCollector.cancel()
        chromeCollector.cancel()
    }

    @Test
    fun directStationSearchOpensBidirectionalGtfsStopDirectly() = runTest(UnconfinedTestDispatcher()) {
        val registry = DefaultStationRegistry()
        val dao = BidirectionalSanAndresDao(fixedNow)
        val repository = GtfsDepartureRepository(dao, registry, clock)
        val viewModel = DepartureBoardViewModel(
            stationRegistry = registry,
            departureRepository = repository,
            canaryClock = clock,
            gtfsDao = dao,
            coroutineScopeOverride = backgroundScope,
            enableClockTicker = false
        )
        val uiCollector = backgroundScope.launch { viewModel.uiState.collect {} }
        val chromeCollector = backgroundScope.launch { viewModel.chromeState.collect {} }
        advanceUntilIdle()

        viewModel.onStationSearchQueryChange("San Andres")
        val chromeWithResults = viewModel.chromeState.first { it.stationSearchResults.isNotEmpty() }
        assertEquals(1, chromeWithResults.stationSearchResults.size)

        viewModel.onSubmitStationSearch()
        val chromeWithStation = viewModel.chromeState.first { it.selectedStation != null }
        val selected = chromeWithStation.selectedStation
        assertEquals("SAN ANDRÉS", selected?.stationName)
        assertFalse(chromeWithStation.isSelectedStationSaved)

        val board = viewModel.uiState.first { it is DepartureBoardUiState.Success } as DepartureBoardUiState.Success
        assertEquals(
            setOf("INTERCAMBIADOR STA.CRUZ", "TAGANANA"),
            board.filteredDepartures.map { it.destination }.toSet()
        )

        uiCollector.cancel()
        chromeCollector.cancel()
    }

    @Test
    fun switchingToStationWithoutScheduleEmitsEmptyState() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = createViewModel(this)
        val uiCollector = backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onSelectStation(DefaultStationRegistry.LA_LAGUNA_ID)
        advanceUntilIdle()

        val emptyState = viewModel.uiState.value
        assertTrue(emptyState is DepartureBoardUiState.Empty)
        assertEquals(
            "Intercambiador La Laguna",
            (emptyState as DepartureBoardUiState.Empty).stationName
        )

        uiCollector.cancel()
    }

    private class BidirectionalSanAndresDao(now: ZonedDateTime) : GtfsDao {
        private val metadata = MutableStateFlow<GtfsMetadataEntity?>(
            GtfsMetadataEntity(
                lastUpdatedEpochMillis = now.toInstant().toEpochMilli(),
                sourceUrl = "https://www.titsa.com/Google_transit.zip",
                stopsCount = 2,
                routesCount = 1,
                tripsCount = 2,
                stopTimesCount = 4
            )
        )
        private val stops = listOf(
            GtfsStopEntity("1590", "1590", "SAN ANDRES", 28.5048, -16.1932, 0, null, null),
            GtfsStopEntity("9328", "9328", "SAN ANDRÉS", 28.5056, -16.1924, 0, null, null)
        )
        private val calDate = GtfsCalendarDateEntity("SVC", "20261208", 1)
        private val rows = listOf(
            RawGtfsDepartureRow(
                tripId = "T_SC",
                routeId = "R946",
                routeShortName = "946",
                routeLongName = "Santa Cruz - Almáciga",
                routeType = 3,
                routeColor = null,
                serviceId = "SVC",
                tripHeadsign = "INTERCAMBIADOR STA.CRUZ",
                directionId = 0,
                stopId = "1590",
                stopCode = "1590",
                stopName = "SAN ANDRES",
                platformCode = null,
                stopSequence = 10,
                departureTime = "18:00:00",
                departureSeconds = 18 * 3600,
                lastStopName = "INTERCAMBIADOR STA.CRUZ",
                lastStopDepartureSeconds = 18 * 3600 + 20 * 60
            ),
            RawGtfsDepartureRow(
                tripId = "T_TAG",
                routeId = "R946",
                routeShortName = "946",
                routeLongName = "Santa Cruz - Almáciga",
                routeType = 3,
                routeColor = null,
                serviceId = "SVC",
                tripHeadsign = "TAGANANA",
                directionId = 1,
                stopId = "9328",
                stopCode = "9328",
                stopName = "SAN ANDRÉS",
                platformCode = null,
                stopSequence = 5,
                departureTime = "18:10:00",
                departureSeconds = 18 * 3600 + 10 * 60,
                lastStopName = "TAGANANA",
                lastStopDepartureSeconds = 18 * 3600 + 40 * 60
            )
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
        override suspend fun findStopsByIdsOrCodesOrParent(keys: List<String>) =
            stops.filter { it.stopId in keys || it.stopCode in keys }
        override suspend fun findChildStopsByParents(parentIds: List<String>) = emptyList<GtfsStopEntity>()
        override suspend fun findStopsByNameKeyword(keyword: String) =
            stops.filter { it.stopName.contains(keyword, ignoreCase = true) }
        override suspend fun searchStops(query: String, limit: Int) = stops
        override suspend fun getAllStops(): List<GtfsStopEntity> = stops
        override suspend fun findStopsInBoundingBox(
            minLat: Double,
            maxLat: Double,
            minLon: Double,
            maxLon: Double
        ): List<GtfsStopEntity> = stops
        override suspend fun getBusRoutes() = emptyList<GtfsRouteEntity>()
        override suspend fun getLongestTripIdForRoute(routeId: String): String? = null
        override suspend fun getCalendarsForDate(date: String) = emptyList<GtfsCalendarEntity>()
        override suspend fun getCalendarDatesForDate(date: String) = listOf(calDate)
        override suspend fun getDeparturesForStopsAndServices(
            stopIds: List<String>,
            serviceIds: List<String>,
            minDepartureSeconds: Int,
            maxDepartureSeconds: Int,
            limit: Int
        ) = rows.filter { it.stopId in stopIds }
        override suspend fun getDeparturesForRouteAndDirection(
            stopIds: List<String>,
            routeId: String,
            directionId: Int?,
            tripHeadsign: String?,
            serviceIds: List<String>,
            minDepartureSeconds: Int,
            limit: Int
        ) = emptyList<RawGtfsDepartureRow>()
        override suspend fun getTripDepartureRow(tripId: String, stopSequence: Int) = rows.firstOrNull()
        override suspend fun getTripStopsFromSequence(tripId: String, fromStopSequence: Int) = emptyList<RawTripStopRow>()
        override suspend fun getFullTripStops(tripId: String) = emptyList<RawTripStopRow>()
        override suspend fun getStopsWithCoordinates() = stops.filter { it.stopLat != null && it.stopLon != null }
        override suspend fun getDepartingBusRoutesForStops(stopIds: List<String>) =
            emptyList<cz.tenerife.doprava.data.local.gtfs.RawStopDepartingRouteRow>()
    }
}
