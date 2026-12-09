package cz.tenerife.doprava.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.Departure
import cz.tenerife.doprava.core.model.DepartureDetail
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.domain.repository.DepartureRepository
import cz.tenerife.doprava.domain.repository.UserPreferencesRepository
import cz.tenerife.doprava.domain.station.StationRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DepartureDetailViewModel(
    private val stationId: String,
    private val departureId: String,
    private val stationRegistry: StationRegistry,
    private val departureRepository: DepartureRepository,
    private val canaryClock: CanaryClock,
    private val userPreferencesRepository: UserPreferencesRepository? = null,
    coroutineScopeOverride: CoroutineScope? = null,
    enableClockTicker: Boolean = true
) : ViewModel() {

    private val activeScope: CoroutineScope = coroutineScopeOverride ?: viewModelScope
    private val _uiState = MutableStateFlow<DepartureDetailUiState>(DepartureDetailUiState.Loading)
    val uiState: StateFlow<DepartureDetailUiState> = _uiState.asStateFlow()

    private var loadedStation: StationConfig? = null
    private var loadedDeparture: Departure? = null
    private var selectedTripId: String = departureId
    private var isLineFavorite: Boolean = false

    init {
        loadDetail()
        userPreferencesRepository?.let { prefsRepo ->
            activeScope.launch {
                prefsRepo.settingsFlow.collectLatest { settings ->
                    val currentDeparture = loadedDeparture
                    if (currentDeparture != null) {
                        isLineFavorite = settings.isLineFavorite(currentDeparture.lineNumber)
                        emitActiveDetail()
                    }
                }
            }
        }
        if (enableClockTicker) {
            activeScope.launch {
                while (true) {
                    delay(1_000L)
                    val currentState = _uiState.value
                    if (currentState is DepartureDetailUiState.Success) {
                        _uiState.value = currentState.copy(currentCanaryTime = canaryClock.now())
                    }
                }
            }
        }
    }

    fun loadDetail() {
        activeScope.launch {
            _uiState.value = DepartureDetailUiState.Loading
            try {
                val station = stationRegistry.getStationById(stationId)
                if (station == null) {
                    _uiState.value = DepartureDetailUiState.Empty(
                        message = tr(
                            AppLanguageState.current,
                            "Stanice nebyla v registru nalezena.",
                            "Station was not found in the registry."
                        )
                    )
                    return@launch
                }

                val departure = departureRepository.getDepartureById(stationId, departureId)
                if (departure == null) {
                    _uiState.value = DepartureDetailUiState.Empty(
                        message = tr(
                            AppLanguageState.current,
                            "Vybraný spoj už není v aktuální nabídce odjezdů.",
                            "The selected trip is no longer in the current departure list."
                        )
                    )
                    return@launch
                }

                loadedStation = station
                loadedDeparture = departure
                if (selectedTripId != departure.id &&
                    departure.upcomingTrips.none { it.tripId == selectedTripId }
                ) {
                    selectedTripId = departure.id
                }
                emitActiveDetail()
            } catch (e: Exception) {
                _uiState.value = DepartureDetailUiState.Error(
                    message = e.message ?: tr(
                        AppLanguageState.current,
                        "Chyba při načítání detailu spoje.",
                        "Error while loading trip details."
                    )
                )
            }
        }
    }

    fun onToggleFavoriteLine() {
        val prefsRepo = userPreferencesRepository ?: return
        val lineNumber = loadedDeparture?.lineNumber ?: return
        activeScope.launch {
            prefsRepo.toggleFavoriteLine(lineNumber)
        }
    }

    fun onSelectUpcomingTrip(tripId: String) {
        if (selectedTripId == tripId) return
        val departure = loadedDeparture ?: return
        val exists = departure.id == tripId || departure.upcomingTrips.any { it.tripId == tripId }
        if (!exists) return
        selectedTripId = tripId
        emitActiveDetail()
    }

    fun onSelectOriginalTrip() {
        val departure = loadedDeparture ?: return
        if (selectedTripId == departure.id) return
        selectedTripId = departure.id
        emitActiveDetail()
    }

    private fun emitActiveDetail() {
        val station = loadedStation ?: return
        val baseDeparture = loadedDeparture ?: return
        val departure = baseDeparture.copy(isFavorite = isLineFavorite)
        val selectedUpcoming = departure.upcomingTrips.firstOrNull { it.tripId == selectedTripId }

        val detail = if (selectedUpcoming != null) {
            DepartureDetail(
                station = station,
                departure = departure,
                activeTripId = selectedUpcoming.tripId,
                activeScheduledDeparture = selectedUpcoming.scheduledDeparture,
                activeDelayMinutes = selectedUpcoming.delayMinutes,
                activeStops = selectedUpcoming.stops,
                upcomingTrips = departure.upcomingTrips,
                activeTravelDurationMinutes = selectedUpcoming.travelDurationMinutes
                    ?: departure.travelDurationMinutes,
                activePlatformLabel = selectedUpcoming.platformLabel
                    ?: departure.platformLabel,
                activeDestination = selectedUpcoming.destination
                    ?: departure.destination,
                activeDayNote = selectedUpcoming.dayNote,
                isLastTripOfDay = departure.isLastTripOfDay,
                activeIsLiveTracked = selectedUpcoming.isLiveTracked
            )
        } else {
            DepartureDetail(
                station = station,
                departure = departure,
                activeTripId = departure.id,
                activeScheduledDeparture = departure.scheduledDeparture,
                activeDelayMinutes = departure.delayMinutes,
                activeStops = departure.stops,
                upcomingTrips = departure.upcomingTrips,
                activeTravelDurationMinutes = departure.travelDurationMinutes,
                activePlatformLabel = departure.platformLabel,
                activeDestination = departure.destination,
                activeDayNote = null,
                isLastTripOfDay = departure.isLastTripOfDay,
                activeIsLiveTracked = departure.isLiveTracked
            )
        }

        _uiState.value = DepartureDetailUiState.Success(
            detail = detail,
            currentCanaryTime = canaryClock.now()
        )
    }

    companion object {
        fun factory(
            stationId: String,
            departureId: String,
            stationRegistry: StationRegistry,
            departureRepository: DepartureRepository,
            canaryClock: CanaryClock,
            userPreferencesRepository: UserPreferencesRepository? = null
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DepartureDetailViewModel(
                    stationId = stationId,
                    departureId = departureId,
                    stationRegistry = stationRegistry,
                    departureRepository = departureRepository,
                    canaryClock = canaryClock,
                    userPreferencesRepository = userPreferencesRepository
                ) as T
            }
        }
    }
}
