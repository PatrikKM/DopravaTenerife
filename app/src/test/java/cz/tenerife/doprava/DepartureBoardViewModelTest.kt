package cz.tenerife.doprava

import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.data.repository.MockDepartureRepository
import cz.tenerife.doprava.domain.station.DefaultStationRegistry
import cz.tenerife.doprava.feature.board.DepartureBoardUiState
import cz.tenerife.doprava.feature.board.DepartureBoardViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun filtersByLineNumberAndDestinationAndHandlesEmptySearch() = runTest(UnconfinedTestDispatcher()) {
        val viewModel = createViewModel(this)
        val uiCollector = backgroundScope.launch { viewModel.uiState.collect {} }
        val chromeCollector = backgroundScope.launch { viewModel.chromeState.collect {} }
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
}
