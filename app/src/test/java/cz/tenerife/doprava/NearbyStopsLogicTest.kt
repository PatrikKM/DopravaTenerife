package cz.tenerife.doprava

import cz.tenerife.doprava.data.local.gtfs.GtfsStopEntity
import cz.tenerife.doprava.data.local.gtfs.RawStopDepartingRouteRow
import cz.tenerife.doprava.data.location.GeoPoint
import cz.tenerife.doprava.feature.lines.RouteDiagramStop
import cz.tenerife.doprava.feature.nearby.NearbyDemoFallback
import cz.tenerife.doprava.feature.nearby.NearbyStopClusterer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NearbyStopsLogicTest {

    @Test
    fun `selectNearestDepartingStops clusters bidirectional poles ignores tram and empty stops and returns 3 nearest`() {
        val origin = GeoPoint(28.5046, -16.1910) // Near San Andrés

        val stopNoDepartures = GtfsStopEntity(
            stopId = "9001",
            stopCode = "9001",
            stopName = "DEPOT BEZ ODJEZDU",
            stopLat = 28.5046,
            stopLon = -16.1910,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val stopTramOnly = GtfsStopEntity(
            stopId = "9002",
            stopCode = "9002",
            stopName = "TRANVIA PARADA",
            stopLat = 28.50465,
            stopLon = -16.19105,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val stopSanAndresNorth = GtfsStopEntity(
            stopId = "9240",
            stopCode = "9240",
            stopName = "SAN ANDRES",
            stopLat = 28.5048,
            stopLon = -16.1912,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val stopSanAndresSouth = GtfsStopEntity(
            stopId = "9241",
            stopCode = "9241",
            stopName = "SAN ANDRÉS",
            stopLat = 28.5050,
            stopLon = -16.1915,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val stopCercado = GtfsStopEntity(
            stopId = "9242",
            stopCode = "9242",
            stopName = "EL CERCADO",
            stopLat = 28.5089,
            stopLon = -16.1948,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val stopTeresitas = GtfsStopEntity(
            stopId = "9245",
            stopCode = "9245",
            stopName = "PLAYA DE LAS TERESITAS (T)",
            stopLat = 28.5095,
            stopLon = -16.1859,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )
        val stopFarther = GtfsStopEntity(
            stopId = "9260",
            stopCode = "9260",
            stopName = "TAGANANA",
            stopLat = 28.5594,
            stopLon = -16.2163,
            locationType = 0,
            parentStation = null,
            platformCode = null
        )

        val routes = mapOf(
            "9002" to listOf(
                RawStopDepartingRouteRow("9002", "T1", "T1", "Tranvía L1", 0, null, 0, "Santa Cruz", "tr1", 1)
            ),
            "9240" to listOf(
                RawStopDepartingRouteRow("9240", "946", "946", "Santa Cruz - Almáciga", 3, null, 0, "ALMÁCIGA", "t1", 1)
            ),
            "9241" to listOf(
                RawStopDepartingRouteRow("9241", "910", "910", "Las Teresitas - Santa Cruz", 3, null, 1, "SANTA CRUZ", "t2", 1)
            ),
            "9242" to listOf(
                RawStopDepartingRouteRow("9242", "945", "945", "Santa Cruz - Igueste", 3, null, 0, "IGUESTE", "t3", 1)
            ),
            "9245" to listOf(
                RawStopDepartingRouteRow("9245", "910", "910", "Teresitas - Santa Cruz", 3, null, 1, "SANTA CRUZ", "t4", 1)
            ),
            "9260" to listOf(
                RawStopDepartingRouteRow("9260", "946", "946", "Almáciga - Santa Cruz", 3, null, 1, "SANTA CRUZ", "t5", 1)
            )
        )

        val nearest = NearbyStopClusterer.selectNearestDepartingStops(
            origin = origin,
            allTenerifeStops = listOf(
                stopNoDepartures,
                stopTramOnly,
                stopSanAndresNorth,
                stopSanAndresSouth,
                stopCercado,
                stopTeresitas,
                stopFarther
            ),
            routesByStopId = routes,
            limit = 3
        )

        assertEquals(3, nearest.size)
        assertEquals("9240", nearest[0].primaryStopId)
        assertTrue(nearest[0].isBidirectional)
        assertEquals(listOf("910", "946"), nearest[0].lineBadges.map { it.shortName })

        assertEquals("9242", nearest[1].primaryStopId)
        assertFalse(nearest[1].isTransferHub)

        assertEquals("9245", nearest[2].primaryStopId)
        assertTrue(nearest[2].isTransferHub)
    }

    @Test
    fun `buildKeyStops keeps origin transfer hubs and terminus`() {
        val stops = listOf(
            RouteDiagramStop("1", "1", "Punta del Hidalgo", false, null, 1),
            RouteDiagramStop("2", "2", "Bajamar", false, null, 2),
            RouteDiagramStop("3", "3", "Tejina (T)", true, null, 3),
            RouteDiagramStop("4", "4", "Tegueste", false, null, 4),
            RouteDiagramStop("5", "5", "Las Canteras", false, null, 5),
            RouteDiagramStop("6", "6", "La Verdellada", false, null, 6),
            RouteDiagramStop("7", "7", "San Benito", false, null, 7),
            RouteDiagramStop("8", "8", "Intercambiador La Laguna", true, null, 8)
        )
        val keys = NearbyStopClusterer.buildKeyStops(stops, maxStops = 5)
        assertEquals("Punta del Hidalgo", keys.first().name)
        assertEquals("Intercambiador La Laguna", keys.last().name)
        assertTrue(keys.any { it.name == "Tejina (T)" })
        assertTrue(keys.size <= 5)
    }

    @Test
    fun `fallback demo lookup always yields 3 valid departing stops and onward routes`() {
        val demoPoint = NearbyDemoFallback.pickRandomDemoPoint(previousPoint = null, random = Random(7))
        val result = NearbyDemoFallback.findNearestStops(demoPoint, limit = 3)
        assertEquals(3, result.stops.size)
        assertTrue(result.stops[0].distanceMeters <= result.stops[1].distanceMeters)
        assertTrue(result.stops[1].distanceMeters <= result.stops[2].distanceMeters)
        val routes = NearbyDemoFallback.getRoutesForStop(result.stops.first().primaryStopId)
        assertTrue(routes.isNotEmpty())
        assertTrue(routes.all { it.onwardStops.size >= 2 })
    }
}
