package cz.tenerife.doprava

import cz.tenerife.doprava.core.model.AppSettings
import cz.tenerife.doprava.core.model.LiveRefreshInterval
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.domain.repository.UserPreferencesRepository
import cz.tenerife.doprava.domain.station.DefaultStationRegistry
import cz.tenerife.doprava.domain.station.DynamicStationRegistry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DynamicStationRegistryTest {

    @Test
    fun combinesBuiltInHubsWithCustomStationsAndUpdatesOnAddRemove() = runTest(UnconfinedTestDispatcher()) {
        val fakePrefs = InMemoryPrefsRepository()
        val dynamicRegistry = DynamicStationRegistry(
            builtInRegistry = DefaultStationRegistry(),
            userPreferencesRepository = fakePrefs,
            scope = backgroundScope
        )

        assertEquals(7, dynamicRegistry.getStations().size)

        val added = fakePrefs.addCustomStation("4510", "4510", "Candelaria (Centro)")
        assertEquals(8, dynamicRegistry.getStations().size)
        assertNotNull(dynamicRegistry.getStationById(added.id))
        assertTrue(dynamicRegistry.getStationById(added.id)!!.isCustom)

        fakePrefs.removeCustomStation(added.id)
        assertEquals(7, dynamicRegistry.getStations().size)
        assertNull(dynamicRegistry.getStationById(added.id))
    }

    private class InMemoryPrefsRepository : UserPreferencesRepository {
        private val state = MutableStateFlow(AppSettings())
        override val settingsFlow: Flow<AppSettings> = state

        override suspend fun setSelectedStationId(stationId: String) {
            state.value = state.value.copy(selectedStationId = stationId)
        }

        override suspend fun toggleFavoriteLine(lineNumber: String) = Unit
        override suspend fun setAutoGtfsWifiSyncEnabled(enabled: Boolean) = Unit
        override suspend fun setLiveRefreshInterval(interval: LiveRefreshInterval) = Unit
        override suspend fun setAppLanguage(language: cz.tenerife.doprava.core.i18n.AppLanguage) = Unit
        override suspend fun setWalkingMapApp(app: cz.tenerife.doprava.core.model.WalkingMapApp) = Unit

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
            state.value = state.value.copy(
                customStations = state.value.customStations + station,
                selectedStationId = station.id
            )
            return station
        }

        override suspend fun removeCustomStation(stationId: String) {
            state.value = state.value.copy(
                customStations = state.value.customStations.filterNot { it.id == stationId }
            )
        }
    }
}
