package cz.tenerife.doprava.feature.settings

import cz.tenerife.doprava.core.model.LiveRefreshInterval
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.data.gtfs.GtfsSyncState

data class SettingsUiState(
    val hasGtfsData: Boolean = false,
    val gtfsLastUpdatedFormatted: String? = null,
    val stopsCount: Int = 0,
    val routesCount: Int = 0,
    val tripsCount: Int = 0,
    val stopTimesCount: Int = 0,
    val gtfsSyncState: GtfsSyncState = GtfsSyncState.Idle,
    val autoGtfsWifiSyncEnabled: Boolean = true,
    val liveRefreshInterval: LiveRefreshInterval = LiveRefreshInterval.SECONDS_45,
    val customStations: List<StationConfig> = emptyList()
)
