package cz.tenerife.doprava.feature.board

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.tr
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
    private val selectedStationId = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")
    private val stationSearchQuery = MutableStateFlow("")
    private val stationSearchResults = MutableStateFlow<List<StationSearchResult>>(emptyList())
    private val onlyFavoritesFilter = MutableStateFlow(false)
    private val isRefreshing = MutableStateFlow(false)
    private val currentCanaryTime = MutableStateFlow(canaryClock.now())
    private val refreshTrigger = MutableStateFlow(0)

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
        if (chosenId == null) {
            null
        } else {
            stations.firstOrNull { it.id == chosenId }
                ?: stationRegistry.getStationById(chosenId)
        }
    }

    val chromeState: StateFlow<BoardChromeState> = combine(
        stationsFlow,
        selectedStationFlow,
        currentCanaryTime,
        searchQuery,
        stationSearchQuery,
        stationSearchResults,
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
        val station = values[1] as StationConfig?
        val now = values[2] as ZonedDateTime
        val query = values[3] as String
        val homeQuery = values[4] as String
        @Suppress("UNCHECKED_CAST")
        val homeResults = values[5] as List<StationSearchResult>
        val refreshing = values[6] as Boolean
        val mode = values[7] as DataSourceMode
        val lastGtfsUpdated = values[8] as ZonedDateTime?
        val lastLiveUpdated = values[9] as ZonedDateTime?
        val syncState = values[10] as GtfsSyncState
        val settings = values[11] as AppSettings
        val favoritesOnly = values[12] as Boolean

        val syncBusy = syncState is GtfsSyncState.Downloading || syncState is GtfsSyncState.Importing
        val isSaved = station == null || stations.any { it.id == station.id }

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
            stationSearchQuery = homeQuery,
            stationSearchResults = homeResults,
            isSelectedStationSaved = isSaved,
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
        if (station == null) {
            flowOf(DepartureBoardUiState.NoStationSelected)
        } else {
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
                        message = throwable.message ?: tr(
                            AppLanguageState.current,
                            "Neočekávaná chyba při načítání odjezdů.",
                            "Unexpected error while loading departures."
                        )
                    )
                )
            }
        }
    }.stateIn(
        scope = activeScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DepartureBoardUiState.NoStationSelected
    )

    init {
        if (enableClockTicker) {
            activeScope.launch {
                while (true) {
                    delay(1_000L)
                    currentCanaryTime.value = canaryClock.now()
                }
            }
        }
    }

    fun onBackToSearch() {
        selectedStationId.value = null
        searchQuery.value = ""
        onlyFavoritesFilter.value = false
        stationSearchQuery.value = ""
        stationSearchResults.value = emptyList()
    }

    fun onStationSearchQueryChange(query: String) {
        stationSearchQuery.value = query
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            stationSearchResults.value = emptyList()
            return
        }
        activeScope.launch {
            val matches = computeHomeSearchResults(trimmed)
            if (stationSearchQuery.value.trim() == trimmed) {
                stationSearchResults.value = matches
            }
        }
    }

    fun onClearStationSearch() {
        stationSearchQuery.value = ""
        stationSearchResults.value = emptyList()
    }

    fun onSubmitStationSearch() {
        val currentResults = stationSearchResults.value
        if (currentResults.isNotEmpty()) {
            onOpenSearchResult(currentResults.first())
            return
        }
        val trimmed = stationSearchQuery.value.trim()
        if (trimmed.isEmpty()) return

        activeScope.launch {
            val matches = computeHomeSearchResults(trimmed)
            stationSearchResults.value = matches
            matches.firstOrNull()?.let { first ->
                onOpenSearchResult(first)
            }
        }
    }

    fun onOpenSearchResult(result: StationSearchResult) {
        when (result) {
            is StationSearchResult.SavedStation -> {
                onSelectStation(result.station.id)
            }

            is StationSearchResult.GtfsGroup -> {
                val group = result.group
                val allStations = stationRegistry.getStations()
                val existing = allStations.firstOrNull { station ->
                    station.id == "custom_${group.primaryStop.stopId}" ||
                        station.titsaStopIds.any { id -> id in group.allStopIds || id in group.allStopCodes }
                }
                if (existing != null) {
                    onSelectStation(existing.id)
                    return
                }

                val allCodes = (group.allStopIds + group.allStopCodes).distinct()
                val subtitle = if (group.isBidirectional) {
                    "TITSA ${group.allStopCodes.joinToString()} · Oba směry"
                } else {
                    "TITSA ${group.allStopCodes.first()} · Vyhledaná zastávka"
                }
                val adHoc = StationConfig(
                    id = "adhoc_${group.primaryStop.stopId}",
                    city = "Vyhledaná zastávka",
                    stationName = group.displayName,
                    titsaStopIds = allCodes,
                    subtitle = subtitle,
                    isCustom = true
                )
                stationRegistry.registerAdHocStation(adHoc)
                selectedStationId.value = adHoc.id
                searchQuery.value = ""
                onlyFavoritesFilter.value = false
                stationSearchQuery.value = ""
                stationSearchResults.value = emptyList()
                onRefreshLive()
            }
        }
    }

    fun onPinSelectedStation() {
        val station = chromeState.value.selectedStation ?: return
        if (chromeState.value.isSelectedStationSaved) return
        val prefsRepo = userPreferencesRepository ?: return

        activeScope.launch {
            val primaryCode = station.titsaStopIds.firstOrNull() ?: station.id.removePrefix("adhoc_")
            val saved = prefsRepo.addCustomStation(
                stopId = primaryCode,
                stopCode = primaryCode,
                stopName = station.stationName,
                extraStopIds = station.titsaStopIds
            )
            selectedStationId.value = saved.id
        }
    }

    fun onSelectStation(stationId: String) {
        val nextStation = stationRegistry.getStationById(stationId) ?: return
        selectedStationId.value = nextStation.id
        searchQuery.value = ""
        onlyFavoritesFilter.value = false
        stationSearchQuery.value = ""
        stationSearchResults.value = emptyList()
        activeScope.launch {
            userPreferencesRepository?.setSelectedStationId(nextStation.id)
        }
        onRefreshLive()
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
            onlyFavoritesFilter.value = false
            _stopSearchResults.value = emptyList()
            onRefreshLive()
        }
    }

    fun onRefreshLive() {
        val activeStationId = selectedStationId.value ?: return
        if (chromeState.value.isRefreshing) return
        activeScope.launch {
            isRefreshing.value = true
            try {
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
                    selectedStationId.value?.let { activeId ->
                        departureRepository.refreshDepartures(activeId)
                    }
                    currentCanaryTime.value = canaryClock.now()
                    refreshTrigger.value += 1
                    val homeQuery = stationSearchQuery.value.trim()
                    if (homeQuery.isNotEmpty()) {
                        stationSearchResults.value = computeHomeSearchResults(homeQuery)
                    }
                } else {
                    val syncState = controller.syncState.value
                    val errorMessage = if (syncState is GtfsSyncState.Error) {
                        syncState.message
                    } else {
                        tr(
                            AppLanguageState.current,
                            "Nepodařilo se stáhnout jízdní řády TITSA.",
                            "Failed to download TITSA timetables."
                        )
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

    private suspend fun computeHomeSearchResults(trimmedQuery: String): List<StationSearchResult> {
        val savedMatches = stationRegistry.getStations()
            .filter { station ->
                matchesTokens(station.stationName, trimmedQuery) ||
                    matchesTokens(station.city, trimmedQuery) ||
                    station.titsaStopIds.any { it.contains(trimmedQuery, ignoreCase = true) }
            }
            .map { StationSearchResult.SavedStation(it) }

        val dao = gtfsDao
        if (dao == null || trimmedQuery.length < 2) {
            return savedMatches
        }

        val savedIds = savedMatches
            .flatMap { it.station.titsaStopIds }
            .toSet()

        val gtfsGroups = withContext(Dispatchers.IO) {
            val allStops = dao.getAllStops()
            StopGroupingHelper.searchAndGroupStops(
                allStops = allStops,
                query = trimmedQuery,
                limit = 30
            )
        }

        val uniqueGtfsResults = gtfsGroups
            .filter { group ->
                group.allStopIds.none { it in savedIds } &&
                    group.allStopCodes.none { it in savedIds }
            }
            .map { StationSearchResult.GtfsGroup(it) }

        return savedMatches + uniqueGtfsResults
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
            val lang = AppLanguageState.current
            val reason = if (isMissingGtfs) {
                tr(
                    lang,
                    "V lokální databázi zatím nejsou staženy oficiální jízdní řády TITSA (GTFS). Stáhněte je jedním kliknutím pro plně offline odjezdy.",
                    "Official TITSA timetables (GTFS) are not downloaded in the local database yet. Download them with one tap for full offline departures."
                )
            } else {
                tr(
                    lang,
                    "Pro stanici ${station.stationName} (${station.city}) nyní nejsou k dispozici žádné další odjezdy.",
                    "No more departures are currently available for ${station.stationName} (${station.city})."
                )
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
                matchesTokens(departure.lineNumber, query) ||
                    matchesTokens(departure.destination, query) ||
                    departure.tags.any { matchesTokens(it.label, query) }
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
        return BoardChromeState(
            stations = stationRegistry.getStations(),
            selectedStation = null,
            currentCanaryTime = initialNow,
            currentCanaryTimeFormatted = initialNow.format(SystemCanaryClock.TIME_SECONDS_FORMATTER),
            currentCanaryDateFormatted = initialNow.format(SystemCanaryClock.DATE_FORMATTER),
            dataSourceMode = departureRepository.dataSourceMode,
            gtfsLastUpdatedFormatted = null,
            lastLiveUpdatedFormatted = null,
            gtfsSyncState = GtfsSyncState.Idle,
            searchQuery = "",
            stationSearchQuery = "",
            stationSearchResults = emptyList(),
            isSelectedStationSaved = true,
            isRefreshing = false
        )
    }

    private fun matchesTokens(target: String, query: String): Boolean {
        val normalizedTarget = normalizeText(target)
        val normalizedQuery = normalizeText(query)
        if (normalizedQuery.isEmpty()) return true
        if (normalizedTarget.contains(normalizedQuery)) return true
        val tokens = normalizedQuery.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        return tokens.isNotEmpty() && tokens.all { token -> normalizedTarget.contains(token) }
    }

    private fun normalizeText(input: String): String {
        val trimmed = input.trim().lowercase()
        val decomposed = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
        return WHITESPACE_REGEX.replace(DIACRITICS_REGEX.replace(decomposed, ""), " ").trim()
    }

    companion object {
        private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
        private val WHITESPACE_REGEX = Regex("\\s+")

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
