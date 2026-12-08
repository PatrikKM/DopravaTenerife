package cz.tenerife.doprava

import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.model.DelayStatus
import cz.tenerife.doprava.core.model.StopRole
import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.data.repository.MockDepartureRepository
import cz.tenerife.doprava.domain.station.DefaultStationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class MockDepartureRepositoryTest {

    private val fixedNow: ZonedDateTime = ZonedDateTime.of(
        2026, 12, 8, 17, 30, 0, 0,
        SystemCanaryClock.CANARY_ZONE_ID
    )
    private val clock = object : CanaryClock {
        override val zoneId: ZoneId = SystemCanaryClock.CANARY_ZONE_ID
        override fun now(): ZonedDateTime = fixedNow
    }

    private val registry = DefaultStationRegistry()
    private val repository = MockDepartureRepository(registry, clock)

    @Test
    fun emitsRequiredSantaCruzLinesWithStopsAndFiveUpcomingTrips() = runTest {
        assertEquals(DataSourceMode.SIMULATION, repository.dataSourceMode)

        val departures = repository.observeDepartures(DefaultStationRegistry.SANTA_CRUZ_ID).first()
        val lineNumbers = departures.map { it.lineNumber }.toSet()

        assertTrue(lineNumbers.containsAll(listOf("014", "020", "102", "110", "910", "905")))

        departures.forEach { departure ->
            assertEquals(5, departure.upcomingTrips.size)
            assertTrue(departure.stops.size >= 5)
            assertEquals(StopRole.ORIGIN, departure.stops.first().role)
            assertEquals(StopRole.DESTINATION, departure.stops.last().role)
            departure.upcomingTrips.forEach { upcoming ->
                assertEquals(departure.stops.size, upcoming.stops.size)
                assertEquals(StopRole.ORIGIN, upcoming.stops.first().role)
                assertEquals(StopRole.DESTINATION, upcoming.stops.last().role)
            }
        }
    }

    @Test
    fun includesAllThreeDelayCategories() = runTest {
        val departures = repository.observeDepartures(DefaultStationRegistry.SANTA_CRUZ_ID).first()
        val statuses = departures.map { it.delayStatus }.toSet()

        assertTrue(statuses.contains(DelayStatus.ON_TIME))
        assertTrue(statuses.contains(DelayStatus.SLIGHT_DELAY))
        assertTrue(statuses.contains(DelayStatus.MAJOR_DELAY))
    }
}
