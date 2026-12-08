package cz.tenerife.doprava.feature.board

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cz.tenerife.doprava.core.model.AppSettings
import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.model.Departure
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.data.gtfs.GtfsSyncController
import cz.tenerife.doprava.data.gtfs.GtfsSyncState
import cz.tenerife.doprava.data.gtfs.StopGroupingHelper
import cz.tenerife.doprava.data.gtfs.StopSearchGroup
import cz.tenerife.doprava.data.local.gtfs.GtfsDao
import cz.tenerife.doprava.data.repository.AdaptiveDepartureRepository
import cz.tenerife.doprava.domain.repository.DepartureRepository
import cz.tenerife.doprava.domain.repository.UserPreferencesRepository
import cz.tenerife.doprava.domain.station.StationRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class DepartureBoardViewModel(
    private val stationRegistry: StationRegistry,
    private val departureRepository: DepartureRepository,
    private val canaryClock: CanaryClock,
    private val gtfsSyncController: GtfsSyncController? = null,
    private val userPreferencesRepository: UserPreferencesRepository? = null,
    private val gtfsDao: GtfsDao? = null,
    coroutineScopeOverride: CoroutineScope? = null,
    enableClockTicker: Boolean = true
) : ViewModel() {

    private val activeScope: CoroutineScope = coroutineScopeOverride ?: viewModelScope
    private val selectedStationId = MutableStateFlow(stationRegistry.getDefaultStation().id)
    private val searchQuery = MutableStateFlow("")
    private val onlyFavoritesFilter = MutableStateFlow(false)
    private val isRefreshing = MutableStateFlow(false)
    private val currentCanaryTime = MutableStateFlow(canaryClock.now())
    private val refreshTrigger = MutableStateFlow(0)
    private var initialStationRestored = false

    private val _stopSearchResults = MutableStateFlow<List<StopSearchGroup>>(emptyList())
    val stopSearchResults: StateFlow<List<StopSearchGroup>> = _stopSearchResults.asStateFlow()

    private val _syncErrorEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val syncErrorEvents: SharedFlow<String> = _syncErrorEvents.asSharedFlow()

    private val syncStateFlow: StateFlow<GtfsSyncState> =
        gtfsSyncController?.syncState ?: MutableStateFlow(GtfsSyncState.Idle)

    private val settingsFlow =
        userPreferencesRepository?.settingsFlow ?: flowOf(AppSettings())

    private val stationsFlow = stationRegistry.observeStations()

    private val selectedStationFlow = combine(
        stationsFlow,
        selectedStationId
    ) { stations, chosenId ->
        stations.firstOrNull { it.id == chosenId }
            ?: stations.firstOrNull()
            ?: stationRegistry.getDefaultStation()
    }

    val chromeState: StateFlow<BoardChromeState> = combine(
        stationsFlow,
        selectedStationFlow,
        currentCanaryTime,
        searchQuery,
        isRefreshing,
        departureRepository.observeDataSourceMode(),
        departureRepository.observeLastUpdated(),
        departureRepository.observeLastLiveUpdated(),
        syncStateFlow,
        settingsFlow,
        onlyFavoritesFilter
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val stations = values[0] as List<StationConfig>
        val station = values[1] as StationConfig
        val now = values[2] as ZonedDateTime
        val query = values[3] as String
        val refreshing = values[4] as Boolean
        val mode = values[5] as DataSourceMode
        val lastGtfsUpdated = values[6] as ZonedDateTime?
        val lastLiveUpdated = values[7] as ZonedDateTime?
        val syncState = values[8] as GtfsSyncState
        val settings = values[9] as AppSettings
        val favoritesOnly = values[10] as Boolean

        val syncBusy = syncState is GtfsSyncState.Downloading || syncState is GtfsSyncState.Importing

        BoardChromeState(
            stations = stations,
            selectedStation = station,
            currentCanaryTime = now,
            currentCanaryTimeFormatted = now.format(SystemCanaryClock.TIME_SECONDS_FORMATTER),
            currentCanaryDateFormatted = now.format(SystemCanaryClock.DATE_FORMATTER),
            dataSourceMode = mode,
            gtfsLastUpdatedFormatted = lastGtfsUpdated?.format(SystemCanaryClock.DATE_TIME_FORMATTER),
            lastLiveUpdatedFormatted = lastLiveUpdated?.format(SystemCanaryClock.TIME_SECONDS_FORMATTER),
            gtfsSyncState = syncState,
            searchQuery = query,
            isRefreshing = refreshing || syncBusy,
            favoriteLines = settings.favoriteLines,
            onlyFavoritesFilter = favoritesOnly,
            liveRefreshInterval = settings.liveRefreshInterval
        )
    }.stateIn(
        scope = activeScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = createInitialChromeState()
    )

    val uiState: StateFlow<DepartureBoardUiState> = combine(
        selectedStationFlow,
        refreshTrigger
    ) { station, _ ->
        station
    }.flatMapLatest { station ->
        combine(
            departureRepository.observeDepartures(station.id),
            departureRepository.observeDataSourceMode(),
            departureRepository.observeLastUpdated(),
            searchQuery,
            settingsFlow,
            onlyFavoritesFilter
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val departures = values[0] as List<Departure>
            val mode = values[1] as DataSourceMode
            val lastUpdated = values[2] as ZonedDateTime?
            val query = values[3] as String
            val settings = values[4] as AppSettings
            val favoritesOnly = values[5] as Boolean

            mapToUiState(
                station = station,
                departures = departures,
                mode = mode,
                lastUpdated = lastUpdated,
                query = query,
                settings = settings,
                favoritesOnly = favoritesOnly
            )
        }.catch { throwable ->
            emit(
                DepartureBoardUiState.Error(
                    message = throwable.message ?: "Neočekávaná chyba při načítání odjezdů."
                )
            )
        }
    }.stateIn(
        scope = activeScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DepartureBoardUiState.Loading
    )

    init {
        userPreferencesRepository?.let { prefsRepo ->
            activeScope.launch {
                val savedSettings = prefsRepo.settingsFlow.first()
                if (!initialStationRestored) {
                    initialStationRestored = true
                    val savedId = savedSettings.selectedStationId
                    if (savedId != null && stationRegistry.getStationById(savedId) != null) {
                        selectedStationId.value = savedId
                    }
                }
            }
        }

        if (enableClockTicker) {
            activeScope.launch {
                while (true) {
                    delay(1_000L)
                    currentCanaryTime.value = canaryClock.now()
                }
            }
        }
    }

    fun onSelectStation(stationId: String) {
        val nextStation = stationRegistry.getStationById(stationId) ?: return
        if (nextStation.id != selectedStationId.value) {
            selectedStationId.value = nextStation.id
            searchQuery.value = ""
            activeScope.launch {
                userPreferencesRepository?.setSelectedStationId(nextStation.id)
            }
            onRefreshLive()
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onClearSearch() {
        searchQuery.value = ""
    }

    fun onToggleFavoritesOnlyFilter() {
        onlyFavoritesFilter.value = !onlyFavoritesFilter.value
    }

    fun onDisableFavoritesFilter() {
        onlyFavoritesFilter.value = false
    }

    fun onToggleFavoriteLine(lineNumber: String) {
        val prefsRepo = userPreferencesRepository ?: return
        activeScope.launch {
            prefsRepo.toggleFavoriteLine(lineNumber)
        }
    }

    fun onSearchStopsForAdd(query: String) {
        val dao = gtfsDao ?: return
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _stopSearchResults.value = emptyList()
            return
        }
        activeScope.launch {
            val matches = withContext(Dispatchers.IO) {
                val allStops = dao.getAllStops()
                StopGroupingHelper.searchAndGroupStops(
                    allStops = allStops,
                    query = trimmed,
                    limit = 30
                )
            }
            _stopSearchResults.value = matches
        }
    }

    fun onClearStopSearch() {
        _stopSearchResults.value = emptyList()
    }

    fun onAddCustomStation(group: StopSearchGroup) {
        val prefsRepo = userPreferencesRepository ?: return
        activeScope.launch {
            val added = prefsRepo.addCustomStation(
                stopId = group.primaryStop.stopId,
                stopCode = group.primaryStop.stopCode,
                stopName = group.displayName,
                extraStopIds = group.allStopIds + group.allStopCodes
            )
            selectedStationId.value = added.id
            searchQuery.value = ""
            _stopSearchResults.value = emptyList()
            onRefreshLive()
        }
    }

    fun onRefreshLive() {
        if (chromeState.value.isRefreshing) return
        activeScope.launch {
            isRefreshing.value = true
            try {
                val activeStationId = selectedStationId.value
                departureRepository.refreshDepartures(activeStationId)
                currentCanaryTime.value = canaryClock.now()
                refreshTrigger.value += 1
            } finally {
                isRefreshing.value = false
            }
        }
    }

    fun onRefresh() {
        onRefreshLive()
    }

    fun onSyncGtfs() {
        val controller = gtfsSyncController ?: return
        if (chromeState.value.isRefreshing) return

        activeScope.launch {
            isRefreshing.value = true
            try {
                val result = controller.syncGtfs()
                if (result.isSuccess) {
                    if (departureRepository is AdaptiveDepartureRepository) {
                        departureRepository.enableSimulationPreview(false)
                    }
                    departureRepository.refreshDepartures(selectedStationId.value)
                    currentCanaryTime.value = canaryClock.now()
                    refreshTrigger.value += 1
                } else {
                    val syncState = controller.syncState.value
                    val errorMessage = if (syncState is GtfsSyncState.Error) {
                        syncState.message
                    } else {
                        "Nepodařilo se stáhnout jízdní řády TITSA."
                    }
                    _syncErrorEvents.emit(errorMessage)
                }
            } finally {
                isRefreshing.value = false
            }
        }
    }

    fun onEnableSimulationPreview() {
        if (departureRepository is AdaptiveDepartureRepository) {
            departureRepository.enableSimulationPreview(true)
            refreshTrigger.value += 1
        }
    }

    fun onDismissSyncError() {
        gtfsSyncController?.clearError()
    }

    private fun mapToUiState(
        station: StationConfig,
        departures: List<Departure>,
        mode: DataSourceMode,
        lastUpdated: ZonedDateTime?,
        query: String,
        settings: AppSettings,
        favoritesOnly: Boolean
    ): DepartureBoardUiState {
        if (departures.isEmpty()) {
            val isMissingGtfs = mode != DataSourceMode.SIMULATION && lastUpdated == null
            val reason = if (isMissingGtfs) {
                "V lokální databázi zatím nejsou staženy oficiální jízdní řády TITSA (GTFS). Stáhněte je jedním kliknutím pro plně offline odjezdy."
            } else {
                "Pro stanici ${station.stationName} (${station.city}) nyní nejsou k dispozici žádné další odjezdy."
            }
            return DepartureBoardUiState.Empty(
                stationName = station.stationName,
                reason = reason,
                isMissingGtfsData = isMissingGtfs
            )
        }

        val decorated = departures.map { dep ->
            dep.copy(isFavorite = settings.isLineFavorite(dep.lineNumber))
        }

        val afterFavorites = if (favoritesOnly) {
            decorated.filter { it.isFavorite }
        } else {
            decorated
        }

        val normalizedQuery = normalizeText(query)
        val filtered = if (normalizedQuery.isEmpty()) {
            afterFavorites
        } else {
            afterFavorites.filter { departure ->
                normalizeText(departure.lineNumber).contains(normalizedQuery) ||
                    normalizeText(departure.destination).contains(normalizedQuery) ||
                    departure.tags.any { normalizeText(it.label).contains(normalizedQuery) }
            }
        }

        val favoritesEmpty = favoritesOnly && afterFavorites.isEmpty()

        return DepartureBoardUiState.Success(
            allDepartures = decorated,
            filteredDepartures = filtered,
            isFilteredEmpty = filtered.isEmpty(),
            isFavoritesFilterEmpty = favoritesEmpty
        )
    }

    private fun createInitialChromeState(): BoardChromeState {
        val initialNow: ZonedDateTime = canaryClock.now()
        val defaultStation = stationRegistry.getDefaultStation()
        return BoardChromeState(
            stations = stationRegistry.getStations(),
            selectedStation = defaultStation,
            currentCanaryTime = initialNow,
            currentCanaryTimeFormatted = initialNow.format(SystemCanaryClock.TIME_SECONDS_FORMATTER),
            currentCanaryDateFormatted = initialNow.format(SystemCanaryClock.DATE_FORMATTER),
            dataSourceMode = departureRepository.dataSourceMode,
            gtfsLastUpdatedFormatted = null,
            lastLiveUpdatedFormatted = null,
            gtfsSyncState = GtfsSyncState.Idle,
            searchQuery = "",
            isRefreshing = false
        )
    }

    private fun normalizeText(input: String): String {
        val trimmed = input.trim().lowercase()
        val decomposed = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "")
    }

    companion object {
        private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

        fun factory(
            stationRegistry: StationRegistry,
            departureRepository: DepartureRepository,
            canaryClock: CanaryClock,
            gtfsSyncController: GtfsSyncController? = null,
            userPreferencesRepository: UserPreferencesRepository? = null,
            gtfsDao: GtfsDao? = null
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DepartureBoardViewModel(
                    stationRegistry = stationRegistry,
                    departureRepository = departureRepository,
                    canaryClock = canaryClock,
                    gtfsSyncController = gtfsSyncController,
                    userPreferencesRepository = userPreferencesRepository,
                    gtfsDao = gtfsDao
                ) as T
            }
        }
    }
}
