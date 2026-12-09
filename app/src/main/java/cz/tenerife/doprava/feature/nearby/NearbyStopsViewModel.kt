package cz.tenerife.doprava.feature.nearby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.WalkingMapApp
import cz.tenerife.doprava.data.local.gtfs.GtfsDao
import cz.tenerife.doprava.data.location.DeviceLocationProvider
import cz.tenerife.doprava.data.location.GeoPoint
import cz.tenerife.doprava.data.location.LocationResult
import cz.tenerife.doprava.data.location.TenerifeGeoHelper
import cz.tenerife.doprava.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NearbyStopsViewModel(
    private val deviceLocationProvider: DeviceLocationProvider,
    private val repository: NearbyStopsRepository,
    private val userPreferencesRepository: UserPreferencesRepository? = null,
    coroutineScopeOverride: CoroutineScope? = null
) : ViewModel() {

    private val activeScope: CoroutineScope = coroutineScopeOverride ?: viewModelScope
    private val _uiState = MutableStateFlow(NearbyStopsUiState())
    val uiState: StateFlow<NearbyStopsUiState> = _uiState.asStateFlow()

    init {
        userPreferencesRepository?.let { prefsRepo ->
            activeScope.launch {
                prefsRepo.settingsFlow.collectLatest { settings ->
                    _uiState.update { it.copy(preferredWalkingMapApp = settings.walkingMapApp) }
                }
            }
        }
    }

    fun hasLocationPermission(): Boolean = deviceLocationProvider.hasLocationPermission()

    fun onPermissionDenied() {
        _uiState.update {
            it.copy(
                status = NearbyStopsStatus.PermissionRequired,
                expandedStopId = null,
                selectedRouteKey = null,
                isDiagramFullScreen = false
            )
        }
    }

    fun onRequestMyLocation() {
        if (!deviceLocationProvider.hasLocationPermission()) {
            onPermissionDenied()
            return
        }

        _uiState.update {
            it.copy(
                status = NearbyStopsStatus.Locating,
                expandedStopId = null,
                selectedRouteKey = null,
                isDiagramFullScreen = false
            )
        }

        activeScope.launch {
            when (val locationResult = deviceLocationProvider.getCurrentLocation()) {
                is LocationResult.PermissionDenied -> {
                    _uiState.update { it.copy(status = NearbyStopsStatus.PermissionRequired) }
                }

                is LocationResult.LocationDisabled -> {
                    _uiState.update { it.copy(status = NearbyStopsStatus.LocationDisabled) }
                }

                is LocationResult.Unavailable -> {
                    _uiState.update {
                        it.copy(
                            status = NearbyStopsStatus.Error(
                                tr(
                                    AppLanguageState.current,
                                    "Nepodařilo se získat aktuální GPS polohu. Můžete vyzkoušet náhodnou polohu na Tenerife v režimu Demo.",
                                    "Could not obtain current GPS location. You can try a random Tenerife location in Demo mode."
                                )
                            )
                        )
                    }
                }

                is LocationResult.Success -> {
                    val point = locationResult.point
                    if (!TenerifeGeoHelper.isOnTenerife(point)) {
                        _uiState.update {
                            it.copy(
                                status = NearbyStopsStatus.OutsideTenerife(
                                    userPoint = point,
                                    distanceToTenerifeKm = TenerifeGeoHelper.distanceToTenerifeKm(point)
                                )
                            )
                        }
                    } else {
                        loadNearestStopsForPoint(
                            point = point,
                            mode = NearbyLocationMode.REAL_TENERIFE
                        )
                    }
                }
            }
        }
    }

    fun onStartDemoMode() {
        val previousPoint = (_uiState.value.status as? NearbyStopsStatus.Ready)
            ?.takeIf { it.mode == NearbyLocationMode.DEMO_RANDOM }
            ?.currentPoint

        _uiState.update {
            it.copy(
                status = NearbyStopsStatus.Locating,
                expandedStopId = null,
                selectedRouteKey = null,
                isDiagramFullScreen = false
            )
        }

        activeScope.launch {
            runCatching {
                val demoPoint = repository.pickRandomDemoPoint(previousPoint)
                loadNearestStopsForPoint(
                    point = demoPoint,
                    mode = NearbyLocationMode.DEMO_RANDOM
                )
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        status = NearbyStopsStatus.Error(
                            error.message ?: tr(
                                AppLanguageState.current,
                                "Nepodařilo se připravit demo polohu na Tenerife.",
                                "Could not prepare demo location on Tenerife."
                            )
                        )
                    )
                }
            }
        }
    }

    fun onToggleStopExpanded(stopId: String) {
        val currentState = _uiState.value
        val ready = currentState.status as? NearbyStopsStatus.Ready ?: return

        if (currentState.expandedStopId == stopId) {
            _uiState.update {
                it.copy(
                    expandedStopId = null,
                    selectedRouteKey = null,
                    isDiagramFullScreen = false
                )
            }
            return
        }

        val targetStop = ready.stops.firstOrNull { it.primaryStopId == stopId } ?: return
        if (targetStop.routesLoaded) {
            _uiState.update {
                it.copy(
                    expandedStopId = stopId,
                    selectedRouteKey = null,
                    isDiagramFullScreen = false
                )
            }
            return
        }

        val updatedStopsLoading = ready.stops.map { stop ->
            if (stop.primaryStopId == stopId) {
                stop.copy(isLoadingRoutes = true)
            } else {
                stop
            }
        }
        _uiState.update {
            it.copy(
                status = ready.copy(stops = updatedStopsLoading),
                expandedStopId = stopId,
                selectedRouteKey = null,
                isDiagramFullScreen = false
            )
        }

        activeScope.launch {
            val loadedRoutes = runCatching {
                repository.loadReachableRoutes(
                    stop = targetStop,
                    isOfflineFallback = ready.isOfflineFallback
                )
            }.getOrDefault(emptyList())

            _uiState.update { latest ->
                val latestReady = latest.status as? NearbyStopsStatus.Ready ?: return@update latest
                val refreshedStops = latestReady.stops.map { stop ->
                    if (stop.primaryStopId == stopId) {
                        stop.copy(
                            reachableRoutes = loadedRoutes,
                            isLoadingRoutes = false,
                            routesLoaded = true
                        )
                    } else {
                        stop
                    }
                }
                latest.copy(status = latestReady.copy(stops = refreshedStops))
            }
        }
    }

    fun onSelectRouteFilter(routeKey: String?) {
        _uiState.update { current ->
            val next = if (current.selectedRouteKey == routeKey) null else routeKey
            current.copy(selectedRouteKey = next)
        }
    }

    fun onOpenDiagramFullScreen() {
        _uiState.update { it.copy(isDiagramFullScreen = true) }
    }

    fun onCloseDiagramFullScreen() {
        _uiState.update { it.copy(isDiagramFullScreen = false) }
    }

    fun onSelectWalkingMapApp(app: WalkingMapApp) {
        _uiState.update { it.copy(preferredWalkingMapApp = app) }
        userPreferencesRepository?.let { prefsRepo ->
            activeScope.launch {
                prefsRepo.setWalkingMapApp(app)
            }
        }
    }

    private suspend fun loadNearestStopsForPoint(
        point: GeoPoint,
        mode: NearbyLocationMode
    ) {
        val lookup = repository.findNearestStops(origin = point, limit = 3)
        if (lookup.stops.isEmpty()) {
            _uiState.update {
                it.copy(
                    status = NearbyStopsStatus.Error(
                        tr(
                            AppLanguageState.current,
                            "V okolí zvolené polohy nebyly nalezeny žádné odjíždějící autobusové zastávky.",
                            "No departing bus stops were found near the selected location."
                        )
                    )
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                status = NearbyStopsStatus.Ready(
                    mode = mode,
                    currentPoint = point,
                    areaLabel = lookup.areaLabel,
                    stops = lookup.stops,
                    isOfflineFallback = lookup.isOfflineFallback
                ),
                expandedStopId = null,
                selectedRouteKey = null,
                isDiagramFullScreen = false
            )
        }
    }

    companion object {
        fun factory(
            deviceLocationProvider: DeviceLocationProvider,
            gtfsDao: GtfsDao,
            userPreferencesRepository: UserPreferencesRepository? = null
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NearbyStopsViewModel(
                    deviceLocationProvider = deviceLocationProvider,
                    repository = NearbyStopsRepository(gtfsDao = gtfsDao),
                    userPreferencesRepository = userPreferencesRepository
                ) as T
            }
        }
    }
}
