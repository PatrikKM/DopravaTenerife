package cz.tenerife.doprava.feature.lines

enum class TitsaLinesTab(val label: String) {
    ISLAND_DIAGRAM("Diagram ostrova"),
    ROUTE_LIST("Seznam linek")
}

data class TitsaLinesUiState(
    val activeTab: TitsaLinesTab = TitsaLinesTab.ISLAND_DIAGRAM,
    val selectedCorridorId: String? = null,
    val selectedNodeId: String = "santa_cruz",
    val hasGtfsData: Boolean = false,
    val busRoutes: List<BusRouteSummary> = TitsaIslandNetworkData.fallbackBusRoutes,
    val routeSearchQuery: String = "",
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
            val normalizedQuery = TitsaBusLineFilter.normalizeText(routeSearchQuery)
            if (normalizedQuery.isEmpty()) return busRoutes
            return busRoutes.filter { route ->
                TitsaBusLineFilter.normalizeText(route.shortName).contains(normalizedQuery) ||
                    TitsaBusLineFilter.normalizeText(route.longName).contains(normalizedQuery)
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
