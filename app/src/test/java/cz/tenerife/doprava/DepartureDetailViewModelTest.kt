package cz.tenerife.doprava

import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.model.Departure
import cz.tenerife.doprava.core.model.LineType
import cz.tenerife.doprava.core.model.RouteStop
import cz.tenerife.doprava.core.model.StopRole
import cz.tenerife.doprava.core.model.UpcomingTrip
import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.data.repository.MockDepartureRepository
import cz.tenerife.doprava.domain.repository.DepartureRepository
import cz.tenerife.doprava.domain.station.DefaultStationRegistry
import cz.tenerife.doprava.feature.detail.DepartureDetailUiState
import cz.tenerife.doprava.feature.detail.DepartureDetailViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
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
class DepartureDetailViewModelTest {

    private val fixedNow = ZonedDateTime.of(
        2026, 12, 8, 17, 30, 0, 0,
        SystemCanaryClock.CANARY_ZONE_ID
    )
    private val clock = object : CanaryClock {
        override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
        override fun now(): ZonedDateTime = fixedNow
    }

    @Test
    fun selectingUpcomingTripSwitchesTimelineAndAllowsReturningToOriginal() = runTest(UnconfinedTestDispatcher()) {
        val registry = DefaultStationRegistry()
        val repository = MockDepartureRepository(registry, clock)
        val viewModel = DepartureDetailViewModel(
            stationId = DefaultStationRegistry.SANTA_CRUZ_ID,
            departureId = "sc_014",
            stationRegistry = registry,
            departureRepository = repository,
            canaryClock = clock,
            coroutineScopeOverride = backgroundScope,
            enableClockTicker = false
        )

        advanceUntilIdle()
        val initialState = viewModel.uiState.value as DepartureDetailUiState.Success
        assertTrue(initialState.detail.isShowingOriginalTrip)
        assertEquals(5, initialState.detail.upcomingTrips.size)
        val targetUpcoming = initialState.detail.upcomingTrips[2]

        viewModel.onSelectUpcomingTrip(targetUpcoming.tripId)
        val switchedState = viewModel.uiState.value as DepartureDetailUiState.Success
        assertFalse(switchedState.detail.isShowingOriginalTrip)
        assertEquals(targetUpcoming.tripId, switchedState.detail.activeTripId)
        assertEquals(targetUpcoming.scheduledDeparture, switchedState.detail.activeScheduledDeparture)
        assertEquals(targetUpcoming.stops.first().scheduledTime, switchedState.detail.activeStops.first().scheduledTime)

        viewModel.onSelectOriginalTrip()
        val restoredState = viewModel.uiState.value as DepartureDetailUiState.Success
        assertTrue(restoredState.detail.isShowingOriginalTrip)
        assertEquals("sc_014", restoredState.detail.activeTripId)
    }

    @Test
    fun switchesToTomorrowUpcomingTripUpdatingHeaderAndHandlesMissingTrip() = runTest(UnconfinedTestDispatcher()) {
        val registry = DefaultStationRegistry()
        val tomorrowTime = fixedNow.plusDays(1).withHour(6).withMinute(15)
        val stubDeparture = Departure(
            id = "gtfs:20261208:1:T1",
            stationId = DefaultStationRegistry.SANTA_CRUZ_ID,
            lineNumber = "102",
            lineColorHex = 0xFF0D9488,
            originStationName = "Intercambiador Sta. Cruz",
            destination = "Puerto de la Cruz",
            platform = "14",
            platformLabel = "Dársena 14",
            scheduledDeparture = fixedNow.withHour(23).withMinute(40),
            delayMinutes = 0,
            travelDurationMinutes = 53,
            lineType = LineType.EXPRESS,
            isLastTripOfDay = true,
            stops = listOf(
                RouteStop("9181", "9181", "Intercambiador Sta. Cruz", fixedNow, role = StopRole.ORIGIN),
                RouteStop("4425", "4425", "Puerto de la Cruz", fixedNow.plusMinutes(53), role = StopRole.DESTINATION)
            ),
            upcomingTrips = listOf(
                UpcomingTrip(
                    tripId = "gtfs:20261209:1:T2",
                    scheduledDeparture = tomorrowTime,
                    delayMinutes = 0,
                    dayNote = "Zítra",
                    travelDurationMinutes = 48,
                    platformLabel = "Dársena 14",
                    destination = "Puerto de la Cruz (Directo)",
                    stops = listOf(
                        RouteStop("9181", "9181", "Intercambiador Sta. Cruz", tomorrowTime, role = StopRole.ORIGIN),
                        RouteStop("4425", "4425", "Puerto de la Cruz", tomorrowTime.plusMinutes(48), role = StopRole.DESTINATION)
                    )
                )
            )
        )

        val stubRepo = object : DepartureRepository {
            override val dataSourceMode: DataSourceMode = DataSourceMode.OFFLINE_GTFS
            override fun observeDepartures(stationId: String): Flow<List<Departure>> = flowOf(listOf(stubDeparture))
            override suspend fun refreshDepartures(stationId: String) = Unit
            override suspend fun getDepartureById(stationId: String, departureId: String): Departure? =
                if (departureId == stubDeparture.id) stubDeparture else null
        }

        val viewModel = DepartureDetailViewModel(
            stationId = DefaultStationRegistry.SANTA_CRUZ_ID,
            departureId = stubDeparture.id,
            stationRegistry = registry,
            departureRepository = stubRepo,
            canaryClock = clock,
            coroutineScopeOverride = backgroundScope,
            enableClockTicker = false
        )

        val state = viewModel.uiState.value as DepartureDetailUiState.Success
        assertTrue(state.detail.isLastTripOfDay)
        assertNull(state.detail.activeDayNote)
        assertEquals(53, state.detail.activeTravelDurationMinutes)

        viewModel.onSelectUpcomingTrip("gtfs:20261209:1:T2")
        val nextDayState = viewModel.uiState.value as DepartureDetailUiState.Success
        assertEquals("Zítra", nextDayState.detail.activeDayNote)
        assertEquals(48, nextDayState.detail.activeTravelDurationMinutes)
        assertEquals("Puerto de la Cruz (Directo)", nextDayState.detail.activeDestination)

        val missingVm = DepartureDetailViewModel(
            stationId = DefaultStationRegistry.SANTA_CRUZ_ID,
            departureId = "unknown_trip",
            stationRegistry = registry,
            departureRepository = stubRepo,
            canaryClock = clock,
            coroutineScopeOverride = backgroundScope,
            enableClockTicker = false
        )
        assertTrue(missingVm.uiState.value is DepartureDetailUiState.Empty)
    }
}
