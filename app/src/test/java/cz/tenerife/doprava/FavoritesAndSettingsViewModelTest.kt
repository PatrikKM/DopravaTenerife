package cz.tenerife.doprava

import cz.tenerife.doprava.core.model.AppSettings
import cz.tenerife.doprava.core.model.LiveRefreshInterval
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.data.gtfs.GtfsSyncController
import cz.tenerife.doprava.data.gtfs.GtfsSyncState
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
import cz.tenerife.doprava.data.repository.MockDepartureRepository
import cz.tenerife.doprava.data.work.GtfsBackgroundScheduler
import cz.tenerife.doprava.domain.repository.UserPreferencesRepository
import cz.tenerife.doprava.domain.station.DefaultStationRegistry
import cz.tenerife.doprava.feature.board.DepartureBoardUiState
import cz.tenerife.doprava.feature.board.DepartureBoardViewModel
import cz.tenerife.doprava.feature.settings.SettingsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class FavoritesAndSettingsViewModelTest {

    private val fixedNow = ZonedDateTime.of(
        2026, 12, 8, 18, 0, 0, 0,
        SystemCanaryClock.CANARY_ZONE_ID
    )
    private val clock = object : CanaryClock {
        override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
        override fun now(): ZonedDateTime = fixedNow
    }

    @Test
    fun favoriteLineFilterHandlesEmptyAndCombinedSearch() = runTest(UnconfinedTestDispatcher()) {
        val prefs = FakeUserPreferencesRepository()
        val registry = DefaultStationRegistry()
        val repo = MockDepartureRepository(registry, clock)
        val viewModel = DepartureBoardViewModel(
            stationRegistry = registry,
            departureRepository = repo,
            canaryClock = clock,
            userPreferencesRepository = prefs,
            coroutineScopeOverride = backgroundScope,
            enableClockTicker = false
        )

        val collector = backgroundScope.launch { viewModel.uiState.collect {} }

        viewModel.onSelectStation(DefaultStationRegistry.SANTA_CRUZ_ID)

        // Enable "Jen oblíbené" while no lines are favorited -> isFavoritesFilterEmpty = true
        viewModel.onToggleFavoritesOnlyFilter()
        val emptyFavState = viewModel.uiState.value as DepartureBoardUiState.Success
        assertTrue(emptyFavState.isFavoritesFilterEmpty)
        assertTrue(emptyFavState.filteredDepartures.isEmpty())

        // Favorite line 014 and 110
        viewModel.onToggleFavoriteLine("014")
        viewModel.onToggleFavoriteLine("110")
        val twoFavs = viewModel.uiState.value as DepartureBoardUiState.Success
        assertFalse(twoFavs.isFavoritesFilterEmpty)
        assertEquals(setOf("014", "110"), twoFavs.filteredDepartures.map { it.lineNumber }.toSet())

        // Combine "Jen oblíbené" with text search "Costa" -> only 110 remains
        viewModel.onSearchQueryChange("Costa")
        val combined = viewModel.uiState.value as DepartureBoardUiState.Success
        assertEquals(listOf("110"), combined.filteredDepartures.map { it.lineNumber })

        // Disable filter -> search still filters all matching lines
        viewModel.onDisableFavoritesFilter()
        viewModel.onClearSearch()
        val full = viewModel.uiState.value as DepartureBoardUiState.Success
        assertEquals(6, full.filteredDepartures.size)
        assertTrue(full.filteredDepartures.first { it.lineNumber == "014" }.isFavorite)

        collector.cancel()
    }

    @Test
    fun settingsViewModelUpdatesWifiScheduleIntervalAndCustomStations() = runTest(UnconfinedTestDispatcher()) {
        val prefs = FakeUserPreferencesRepository()
        prefs.addCustomStation("4510", "4510", "Candelaria")
        var lastScheduledEnabled: Boolean? = null
        val scheduler = object : GtfsBackgroundScheduler {
            override fun syncSchedule(enabled: Boolean) {
                lastScheduledEnabled = enabled
            }
        }
        val syncController = object : GtfsSyncController {
            override val syncState: StateFlow<GtfsSyncState> = MutableStateFlow(GtfsSyncState.Idle)
            override suspend fun syncGtfs(): Result<Unit> = Result.success(Unit)
            override fun clearError() = Unit
        }

        val viewModel = SettingsViewModel(
            gtfsDao = StubMetadataDao(fixedNow),
            gtfsSyncController = syncController,
            userPreferencesRepository = prefs,
            gtfsBackgroundScheduler = scheduler,
            canaryClock = clock,
            coroutineScopeOverride = backgroundScope
        )
        val collector = backgroundScope.launch { viewModel.uiState.collect {} }

        assertTrue(viewModel.uiState.value.hasGtfsData)
        assertEquals(1200, viewModel.uiState.value.stopsCount)
        assertEquals(1, viewModel.uiState.value.customStations.size)

        viewModel.onToggleAutoGtfsWifiSync(false)
        assertEquals(false, lastScheduledEnabled)
        assertFalse(viewModel.uiState.value.autoGtfsWifiSyncEnabled)

        viewModel.onSelectLiveRefreshInterval(LiveRefreshInterval.SECONDS_30)
        assertEquals(LiveRefreshInterval.SECONDS_30, viewModel.uiState.value.liveRefreshInterval)

        viewModel.onRemoveCustomStation("custom_4510")
        assertTrue(viewModel.uiState.value.customStations.isEmpty())

        collector.cancel()
    }

    private class FakeUserPreferencesRepository : UserPreferencesRepository {
        private val state = MutableStateFlow(AppSettings())
        override val settingsFlow: Flow<AppSettings> = state

        override suspend fun setSelectedStationId(stationId: String) {
            state.value = state.value.copy(selectedStationId = stationId)
        }

        override suspend fun toggleFavoriteLine(lineNumber: String) {
            val key = AppSettings.normalizeLineKey(lineNumber)
            val next = state.value.favoriteLines.toMutableSet()
            if (!next.add(key)) next.remove(key)
            state.value = state.value.copy(favoriteLines = next)
        }

        override suspend fun setAutoGtfsWifiSyncEnabled(enabled: Boolean) {
            state.value = state.value.copy(autoGtfsWifiSyncEnabled = enabled)
        }

        override suspend fun setLiveRefreshInterval(interval: LiveRefreshInterval) {
            state.value = state.value.copy(liveRefreshInterval = interval)
        }

        override suspend fun setAppLanguage(language: cz.tenerife.doprava.core.i18n.AppLanguage) {
            state.value = state.value.copy(language = language)
        }

        override suspend fun setWalkingMapApp(app: cz.tenerife.doprava.core.model.WalkingMapApp) {
            state.value = state.value.copy(walkingMapApp = app)
        }

        override suspend fun addCustomStation(
            stopId: String,
            stopCode: String?,
            stopName: String,
            extraStopIds: List<String>
        ): StationConfig {
            val station = StationConfig(
                id = "custom_$stopId",
                city = "Vlastní zastávka",
                stationName = stopName,
                titsaStopIds = (listOfNotNull(stopId, stopCode) + extraStopIds).distinct(),
                isCustom = true
            )
            state.value = state.value.copy(customStations = state.value.customStations + station)
            return station
        }

        override suspend fun removeCustomStation(stationId: String) {
            state.value = state.value.copy(
                customStations = state.value.customStations.filterNot { it.id == stationId }
            )
        }
    }

    private class StubMetadataDao(now: ZonedDateTime) : GtfsDao {
        private val metadata = MutableStateFlow<GtfsMetadataEntity?>(
            GtfsMetadataEntity(
                lastUpdatedEpochMillis = now.toInstant().toEpochMilli(),
                sourceUrl = "https://www.titsa.com/Google_transit.zip",
                stopsCount = 1200,
                routesCount = 140,
                tripsCount = 4500,
                stopTimesCount = 85000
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
        override suspend fun findStopsByIdsOrCodesOrParent(keys: List<String>) = emptyList<GtfsStopEntity>()
        override suspend fun findChildStopsByParents(parentIds: List<String>) = emptyList<GtfsStopEntity>()
        override suspend fun findStopsByNameKeyword(keyword: String) = emptyList<GtfsStopEntity>()
        override suspend fun searchStops(query: String, limit: Int) = emptyList<GtfsStopEntity>()
        override suspend fun getAllStops() = emptyList<GtfsStopEntity>()
        override suspend fun findStopsInBoundingBox(
            minLat: Double,
            maxLat: Double,
            minLon: Double,
            maxLon: Double
        ) = emptyList<GtfsStopEntity>()
        override suspend fun getCalendarsForDate(date: String) = emptyList<GtfsCalendarEntity>()
        override suspend fun getBusRoutes() = emptyList<GtfsRouteEntity>()
        override suspend fun getLongestTripIdForRoute(routeId: String): String? = null
        override suspend fun getCalendarDatesForDate(date: String) = emptyList<GtfsCalendarDateEntity>()
        override suspend fun getDeparturesForStopsAndServices(
            stopIds: List<String>,
            serviceIds: List<String>,
            minDepartureSeconds: Int,
            maxDepartureSeconds: Int,
            limit: Int
        ) = emptyList<RawGtfsDepartureRow>()

        override suspend fun getDeparturesForRouteAndDirection(
            stopIds: List<String>,
            routeId: String,
            directionId: Int?,
            tripHeadsign: String?,
            serviceIds: List<String>,
            minDepartureSeconds: Int,
            limit: Int
        ) = emptyList<RawGtfsDepartureRow>()

        override suspend fun getTripDepartureRow(tripId: String, stopSequence: Int): RawGtfsDepartureRow? = null
        override suspend fun getTripStopsFromSequence(tripId: String, fromStopSequence: Int) = emptyList<RawTripStopRow>()
        override suspend fun getFullTripStops(tripId: String) = emptyList<RawTripStopRow>()
        override suspend fun getStopsWithCoordinates() = emptyList<GtfsStopEntity>()
        override suspend fun getDepartingBusRoutesForStops(stopIds: List<String>) =
            emptyList<cz.tenerife.doprava.data.local.gtfs.RawStopDepartingRouteRow>()
    }
}
