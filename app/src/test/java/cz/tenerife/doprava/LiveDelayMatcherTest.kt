package cz.tenerife.doprava

import cz.tenerife.doprava.core.model.DelayStatus
import cz.tenerife.doprava.core.model.Departure
import cz.tenerife.doprava.core.model.RouteStop
import cz.tenerife.doprava.core.model.StopRole
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.data.remote.LiveDepartureEstimate
import cz.tenerife.doprava.data.remote.LiveStopSnapshot
import cz.tenerife.doprava.data.repository.LiveDelayMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime

class LiveDelayMatcherTest {

    private val fetchedAt = ZonedDateTime.of(
        2026, 12, 8, 18, 0, 0, 0,
        SystemCanaryClock.CANARY_ZONE_ID
    )

    @Test
    fun matchesLiveEstimatesAndClassifiesDelaysCorrectly() {
        val depOnTime = sampleDeparture(
            id = "d_014",
            line = "014",
            destination = "Intercambiador La Laguna",
            scheduled = fetchedAt.plusMinutes(5)
        )
        val depSlight = sampleDeparture(
            id = "d_910",
            line = "910",
            destination = "Playa de Las Teresitas",
            scheduled = fetchedAt.plusMinutes(10)
        )
        val depMajor = sampleDeparture(
            id = "d_110",
            line = "110",
            destination = "Costa Adeje Express",
            scheduled = fetchedAt.plusMinutes(12)
        )
        val depUnmatched = sampleDeparture(
            id = "d_905",
            line = "905",
            destination = "Ofra",
            scheduled = fetchedAt.plusMinutes(25)
        )

        val snapshot = LiveStopSnapshot(
            stopId = "9181",
            fetchedAt = fetchedAt,
            sourceUrl = "https://titsa.com/correspondencias.php?idc=9181",
            estimates = listOf(
                LiveDepartureEstimate("14", "LA LAGUNA", 5, false, "9181"),
                LiveDepartureEstimate("910", "TERESITAS", 13, false, "9181"),
                LiveDepartureEstimate("110", "COSTA ADEJE", 20, false, "9181")
            )
        )

        val merged = LiveDelayMatcher.merge(
            listOf(depOnTime, depSlight, depMajor, depUnmatched),
            snapshot
        ).associateBy { it.id }

        assertTrue(merged.getValue("d_014").isLiveTracked)
        assertEquals(0, merged.getValue("d_014").delayMinutes)
        assertEquals(DelayStatus.ON_TIME, merged.getValue("d_014").delayStatus)

        assertTrue(merged.getValue("d_910").isLiveTracked)
        assertEquals(3, merged.getValue("d_910").delayMinutes)
        assertEquals(DelayStatus.SLIGHT_DELAY, merged.getValue("d_910").delayStatus)

        assertTrue(merged.getValue("d_110").isLiveTracked)
        assertEquals(8, merged.getValue("d_110").delayMinutes)
        assertEquals(DelayStatus.MAJOR_DELAY, merged.getValue("d_110").delayStatus)

        assertFalse(merged.getValue("d_905").isLiveTracked)
        assertEquals(0, merged.getValue("d_905").delayMinutes)
    }

    @Test
    fun appliesLiveDelayToDetailStops() {
        val scheduled = fetchedAt.plusMinutes(10)
        val detail = sampleDeparture(
            id = "d_110",
            line = "110",
            destination = "Costa Adeje",
            scheduled = scheduled
        )
        val snapshot = LiveStopSnapshot(
            stopId = "9181",
            fetchedAt = fetchedAt,
            sourceUrl = "https://titsa.com/correspondencias.php?idc=9181",
            estimates = listOf(
                LiveDepartureEstimate("110", "COSTA ADEJE", 17, false, "9181")
            )
        )

        val updated = LiveDelayMatcher.applyLiveToDetail(detail, snapshot)
        assertTrue(updated.isLiveTracked)
        assertEquals(7, updated.delayMinutes)
        assertEquals(scheduled.plusMinutes(7), updated.estimatedDeparture)
        assertEquals(
            detail.stops.last().scheduledTime.plusMinutes(7),
            updated.stops.last().estimatedTime
        )
    }

    private fun sampleDeparture(
        id: String,
        line: String,
        destination: String,
        scheduled: ZonedDateTime
    ): Departure {
        return Departure(
            id = id,
            stationId = "santa_cruz_intercambiador",
            lineNumber = line,
            lineColorHex = 0xFF16A34A,
            originStationName = "Intercambiador Sta. Cruz",
            destination = destination,
            platform = "2",
            platformLabel = "Dársena 2",
            scheduledDeparture = scheduled,
            delayMinutes = 0,
            travelDurationMinutes = 30,
            stops = listOf(
                RouteStop("9181", "9181", "Intercambiador Sta. Cruz", scheduled, role = StopRole.ORIGIN),
                RouteStop("7164", "7164", destination, scheduled.plusMinutes(30), role = StopRole.DESTINATION)
            ),
            upcomingTrips = emptyList()
        )
    }
}
