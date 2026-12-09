package cz.tenerife.doprava.feature.lines

import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.i18n.tr

enum class TitsaLinesTab(val label: String) {
    ISLAND_DIAGRAM("Diagram ostrova"),
    ROUTE_LIST("Seznam linek");

    fun localizedLabel(lang: AppLanguage = AppLanguage.CS): String = when (this) {
        ISLAND_DIAGRAM -> tr(lang, "Diagram ostrova", "Island diagram")
        ROUTE_LIST -> tr(lang, "Seznam linek", "Line directory")
    }
}

data class TitsaLinesUiState(
    val activeTab: TitsaLinesTab = TitsaLinesTab.ISLAND_DIAGRAM,
    val selectedCorridorId: String? = null,
    val selectedNodeId: String = "santa_cruz",
    val hasGtfsData: Boolean = false,
    val busRoutes: List<BusRouteSummary> = TitsaIslandNetworkData.fallbackBusRoutes,
    val routeSearchQuery: String = "",
    val isIslandMapFullScreen: Boolean = false,
    val selectedRouteId: String? = null,
    val selectedRouteStops: List<RouteDiagramStop> = emptyList(),
    val isLoadingRouteStops: Boolean = false,
    val onlyTransferStopsOnRoute: Boolean = false
) {
    val corridors: List<BusCorridor>
        get() = TitsaIslandNetworkData.corridors

    val nodes: List<NetworkNode>
        get() = TitsaIslandNetworkData.nodes

    val edges: List<NetworkEdge>
        get() = TitsaIslandNetworkData.edges

    val selectedNode: NetworkNode
        get() = nodes.firstOrNull { it.id == selectedNodeId } ?: nodes.first()

    val selectedRoute: BusRouteSummary?
        get() = busRoutes.firstOrNull { it.routeId == selectedRouteId }

    val filteredBusRoutes: List<BusRouteSummary>
        get() {
            if (routeSearchQuery.isBlank()) return busRoutes
            return busRoutes.filter { route ->
                TitsaBusLineFilter.matchesAllQueryTokens(route.shortName, routeSearchQuery) ||
                    TitsaBusLineFilter.matchesAllQueryTokens(route.longName, routeSearchQuery)
            }
        }

    val visibleRouteStops: List<RouteDiagramStop>
        get() = if (onlyTransferStopsOnRoute) {
            selectedRouteStops.filter { it.isTransferHub }
        } else {
            selectedRouteStops
        }

    val transferStopsCountOnRoute: Int
        get() = selectedRouteStops.count { it.isTransferHub }
}
