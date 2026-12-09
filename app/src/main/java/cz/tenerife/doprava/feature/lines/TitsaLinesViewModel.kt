package cz.tenerife.doprava.feature.lines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.data.gtfs.GtfsTimeParser
import cz.tenerife.doprava.data.local.gtfs.GtfsDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TitsaLinesViewModel(
    private val gtfsDao: GtfsDao,
    coroutineScopeOverride: CoroutineScope? = null
) : ViewModel() {

    private val activeScope: CoroutineScope = coroutineScopeOverride ?: viewModelScope
    private val _uiState = MutableStateFlow(TitsaLinesUiState())
    val uiState: StateFlow<TitsaLinesUiState> = _uiState.asStateFlow()

    init {
        loadBusRoutes()
    }

    private fun loadBusRoutes() {
        activeScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                gtfsDao.getBusRoutes()
                    .filter { route ->
                        TitsaBusLineFilter.isBusRoute(
                            routeType = route.routeType,
                            shortName = route.routeShortName,
                            longName = route.routeLongName
                        )
                    }
                    .map { route ->
                        val short = route.routeShortName.ifBlank { route.routeId }.trim()
                        BusRouteSummary(
                            routeId = route.routeId,
                            shortName = short,
                            longName = route.routeLongName.trim().ifEmpty {
                                "${tr(AppLanguageState.current, "Linka", "Line")} $short"
                            },
                            colorHex = GtfsTimeParser.parseRouteColor(route.routeColor, short),
                            fromGtfs = true
                        )
                    }
                    .sortedWith(
                        compareBy<BusRouteSummary>(
                            { TitsaBusLineFilter.naturalRouteSortKey(it.shortName).first },
                            { TitsaBusLineFilter.naturalRouteSortKey(it.shortName).second }
                        )
                    )
            }

            if (loaded.isNotEmpty()) {
                _uiState.update {
                    it.copy(
                        hasGtfsData = true,
                        busRoutes = loaded
                    )
                }
            }
        }
    }

    fun onSelectTab(tab: TitsaLinesTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun onSelectCorridor(corridorId: String?) {
        _uiState.update { current ->
            val next = if (current.selectedCorridorId == corridorId) null else corridorId
            current.copy(selectedCorridorId = next)
        }
    }

    fun onSelectNode(nodeId: String) {
        _uiState.update { it.copy(selectedNodeId = nodeId) }
    }

    fun onOpenIslandMapFullScreen() {
        _uiState.update { it.copy(isIslandMapFullScreen = true) }
    }

    fun onCloseIslandMapFullScreen() {
        _uiState.update { it.copy(isIslandMapFullScreen = false) }
    }

    fun onRouteSearchQueryChange(query: String) {
        _uiState.update { it.copy(routeSearchQuery = query) }
    }

    fun onClearRouteSearch() {
        _uiState.update { it.copy(routeSearchQuery = "") }
    }

    fun onToggleOnlyTransferStopsOnRoute() {
        _uiState.update { it.copy(onlyTransferStopsOnRoute = !it.onlyTransferStopsOnRoute) }
    }

    fun onSelectRoute(routeId: String) {
        val current = _uiState.value
        if (current.selectedRouteId == routeId) {
            _uiState.update {
                it.copy(
                    selectedRouteId = null,
                    selectedRouteStops = emptyList(),
                    isLoadingRouteStops = false,
                    onlyTransferStopsOnRoute = false
                )
            }
            return
        }

        val route = current.busRoutes.firstOrNull { it.routeId == routeId } ?: return
        if (!route.fromGtfs) {
            _uiState.update {
                it.copy(
                    selectedRouteId = routeId,
                    selectedRouteStops = emptyList(),
                    isLoadingRouteStops = false,
                    onlyTransferStopsOnRoute = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                selectedRouteId = routeId,
                selectedRouteStops = emptyList(),
                isLoadingRouteStops = true,
                onlyTransferStopsOnRoute = false
            )
        }

        activeScope.launch {
            val diagramStops = withContext(Dispatchers.IO) {
                val tripId = gtfsDao.getLongestTripIdForRoute(routeId) ?: return@withContext emptyList()
                gtfsDao.getFullTripStops(tripId).map { stop ->
                    val name = stop.stopName.ifBlank { stop.stopCode ?: stop.stopId }
                    RouteDiagramStop(
                        stopId = stop.stopId,
                        stopCode = stop.stopCode?.takeIf { it.isNotBlank() } ?: stop.stopId,
                        name = name,
                        isTransferHub = TitsaBusLineFilter.isTransferStopName(name),
                        platformCode = stop.platformCode?.takeIf { it.isNotBlank() },
                        sequence = stop.stopSequence,
                        latitude = stop.stopLat,
                        longitude = stop.stopLon
                    )
                }
            }

            if (_uiState.value.selectedRouteId == routeId) {
                _uiState.update {
                    it.copy(
                        selectedRouteStops = diagramStops,
                        isLoadingRouteStops = false
                    )
                }
            }
        }
    }

    fun onClearSelectedRoute() {
        _uiState.update {
            it.copy(
                selectedRouteId = null,
                selectedRouteStops = emptyList(),
                isLoadingRouteStops = false,
                onlyTransferStopsOnRoute = false
            )
        }
    }

    fun onOpenLineFromDiagram(lineNumber: String) {
        val targetKey = TitsaBusLineFilter.normalizeLineKey(lineNumber)
        val matched = _uiState.value.busRoutes.firstOrNull { route ->
            TitsaBusLineFilter.normalizeLineKey(route.shortName) == targetKey
        }
        _uiState.update {
            it.copy(
                activeTab = TitsaLinesTab.ROUTE_LIST,
                isIslandMapFullScreen = false,
                routeSearchQuery = lineNumber
            )
        }
        if (matched != null) {
            if (_uiState.value.selectedRouteId != matched.routeId) {
                onSelectRoute(matched.routeId)
            }
        }
    }

    companion object {
        fun factory(gtfsDao: GtfsDao): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TitsaLinesViewModel(gtfsDao = gtfsDao) as T
                }
            }
    }
}
