package cz.tenerife.doprava.domain.repository

import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.model.AppSettings
import cz.tenerife.doprava.core.model.LiveRefreshInterval
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.core.model.WalkingMapApp
import kotlinx.coroutines.flow.Flow

/**
 * Asynchronous persistence abstraction for user preferences, favorite lines,
 * last-selected station, and custom user stations.
 */
interface UserPreferencesRepository {
    val settingsFlow: Flow<AppSettings>

    suspend fun setSelectedStationId(stationId: String)
    suspend fun toggleFavoriteLine(lineNumber: String)
    suspend fun setAutoGtfsWifiSyncEnabled(enabled: Boolean)
    suspend fun setLiveRefreshInterval(interval: LiveRefreshInterval)
    suspend fun setAppLanguage(language: AppLanguage)
    suspend fun setWalkingMapApp(app: WalkingMapApp)
    suspend fun addCustomStation(
        stopId: String,
        stopCode: String?,
        stopName: String,
        extraStopIds: List<String> = emptyList()
    ): StationConfig
    suspend fun removeCustomStation(stationId: String)
}
