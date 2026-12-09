package cz.tenerife.doprava.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.model.AppSettings
import cz.tenerife.doprava.core.model.LiveRefreshInterval
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.core.model.WalkingMapApp
import cz.tenerife.doprava.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "doprava_tenerife_prefs"
)

class DataStoreUserPreferencesRepository(
    private val context: Context
) : UserPreferencesRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val settingsFlow: Flow<AppSettings> = context.userPreferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val customStationsRaw = prefs[KEY_CUSTOM_STATIONS]
            val customStations = decodeCustomStations(customStationsRaw)
            val refreshSeconds = if (prefs.contains(KEY_LIVE_REFRESH_SECONDS)) {
                val raw = prefs[KEY_LIVE_REFRESH_SECONDS]
                if (raw != null && raw < 0) null else raw
            } else {
                LiveRefreshInterval.SECONDS_45.seconds
            }

            val language = AppLanguage.fromCode(prefs[KEY_APP_LANGUAGE])
            AppLanguageState.current = language

            AppSettings(
                selectedStationId = prefs[KEY_SELECTED_STATION_ID],
                favoriteLines = prefs[KEY_FAVORITE_LINES] ?: emptySet(),
                autoGtfsWifiSyncEnabled = prefs[KEY_AUTO_GTFS_WIFI_SYNC] ?: true,
                liveRefreshInterval = LiveRefreshInterval.fromSeconds(refreshSeconds),
                customStations = customStations,
                language = language,
                walkingMapApp = WalkingMapApp.fromCode(prefs[KEY_WALKING_MAP_APP])
            )
        }
        .flowOn(Dispatchers.IO)

    override suspend fun setSelectedStationId(stationId: String) {
        withContext(Dispatchers.IO) {
            context.userPreferencesDataStore.edit { prefs ->
                prefs[KEY_SELECTED_STATION_ID] = stationId
            }
        }
    }

    override suspend fun toggleFavoriteLine(lineNumber: String) {
        val normalized = AppSettings.normalizeLineKey(lineNumber)
        if (normalized.isEmpty()) return

        withContext(Dispatchers.IO) {
            context.userPreferencesDataStore.edit { prefs ->
                val current = prefs[KEY_FAVORITE_LINES]?.toMutableSet() ?: mutableSetOf()
                if (!current.add(normalized)) {
                    current.remove(normalized)
                }
                prefs[KEY_FAVORITE_LINES] = current
            }
        }
    }

    override suspend fun setAutoGtfsWifiSyncEnabled(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            context.userPreferencesDataStore.edit { prefs ->
                prefs[KEY_AUTO_GTFS_WIFI_SYNC] = enabled
            }
        }
    }

    override suspend fun setLiveRefreshInterval(interval: LiveRefreshInterval) {
        withContext(Dispatchers.IO) {
            context.userPreferencesDataStore.edit { prefs ->
                prefs[KEY_LIVE_REFRESH_SECONDS] = interval.seconds ?: -1
            }
        }
    }

    override suspend fun setAppLanguage(language: AppLanguage) {
        AppLanguageState.current = language
        withContext(Dispatchers.IO) {
            context.userPreferencesDataStore.edit { prefs ->
                prefs[KEY_APP_LANGUAGE] = language.code
            }
        }
    }

    override suspend fun setWalkingMapApp(app: WalkingMapApp) {
        withContext(Dispatchers.IO) {
            context.userPreferencesDataStore.edit { prefs ->
                prefs[KEY_WALKING_MAP_APP] = app.code
            }
        }
    }

    override suspend fun addCustomStation(
        stopId: String,
        stopCode: String?,
        stopName: String,
        extraStopIds: List<String>
    ): StationConfig {
        val cleanCode = stopCode?.trim()?.takeIf { it.isNotEmpty() } ?: stopId
        val allIds = (listOf(stopId, cleanCode) + extraStopIds)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val stationId = "custom_$stopId"
        val subtitle = if (allIds.size > 1) {
            "TITSA ${allIds.joinToString()} · Oba směry"
        } else {
            "TITSA $cleanCode · Přidaná zastávka"
        }
        val newStation = StationConfig(
            id = stationId,
            city = "Vlastní zastávka",
            stationName = stopName.trim().ifEmpty { "Zastávka $cleanCode" },
            titsaStopIds = allIds,
            subtitle = subtitle,
            isCustom = true
        )

        withContext(Dispatchers.IO) {
            context.userPreferencesDataStore.edit { prefs ->
                val current = decodeCustomStations(prefs[KEY_CUSTOM_STATIONS]).toMutableList()
                current.removeAll { it.id == stationId }
                current.add(newStation)
                prefs[KEY_CUSTOM_STATIONS] = encodeCustomStations(current)
                prefs[KEY_SELECTED_STATION_ID] = stationId
            }
        }

        return newStation
    }

    override suspend fun removeCustomStation(stationId: String) {
        withContext(Dispatchers.IO) {
            context.userPreferencesDataStore.edit { prefs ->
                val current = decodeCustomStations(prefs[KEY_CUSTOM_STATIONS])
                    .filterNot { it.id == stationId }
                prefs[KEY_CUSTOM_STATIONS] = encodeCustomStations(current)
                if (prefs[KEY_SELECTED_STATION_ID] == stationId) {
                    prefs.remove(KEY_SELECTED_STATION_ID)
                }
            }
        }
    }

    private fun decodeCustomStations(raw: String?): List<StationConfig> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<SerializableCustomStation>>(raw).map { item ->
                StationConfig(
                    id = item.id,
                    city = item.city,
                    stationName = item.stationName,
                    titsaStopIds = item.titsaStopIds,
                    subtitle = item.subtitle,
                    isCustom = true
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeCustomStations(stations: List<StationConfig>): String {
        val serializable = stations.map { station ->
            SerializableCustomStation(
                id = station.id,
                city = station.city,
                stationName = station.stationName,
                titsaStopIds = station.titsaStopIds,
                subtitle = station.subtitle
            )
        }
        return json.encodeToString(serializable)
    }

    @Serializable
    private data class SerializableCustomStation(
        val id: String,
        val city: String,
        val stationName: String,
        val titsaStopIds: List<String>,
        val subtitle: String? = null
    )

    companion object {
        private val KEY_SELECTED_STATION_ID = stringPreferencesKey("selected_station_id")
        private val KEY_FAVORITE_LINES = stringSetPreferencesKey("favorite_lines")
        private val KEY_AUTO_GTFS_WIFI_SYNC = booleanPreferencesKey("auto_gtfs_wifi_sync")
        private val KEY_LIVE_REFRESH_SECONDS = intPreferencesKey("live_refresh_seconds")
        private val KEY_CUSTOM_STATIONS = stringPreferencesKey("custom_stations_json")
        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        private val KEY_WALKING_MAP_APP = stringPreferencesKey("walking_map_app")
    }
}
