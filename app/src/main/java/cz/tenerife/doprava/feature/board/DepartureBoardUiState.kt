package cz.tenerife.doprava.feature.board

import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.model.Departure
import cz.tenerife.doprava.core.model.LiveRefreshInterval
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.data.gtfs.GtfsSyncState
import java.time.ZonedDateTime

sealed interface DepartureBoardUiState {
    data object Loading : DepartureBoardUiState

    data class Success(
        val allDepartures: List<Departure>,
        val filteredDepartures: List<Departure>,
        val isFilteredEmpty: Boolean,
        val isFavoritesFilterEmpty: Boolean = false
    ) : DepartureBoardUiState

    data class Empty(
        val stationName: String,
        val reason: String,
        val isMissingGtfsData: Boolean = false
    ) : DepartureBoardUiState

    data class Error(
        val message: String
    ) : DepartureBoardUiState
}

data class BoardChromeState(
    val stations: List<StationConfig>,
    val selectedStation: StationConfig,
    val currentCanaryTime: ZonedDateTime,
    val currentCanaryTimeFormatted: String,
    val currentCanaryDateFormatted: String,
    val dataSourceMode: DataSourceMode,
    val gtfsLastUpdatedFormatted: String?,
    val lastLiveUpdatedFormatted: String? = null,
    val gtfsSyncState: GtfsSyncState,
    val searchQuery: String,
    val isRefreshing: Boolean,
    val favoriteLines: Set<String> = emptySet(),
    val onlyFavoritesFilter: Boolean = false,
    val liveRefreshInterval: LiveRefreshInterval = LiveRefreshInterval.SECONDS_45
)
