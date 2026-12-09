package cz.tenerife.doprava

import cz.tenerife.doprava.feature.lines.TitsaBusLineFilter
import cz.tenerife.doprava.feature.lines.TitsaIslandNetworkData
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitsaLinesFilterAndNetworkTest {

    @Test
    fun filtersOutTramsAndAcceptsOnlyBusRoutes() {
        assertFalse(TitsaBusLineFilter.isBusRoute(routeType = 0, shortName = "T1", longName = "Intercambiador - Trinidad"))
        assertFalse(TitsaBusLineFilter.isBusRoute(routeType = 0, shortName = "T2", longName = "La Cuesta - Tíncer"))
        assertFalse(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "L1", longName = "Tranvía de Tenerife"))
        assertFalse(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "99", longName = "Servicio Metrotenerife"))

        assertTrue(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "014", longName = "Santa Cruz - La Laguna"))
        assertTrue(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "110", longName = "Santa Cruz - Costa Adeje"))
        assertTrue(TitsaBusLineFilter.isBusRoute(routeType = 3, shortName = "946", longName = "Santa Cruz - Almáciga"))
    }

    @Test
    fun identifiesTransferPointsAndRegularStopsAccurately() {
        assertTrue(TitsaBusLineFilter.isTransferStopName("SAN ISIDRO (T)"))
        assertTrue(TitsaBusLineFilter.isTransferStopName("EL TEIDE - EL PORTILLO (T)"))
        assertTrue(TitsaBusLineFilter.isTransferStopName("INTERCAMBIADOR STA. CRUZ"))
        assertTrue(TitsaBusLineFilter.isTransferStopName("ESTACIÓN ICOD (T)"))
        assertTrue(TitsaBusLineFilter.isTransferStopName("AEROPUERTO TENERIFE NORTE"))

        assertFalse(TitsaBusLineFilter.isTransferStopName("SAN ANDRÉS"))
        assertFalse(TitsaBusLineFilter.isTransferStopName("MERIDIANO"))
        assertFalse(TitsaBusLineFilter.isTransferStopName("TAGANANA"))
    }

    @Test
    fun islandNetworkTopologyContainsOnlyBusesAndValidEdgesWithTransferHubs() {
        val nodeIds = TitsaIslandNetworkData.nodes.map { it.id }.toSet()
        val corridorIds = TitsaIslandNetworkData.corridors.map { it.id }.toSet()

        assertTrue(TitsaIslandNetworkData.nodes.any { it.isTransferHub })
        assertTrue(TitsaIslandNetworkData.nodes.any { !it.isTransferHub })
        assertTrue("punta_hidalgo" in nodeIds)
        assertTrue("bajamar" in nodeIds)
        assertTrue("tegueste" in nodeIds)
        assertTrue("tejina" in nodeIds)
        assertTrue(TitsaBusLineFilter.matchesAllQueryTokens("SANTA CRUZ PUNTA DEL HIDALGO", "Punta hidalgo"))

        for (edge in TitsaIslandNetworkData.edges) {
            assertTrue("Missing fromId: ${edge.fromId}", edge.fromId in nodeIds)
            assertTrue("Missing toId: ${edge.toId}", edge.toId in nodeIds)
            assertTrue("Missing corridorId: ${edge.corridorId}", edge.corridorId in corridorIds)
        }

        val allLabels = TitsaIslandNetworkData.corridors.map { it.name } +
            TitsaIslandNetworkData.nodes.map { it.name } +
            TitsaIslandNetworkData.fallbackBusRoutes.map { "${it.shortName} ${it.longName}" }
        assertTrue(
            allLabels.none { label ->
                val norm = TitsaBusLineFilter.normalizeText(label)
                norm.contains("TRANVIA") || norm.contains("TRAM")
            }
        )
    }
}
