package cz.tenerife.doprava

import cz.tenerife.doprava.data.gtfs.StopGroupingHelper
import cz.tenerife.doprava.data.local.gtfs.GtfsStopEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StopGroupingHelperTest {

    @Test
    fun groupsSanAndresAccentedAndUnaccentedPolesWithin500Meters() {
        val stopToSantaCruz = GtfsStopEntity(
            stopId = "1590",
            stopCode = "1590",
            stopName = "SAN ANDRES",
            stopLat = 28.5048,
            stopLon = -16.1932,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val stopToMountains = GtfsStopEntity(
            stopId = "9328",
            stopCode = "9328",
            stopName = "SAN ANDRÉS",
            stopLat = 28.5056,
            stopLon = -16.1924,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val distantStopSameName = GtfsStopEntity(
            stopId = "8888",
            stopCode = "8888",
            stopName = "SAN ANDRÉS",
            stopLat = 28.3600,
            stopLon = -16.3600,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )

        val groups = StopGroupingHelper.searchAndGroupStops(
            allStops = listOf(stopToSantaCruz, stopToMountains, distantStopSameName),
            query = "San Andres"
        )

        assertEquals(2, groups.size)

        val localGroup = groups.first { "1590" in it.allStopIds }
        assertTrue(localGroup.isBidirectional)
        assertEquals(listOf("1590", "9328"), localGroup.allStopIds)
        assertEquals("SAN ANDRÉS", localGroup.displayName)

        val distantGroup = groups.first { "8888" in it.allStopIds }
        assertFalse(distantGroup.isBidirectional)
        assertEquals(listOf("8888"), distantGroup.allStopIds)
    }

    @Test
    fun matchesTerminalSuffixVariantsWithinProximity() {
        val sanIsidroT = GtfsStopEntity(
            stopId = "7134",
            stopCode = "7134",
            stopName = "SAN ISIDRO (T)",
            stopLat = 28.0750,
            stopLon = -16.5560,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val sanIsidroOpposite = GtfsStopEntity(
            stopId = "1126",
            stopCode = "1126",
            stopName = "SAN ISIDRO",
            stopLat = 28.0754,
            stopLon = -16.5557,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )

        assertTrue(StopGroupingHelper.isSiblingStop(sanIsidroT, sanIsidroOpposite))
        val groups = StopGroupingHelper.searchAndGroupStops(
            allStops = listOf(sanIsidroT, sanIsidroOpposite),
            query = "San Isidro"
        )
        assertEquals(1, groups.size)
        assertEquals(listOf("1126", "7134"), groups.first().allStopIds)
    }

    @Test
    fun matchesMultiTokenQueriesLikePuntaHidalgoAgainstPuntaDelHidalgo() {
        val puntaDelHidalgo = GtfsStopEntity(
            stopId = "1327",
            stopCode = "1327",
            stopName = "PUNTA DEL HIDALGO",
            stopLat = 28.5760,
            stopLon = -16.3220,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val puertoCruz = GtfsStopEntity(
            stopId = "5090",
            stopCode = "5090",
            stopName = "ESTACIÓN PUERTO DE LA CRUZ",
            stopLat = 28.4160,
            stopLon = -16.5480,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )

        val puntaResults = StopGroupingHelper.searchAndGroupStops(
            allStops = listOf(puntaDelHidalgo, puertoCruz),
            query = "Punta hidalgo"
        )
        assertEquals(1, puntaResults.size)
        assertEquals("PUNTA DEL HIDALGO", puntaResults.first().displayName)

        val puertoResults = StopGroupingHelper.searchAndGroupStops(
            allStops = listOf(puntaDelHidalgo, puertoCruz),
            query = "Puerto cruz"
        )
        assertEquals(1, puertoResults.size)
        assertEquals("ESTACIÓN PUERTO DE LA CRUZ", puertoResults.first().displayName)
    }
}
