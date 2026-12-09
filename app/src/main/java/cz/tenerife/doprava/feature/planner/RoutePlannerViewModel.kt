package cz.tenerife.doprava.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.AppSettings
import cz.tenerife.doprava.core.model.WalkingMapApp
import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.data.gtfs.GtfsSyncController
import cz.tenerife.doprava.data.gtfs.GtfsSyncState
import cz.tenerife.doprava.data.local.gtfs.GtfsDao
import cz.tenerife.doprava.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

class RoutePlannerViewModel(
    private val routePlannerRepository: GtfsRoutePlannerRepository,
    private val gtfsDao: GtfsDao,
    private val gtfsSyncController: GtfsSyncController?,
    private val userPreferencesRepository: UserPreferencesRepository?,
    private val canaryClock: CanaryClock,
    initialOriginStationId: String? = null,
    coroutineScopeOverride: CoroutineScope? = null,
    enableClockTicker: Boolean = true
) : ViewModel() {

    private val activeScope: CoroutineScope = coroutineScopeOverride ?: viewModelScope
    private var suggestionJob: Job? = null
    private var searchJob: Job? = null

    private val initialNow = canaryClock.now()

    private val _uiState = MutableStateFlow(
        RoutePlannerUiState(
            effectiveSearchTime = initialNow,
            currentCanaryTime = initialNow
        )
    )
    val uiState: StateFlow<RoutePlannerUiState> = _uiState.asStateFlow()

    init {
        if (enableClockTicker) {
            activeScope.launch {
                while (true) {
                    val now = canaryClock.now()
                    _uiState.update { state ->
                        state.copy(
                            currentCanaryTime = now,
                            effectiveSearchTime = resolveSearchTime(
                                now = now,
                                preset = state.timePreset,
                                custom = state.customDepartureTime
                            )
                        )
                    }
                    delay(15_000L)
                }
            }
        }

        activeScope.launch {
            gtfsDao.observeMetadata().collect { meta ->
                val hasData = meta != null
                _uiState.update { it.copy(hasGtfsData = hasData) }
                refreshSuggestionsForActiveField()
                val cur = _uiState.value
                if (hasData && cur.selectedOrigin != null && cur.selectedDestination != null) {
                    onSearchRoute()
                }
            }
        }

        if (gtfsSyncController != null) {
            activeScope.launch {
                gtfsSyncController.syncState.collect { syncState ->
                    _uiState.update { it.copy(gtfsSyncState = syncState) }
                }
            }
        }

        if (userPreferencesRepository != null) {
            activeScope.launch {
                userPreferencesRepository.settingsFlow.collect { settings: AppSettings ->
                    _uiState.update { it.copy(preferredWalkingApp = settings.walkingMapApp) }
                }
            }
        }

        activeScope.launch {
            if (!initialOriginStationId.isNullOrBlank()) {
                val resolved = routePlannerRepository.resolveStationSelection(initialOriginStationId)
                if (resolved != null) {
                    _uiState.update { state ->
                        state.copy(
                            selectedOrigin = resolved,
                            originQuery = resolved.displayName,
                            activeField = ActivePlannerField.DESTINATION
                        )
                    }
                    loadSuggestions("")
                    return@launch
                }
            }
            _uiState.update { it.copy(activeField = ActivePlannerField.ORIGIN) }
            loadSuggestions("")
        }
    }

    fun onOriginQueryChange(query: String) {
        _uiState.update { state ->
            val keepSelection = state.selectedOrigin?.displayName == query
            state.copy(
                originQuery = query,
                selectedOrigin = if (keepSelection) state.selectedOrigin else null,
                activeField = ActivePlannerField.ORIGIN,
                planState = if (keepSelection) state.planState else RoutePlanContentState.Idle
            )
        }
        loadSuggestions(query)
    }

    fun onDestinationQueryChange(query: String) {
        _uiState.update { state ->
            val keepSelection = state.selectedDestination?.displayName == query
            state.copy(
                destinationQuery = query,
                selectedDestination = if (keepSelection) state.selectedDestination else null,
                activeField = ActivePlannerField.DESTINATION,
                planState = if (keepSelection) state.planState else RoutePlanContentState.Idle
            )
        }
        loadSuggestions(query)
    }

    fun onFocusField(field: ActivePlannerField) {
        _uiState.update { it.copy(activeField = field) }
        refreshSuggestionsForActiveField()
    }

    fun onClearOrigin() {
        _uiState.update {
            it.copy(
                originQuery = "",
                selectedOrigin = null,
                activeField = ActivePlannerField.ORIGIN,
                planState = RoutePlanContentState.Idle
            )
        }
        loadSuggestions("")
    }

    fun onClearDestination() {
        _uiState.update {
            it.copy(
                destinationQuery = "",
                selectedDestination = null,
                activeField = ActivePlannerField.DESTINATION,
                planState = RoutePlanContentState.Idle
            )
        }
        loadSuggestions("")
    }

    fun onSelectStopSuggestion(stop: PlannerStopSelection) {
        val currentField = _uiState.value.activeField
        when (currentField) {
            ActivePlannerField.DESTINATION -> {
                _uiState.update { state ->
                    val nextField = if (state.selectedOrigin == null) {
                        ActivePlannerField.ORIGIN
                    } else {
                        ActivePlannerField.NONE
                    }
                    state.copy(
                        selectedDestination = stop,
                        destinationQuery = stop.displayName,
                        activeField = nextField
                    )
                }
            }

            ActivePlannerField.ORIGIN, ActivePlannerField.NONE -> {
                _uiState.update { state ->
                    val nextField = if (state.selectedDestination == null) {
                        ActivePlannerField.DESTINATION
                    } else {
                        ActivePlannerField.NONE
                    }
                    state.copy(
                        selectedOrigin = stop,
                        originQuery = stop.displayName,
                        activeField = nextField
                    )
                }
            }
        }

        val updated = _uiState.value
        if (updated.activeField != ActivePlannerField.NONE) {
            refreshSuggestionsForActiveField()
        }
        if (updated.selectedOrigin != null && updated.selectedDestination != null) {
            onSearchRoute()
        }
    }

    fun onSwapEndpoints() {
        _uiState.update { state ->
            state.copy(
                selectedOrigin = state.selectedDestination,
                originQuery = state.destinationQuery,
                selectedDestination = state.selectedOrigin,
                destinationQuery = state.originQuery,
                activeField = ActivePlannerField.NONE
            )
        }
        val state = _uiState.value
        if (state.selectedOrigin != null && state.selectedDestination != null) {
            onSearchRoute()
        }
    }

    fun onSelectTimePreset(preset: DepartureTimePreset) {
        val now = canaryClock.now()
        _uiState.update { state ->
            state.copy(
                timePreset = preset,
                currentCanaryTime = now,
                effectiveSearchTime = resolveSearchTime(now, preset, state.customDepartureTime)
            )
        }
        val state = _uiState.value
        if (state.selectedOrigin != null && state.selectedDestination != null && state.hasGtfsData) {
            onSearchRoute()
        }
    }

    fun onSetCustomDepartureTime(isTomorrow: Boolean, hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val custom = CustomDepartureTime(
            isTomorrow = isTomorrow,
            hour = safeHour,
            minute = safeMinute
        )
        val now = canaryClock.now()
        _uiState.update { state ->
            state.copy(
                timePreset = DepartureTimePreset.CUSTOM,
                customDepartureTime = custom,
                currentCanaryTime = now,
                effectiveSearchTime = resolveSearchTime(now, DepartureTimePreset.CUSTOM, custom)
            )
        }
        val state = _uiState.value
        if (state.selectedOrigin != null && state.selectedDestination != null && state.hasGtfsData) {
            onSearchRoute()
        }
    }

    fun onSearchTomorrowMorning() {
        onSelectTimePreset(DepartureTimePreset.TOMORROW_MORNING)
    }

    fun onSearchRoute() {
        val state = _uiState.value
        val origin = state.selectedOrigin ?: return
        val destination = state.selectedDestination ?: return

        if (origin.key == destination.key || origin.stopIds.intersect(destination.stopIds.toSet()).isNotEmpty()) {
            val lang = AppLanguageState.current
            _uiState.update {
                it.copy(
                    activeField = ActivePlannerField.NONE,
                    planState = RoutePlanContentState.Empty(
                        message = tr(
                            lang,
                            "Výchozí a cílová zastávka jsou stejné. Zvolte jiný cíl.",
                            "Origin and destination stops are the same. Choose a different destination."
                        )
                    )
                )
            }
            return
        }

        if (!state.hasGtfsData) {
            val lang = AppLanguageState.current
            _uiState.update {
                it.copy(
                    activeField = ActivePlannerField.NONE,
                    planState = RoutePlanContentState.Empty(
                        message = tr(
                            lang,
                            "Pro vyhledání tras s přestupy nejprve stáhněte offline jízdní řády GTFS.",
                            "Download offline GTFS timetables first to search routes with transfers."
                        )
                    )
                )
            }
            return
        }

        val now = canaryClock.now()
        val searchTime = resolveSearchTime(now, state.timePreset, state.customDepartureTime)

        searchJob?.cancel()
        searchJob = activeScope.launch {
            _uiState.update {
                it.copy(
                    activeField = ActivePlannerField.NONE,
                    currentCanaryTime = now,
                    effectiveSearchTime = searchTime,
                    planState = RoutePlanContentState.Loading
                )
            }
            try {
                val result = routePlannerRepository.planRoute(
                    origin = origin,
                    destination = destination,
                    searchDateTime = searchTime
                )
                val lang = AppLanguageState.current
                val nextPlanState = when {
                    !result.hasGtfsData -> RoutePlanContentState.Empty(
                        message = tr(
                            lang,
                            "Jízdní řády GTFS nejsou staženy.",
                            "GTFS timetables are not downloaded yet."
                        )
                    )

                    result.itineraries.isEmpty() -> RoutePlanContentState.Empty(
                        message = tr(
                            lang,
                            "Pro zvolený čas nebyla nalezena žádná přímá ani přestupní trasa (max. 2 přestupy). Zkuste jiný čas odjezdu.",
                            "No direct or transfer route (up to 2 transfers) was found for this time. Try another departure time."
                        ),
                        canTryTomorrow = state.timePreset != DepartureTimePreset.TOMORROW_MORNING
                    )

                    else -> RoutePlanContentState.Success(
                        itineraries = result.itineraries,
                        selectedItineraryId = result.itineraries.first().id,
                        expandedLegKeys = emptySet()
                    )
                }
                _uiState.update { it.copy(planState = nextPlanState) }
            } catch (t: Throwable) {
                val lang = AppLanguageState.current
                _uiState.update {
                    it.copy(
                        planState = RoutePlanContentState.Error(
                            message = t.message ?: tr(
                                lang,
                                "Nepodařilo se naplánovat trasu.",
                                "Failed to plan route."
                            )
                        )
                    )
                }
            }
        }
    }

    fun onSelectItinerary(itineraryId: String) {
        _uiState.update { state ->
            val current = state.planState as? RoutePlanContentState.Success ?: return@update state
            state.copy(
                planState = current.copy(selectedItineraryId = itineraryId)
            )
        }
    }

    fun onToggleLegStopsExpanded(legKey: String) {
        _uiState.update { state ->
            val current = state.planState as? RoutePlanContentState.Success ?: return@update state
            val updated = if (legKey in current.expandedLegKeys) {
                current.expandedLegKeys - legKey
            } else {
                current.expandedLegKeys + legKey
            }
            state.copy(planState = current.copy(expandedLegKeys = updated))
        }
    }

    fun onSelectPreferredWalkingApp(app: WalkingMapApp) {
        _uiState.update { it.copy(preferredWalkingApp = app) }
        activeScope.launch {
            userPreferencesRepository?.setWalkingMapApp(app)
        }
    }

    fun onSyncGtfs() {
        val controller = gtfsSyncController ?: return
        activeScope.launch {
            controller.syncGtfs()
        }
    }

    private fun refreshSuggestionsForActiveField() {
        val state = _uiState.value
        when (state.activeField) {
            ActivePlannerField.ORIGIN -> loadSuggestions(state.originQuery)
            ActivePlannerField.DESTINATION -> loadSuggestions(state.destinationQuery)
            ActivePlannerField.NONE -> Unit
        }
    }

    private fun loadSuggestions(query: String) {
        suggestionJob?.cancel()
        suggestionJob = activeScope.launch {
            val suggestions = routePlannerRepository.searchStops(query = query, limit = 25)
            _uiState.update { it.copy(stopSuggestions = suggestions) }
        }
    }

    private fun resolveSearchTime(
        now: ZonedDateTime,
        preset: DepartureTimePreset,
        custom: CustomDepartureTime
    ): ZonedDateTime {
        return when (preset) {
            DepartureTimePreset.NOW -> now
            DepartureTimePreset.PLUS_30M -> now.plusMinutes(30)
            DepartureTimePreset.PLUS_60M -> now.plusHours(1)
            DepartureTimePreset.TOMORROW_MORNING -> now
                .toLocalDate()
                .plusDays(1)
                .atTime(8, 0)
                .atZone(canaryClock.zoneId)

            DepartureTimePreset.CUSTOM -> now
                .toLocalDate()
                .plusDays(if (custom.isTomorrow) 1L else 0L)
                .atTime(custom.hour, custom.minute)
                .atZone(canaryClock.zoneId)
        }
    }

    companion object {
        fun factory(
            routePlannerRepository: GtfsRoutePlannerRepository,
            gtfsDao: GtfsDao,
            gtfsSyncController: GtfsSyncController?,
            userPreferencesRepository: UserPreferencesRepository?,
            canaryClock: CanaryClock,
            initialOriginStationId: String? = null
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return RoutePlannerViewModel(
                        routePlannerRepository = routePlannerRepository,
                        gtfsDao = gtfsDao,
                        gtfsSyncController = gtfsSyncController,
                        userPreferencesRepository = userPreferencesRepository,
                        canaryClock = canaryClock,
                        initialOriginStationId = initialOriginStationId
                    ) as T
                }
            }
        }
    }
}
