package cz.tenerife.doprava.feature.board

import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.model.Departure
import cz.tenerife.doprava.core.model.LiveRefreshInterval
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.data.gtfs.GtfsSyncState
import cz.tenerife.doprava.data.gtfs.StopSearchGroup
import java.time.ZonedDateTime

sealed interface DepartureBoardUiState {
    data object NoStationSelected : DepartureBoardUiState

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

/**
 * Search hit on the default home search screen: either a configured/saved station
 * or a bidirectional stop group discovered directly in the local GTFS `gtfs_stops` table.
 */
sealed interface StationSearchResult {
    val key: String
    val title: String
    val subtitle: String
    val isBidirectional: Boolean

    data class SavedStation(val station: StationConfig) : StationSearchResult {
        override val key: String = "saved_${station.id}"
        override val title: String = station.stationName
        override val subtitle: String = station.subtitle ?: if (station.titsaStopIds.isNotEmpty()) {
            "${station.city} · TITSA ${station.titsaStopIds.joinToString()}"
        } else {
            station.city
        }
        override val isBidirectional: Boolean = true
    }

    data class GtfsGroup(val group: StopSearchGroup) : StationSearchResult {
        override val key: String = "gtfs_${group.primaryStop.stopId}"
        override val title: String = group.displayName
        override val subtitle: String = if (group.isBidirectional) {
            val stopWord = if (group.stops.size in 2..4) "zastávky" else "zastávek"
            "Oba směry (${group.stops.size} $stopWord) · TITSA ${group.allStopCodes.joinToString()}"
        } else {
            "Kód TITSA: ${group.allStopCodes.first()}" +
                (group.primaryStop.platformCode?.let { " · Dársena $it" } ?: "")
        }
        override val isBidirectional: Boolean = group.isBidirectional
    }
}

data class BoardChromeState(
    val stations: List<StationConfig>,
    val selectedStation: StationConfig? = null,
    val currentCanaryTime: ZonedDateTime,
    val currentCanaryTimeFormatted: String,
    val currentCanaryDateFormatted: String,
    val dataSourceMode: DataSourceMode,
    val gtfsLastUpdatedFormatted: String?,
    val lastLiveUpdatedFormatted: String? = null,
    val gtfsSyncState: GtfsSyncState,
    val searchQuery: String,
    val stationSearchQuery: String = "",
    val stationSearchResults: List<StationSearchResult> = emptyList(),
    val isSelectedStationSaved: Boolean = true,
    val isRefreshing: Boolean,
    val favoriteLines: Set<String> = emptySet(),
    val onlyFavoritesFilter: Boolean = false,
    val liveRefreshInterval: LiveRefreshInterval = LiveRefreshInterval.SECONDS_45
)
