package cz.tenerife.doprava

import cz.tenerife.doprava.domain.station.DefaultStationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StationRegistryTest {

    private val registry = DefaultStationRegistry()

    @Test
    fun defaultStationIsSantaCruzIntercambiador9181() {
        val defaultStation = registry.getDefaultStation()
        assertEquals(DefaultStationRegistry.SANTA_CRUZ_ID, defaultStation.id)
        assertEquals("Santa Cruz de Tenerife", defaultStation.city)
        assertEquals("Intercambiador Sta. Cruz", defaultStation.stationName)
        assertTrue(defaultStation.titsaStopIds.contains("9181"))
        assertTrue(defaultStation.platforms.isNotEmpty())
    }

    @Test
    fun registrySupportsAllSevenTenerifeHubsAndLookup() {
        val stations = registry.getStations()
        assertEquals(7, stations.size)
        assertNotNull(registry.getStationById(DefaultStationRegistry.PUERTO_DE_LA_CRUZ_ID))
        assertNotNull(registry.getStationById(DefaultStationRegistry.LA_LAGUNA_ID))
        assertNotNull(registry.getStationById(DefaultStationRegistry.COSTA_ADEJE_ID))
        assertNotNull(registry.getStationById(DefaultStationRegistry.LOS_CRISTIANOS_ID))
        assertNotNull(registry.getStationById(DefaultStationRegistry.AEROPUERTO_SUR_ID))
        assertNotNull(registry.getStationById(DefaultStationRegistry.AEROPUERTO_NORTE_ID))
        assertTrue(registry.getStationById(DefaultStationRegistry.PUERTO_DE_LA_CRUZ_ID)!!.titsaStopIds.contains("5090"))
        assertTrue(registry.getStationById(DefaultStationRegistry.AEROPUERTO_SUR_ID)!!.titsaStopIds.contains("7571"))
        assertNull(registry.getStationById("non_existent_station"))
    }
}
