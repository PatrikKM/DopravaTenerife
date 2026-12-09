package cz.tenerife.doprava.feature.lines

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.i18n.DynamicTextLocalizer
import cz.tenerife.doprava.core.i18n.LocalAppLanguage
import cz.tenerife.doprava.core.i18n.LocalToggleAppLanguage
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.ui.components.LanguageFlagButton
import cz.tenerife.doprava.core.ui.components.LineNumberBadge
import cz.tenerife.doprava.core.ui.theme.BoardBackground
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardDivider
import cz.tenerife.doprava.core.ui.theme.BoardMonoStyles
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextMuted
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.core.ui.theme.LedAmberContainer
import cz.tenerife.doprava.core.ui.theme.StatusOnTime
import cz.tenerife.doprava.core.ui.theme.StatusOnTimeContainer
import cz.tenerife.doprava.feature.lines.components.IslandTransitDiagram
import cz.tenerife.doprava.feature.lines.components.RouteGpsMapCanvas

@Composable
fun TitsaLinesRoute(
    viewModel: TitsaLinesViewModel,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    TitsaLinesScreen(
        uiState = uiState,
        onBackClick = onBackClick,
        onSelectTab = viewModel::onSelectTab,
        onSelectCorridor = viewModel::onSelectCorridor,
        onSelectNode = viewModel::onSelectNode,
        onOpenIslandMapFullScreen = viewModel::onOpenIslandMapFullScreen,
        onCloseIslandMapFullScreen = viewModel::onCloseIslandMapFullScreen,
        onOpenLineFromDiagram = viewModel::onOpenLineFromDiagram,
        onRouteSearchQueryChange = viewModel::onRouteSearchQueryChange,
        onClearRouteSearch = viewModel::onClearRouteSearch,
        onSelectRoute = viewModel::onSelectRoute,
        onClearSelectedRoute = viewModel::onClearSelectedRoute,
        onToggleOnlyTransferStops = viewModel::onToggleOnlyTransferStopsOnRoute
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TitsaLinesScreen(
    uiState: TitsaLinesUiState,
    onBackClick: () -> Unit,
    onSelectTab: (TitsaLinesTab) -> Unit,
    onSelectCorridor: (String?) -> Unit,
    onSelectNode: (String) -> Unit,
    onOpenIslandMapFullScreen: () -> Unit,
    onCloseIslandMapFullScreen: () -> Unit,
    onOpenLineFromDiagram: (String) -> Unit,
    onRouteSearchQueryChange: (String) -> Unit,
    onClearRouteSearch: () -> Unit,
    onSelectRoute: (String) -> Unit,
    onClearSelectedRoute: () -> Unit,
    onToggleOnlyTransferStops: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeRoute = uiState.selectedRoute
    BackHandler(enabled = activeRoute != null || uiState.isIslandMapFullScreen) {
        when {
            activeRoute != null -> onClearSelectedRoute()
            uiState.isIslandMapFullScreen -> onCloseIslandMapFullScreen()
        }
    }

    if (activeRoute != null) {
        FullScreenRouteMapView(
            route = activeRoute,
            stops = uiState.visibleRouteStops,
            allStops = uiState.selectedRouteStops,
            transferStopsCount = uiState.transferStopsCountOnRoute,
            isLoading = uiState.isLoadingRouteStops,
            onlyTransferStops = uiState.onlyTransferStopsOnRoute,
            hasGtfsData = uiState.hasGtfsData,
            onToggleOnlyTransferStops = onToggleOnlyTransferStops,
            onBackClick = onClearSelectedRoute,
            modifier = modifier
        )
        return
    }

    if (uiState.isIslandMapFullScreen) {
        FullScreenIslandMapView(
            uiState = uiState,
            onSelectCorridor = onSelectCorridor,
            onSelectNode = onSelectNode,
            onOpenLineFromDiagram = onOpenLineFromDiagram,
            onBackClick = onCloseIslandMapFullScreen,
            modifier = modifier
        )
        return
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBackground),
        containerColor = BoardBackground,
        topBar = {
            Box {
                TopAppBar(
                    title = {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr("TITSA linky", "TITSA lines"),
                                style = MaterialTheme.typography.titleLarge,
                                color = BoardTextPrimary,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            BusOnlyPill(modifier = Modifier.align(Alignment.CenterVertically))
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = tr("Zpět na tabuli", "Back to board"),
                                tint = BoardTextPrimary
                            )
                        }
                    },
                    actions = {
                        LanguageFlagButton(
                            language = LocalAppLanguage.current,
                            onToggleLanguage = LocalToggleAppLanguage.current,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = BoardSurface,
                        titleContentColor = BoardTextPrimary
                    )
                )
                HorizontalDivider(
                    color = BoardDivider,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BoardSurface)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val lang = LocalAppLanguage.current
                TitsaLinesTab.entries.forEach { tab ->
                    val selected = uiState.activeTab == tab
                    val label = if (tab == TitsaLinesTab.ROUTE_LIST) {
                        "${tab.localizedLabel(lang)} (${uiState.busRoutes.size})"
                    } else {
                        tab.localizedLabel(lang)
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = BoardSurfaceElevated,
                            labelColor = BoardTextSecondary,
                            selectedContainerColor = LedAmberContainer,
                            selectedLabelColor = LedAmber
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = BoardBorder,
                            selectedBorderColor = LedAmber
                        )
                    )
                }
            }
            HorizontalDivider(color = BoardDivider)

            when (uiState.activeTab) {
                TitsaLinesTab.ISLAND_DIAGRAM -> {
                    IslandDiagramContent(
                        uiState = uiState,
                        onSelectCorridor = onSelectCorridor,
                        onSelectNode = onSelectNode,
                        onExpandFullScreen = onOpenIslandMapFullScreen,
                        onOpenLineFromDiagram = onOpenLineFromDiagram
                    )
                }

                TitsaLinesTab.ROUTE_LIST -> {
                    BusRoutesListContent(
                        uiState = uiState,
                        onSearchQueryChange = onRouteSearchQueryChange,
                        onClearSearch = onClearRouteSearch,
                        onSelectRoute = onSelectRoute
                    )
                }
            }
        }
    }
}

@Composable
private fun FullScreenIslandMapView(
    uiState: TitsaLinesUiState,
    onSelectCorridor: (String?) -> Unit,
    onSelectNode: (String) -> Unit,
    onOpenLineFromDiagram: (String) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BoardSurface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = tr("Zpět", "Back"),
                    tint = BoardTextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("Mapa autobusů Tenerife", "Tenerife bus map"),
                    style = MaterialTheme.typography.titleMedium,
                    color = BoardTextPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
                Text(
                    text = tr(
                        "Oranžové body (T) = přestupní uzly",
                        "Amber (T) markers = transfer hubs"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = LedAmber,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }
            LanguageFlagButton(
                language = LocalAppLanguage.current,
                onToggleLanguage = LocalToggleAppLanguage.current
            )
            BusOnlyPill()
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(BoardSurface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "all") {
                val allSelected = uiState.selectedCorridorId == null
                FilterChip(
                    selected = allSelected,
                    onClick = { onSelectCorridor(null) },
                    label = { Text(text = tr("Celý ostrov", "Whole island"), style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BoardSurfaceElevated,
                        labelColor = BoardTextSecondary,
                        selectedContainerColor = LedAmberContainer,
                        selectedLabelColor = LedAmber
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = allSelected,
                        borderColor = BoardBorder,
                        selectedBorderColor = LedAmber
                    )
                )
            }
            items(items = uiState.corridors, key = { it.id }) { corridor ->
                val selected = uiState.selectedCorridorId == corridor.id
                val color = Color(corridor.colorHex)
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCorridor(corridor.id) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                    },
                    label = {
                        Text(
                            text = DynamicTextLocalizer.localizeCorridorName(corridor.name, LocalAppLanguage.current),
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BoardSurfaceElevated,
                        labelColor = BoardTextSecondary,
                        selectedContainerColor = color.copy(alpha = 0.2f),
                        selectedLabelColor = BoardTextPrimary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = BoardBorder,
                        selectedBorderColor = color
                    )
                )
            }
        }
        HorizontalDivider(color = BoardDivider)

        IslandTransitDiagram(
            corridors = uiState.corridors,
            nodes = uiState.nodes,
            edges = uiState.edges,
            selectedCorridorId = uiState.selectedCorridorId,
            selectedNodeId = uiState.selectedNodeId,
            onSelectNode = onSelectNode,
            isFullScreen = true,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )

        HorizontalDivider(color = BoardDivider)
        val node = uiState.selectedNode
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BoardSurface)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (node.isTransferHub) {
                    TransferBadgeIcon(size = 24.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(BoardSurfaceElevated)
                            .border(2.dp, BoardTextSecondary, CircleShape)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = node.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = BoardTextPrimary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    val regionLabel = DynamicTextLocalizer.localizeRegionName(node.region, LocalAppLanguage.current)
                    Text(
                        text = if (node.isTransferHub) {
                            tr("Přestupní uzel (T) · $regionLabel", "Transfer hub (T) · $regionLabel")
                        } else {
                            regionLabel
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (node.isTransferHub) LedAmber else BoardTextSecondary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items = node.lines, key = { it }) { line ->
                    LineNumberBadge(
                        lineNumber = line,
                        colorHex = if (node.isTransferHub) 0xFF1D4ED8 else 0xFF334155,
                        modifier = Modifier.clickable { onOpenLineFromDiagram(line) }
                    )
                }
            }
        }
    }
}

private enum class FullScreenRouteMode {
    MAP,
    STOPS;

    fun localizedLabel(lang: AppLanguage): String = when (this) {
        MAP -> tr(lang, "Mapa linky", "Route map")
        STOPS -> tr(lang, "Seznam zastávek", "Stop list")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullScreenRouteMapView(
    route: BusRouteSummary,
    stops: List<RouteDiagramStop>,
    allStops: List<RouteDiagramStop>,
    transferStopsCount: Int,
    isLoading: Boolean,
    onlyTransferStops: Boolean,
    hasGtfsData: Boolean,
    onToggleOnlyTransferStops: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by remember(route.routeId) { mutableStateOf(FullScreenRouteMode.MAP) }
    var selectedStopId by remember(route.routeId, allStops) {
        mutableStateOf(allStops.firstOrNull()?.stopId)
    }
    val lineColor = Color(route.colorHex)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BoardSurface)
                .padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = tr("Zpět na linky", "Back to lines"),
                    tint = BoardTextPrimary
                )
            }
            LineNumberBadge(
                lineNumber = route.shortName,
                colorHex = route.colorHex
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = route.longName,
                    style = MaterialTheme.typography.titleSmall,
                    color = BoardTextPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
                if (allStops.isNotEmpty()) {
                    Text(
                        text = tr(
                            "${allStops.size} zastávek · $transferStopsCount přestupních bodů (T)",
                            "${allStops.size} stops · $transferStopsCount transfer hubs (T)"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = LedAmber,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                }
            }
            LanguageFlagButton(
                language = LocalAppLanguage.current,
                onToggleLanguage = LocalToggleAppLanguage.current
            )
        }

        val lang = LocalAppLanguage.current
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(BoardSurface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FullScreenRouteMode.entries.forEach { tabMode ->
                val selected = mode == tabMode
                FilterChip(
                    selected = selected,
                    onClick = { mode = tabMode },
                    leadingIcon = {
                        if (tabMode == FullScreenRouteMode.MAP) {
                            Icon(
                                imageVector = Icons.Outlined.Map,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.DirectionsBus,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    },
                    label = { Text(text = tabMode.localizedLabel(lang), style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BoardSurfaceElevated,
                        labelColor = BoardTextSecondary,
                        selectedContainerColor = LedAmberContainer,
                        selectedLabelColor = LedAmber,
                        selectedLeadingIconColor = LedAmber
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = BoardBorder,
                        selectedBorderColor = LedAmber
                    )
                )
            }

            if (allStops.isNotEmpty()) {
                FilterChip(
                    selected = onlyTransferStops,
                    onClick = onToggleOnlyTransferStops,
                    leadingIcon = { TransferBadgeIcon(size = 18.dp) },
                    label = {
                        Text(
                            text = tr("Jen (T) ($transferStopsCount)", "Only (T) ($transferStopsCount)"),
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BoardSurfaceElevated,
                        labelColor = BoardTextSecondary,
                        selectedContainerColor = LedAmberContainer,
                        selectedLabelColor = LedAmber
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = onlyTransferStops,
                        borderColor = BoardBorder,
                        selectedBorderColor = LedAmber
                    )
                )
            }
        }
        HorizontalDivider(color = BoardDivider)

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = LedAmber)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = tr(
                                "Načítám mapu linky a přestupní body…",
                                "Loading route map and transfer hubs…"
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoardTextSecondary
                        )
                    }
                }
            }

            !hasGtfsData || allStops.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (!hasGtfsData) {
                            tr(
                                "Pro zobrazení mapy celé linky a bodů (T) nejprve stáhněte offline GTFS data v Nastavení.",
                                "Download offline GTFS data in Settings first to view the full route map and (T) hubs."
                            )
                        } else {
                            tr(
                                "Pro tuto linku nejsou v aktuálním GTFS balíku dostupné zastávky.",
                                "No stops are available for this line in the current GTFS dataset."
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextSecondary
                    )
                }
            }

            mode == FullScreenRouteMode.MAP -> {
                RouteGpsMapCanvas(
                    stops = stops.ifEmpty { allStops },
                    lineColor = lineColor,
                    selectedStopId = selectedStopId,
                    onSelectStop = { id -> selectedStopId = id },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                val selectedStop = allStops.firstOrNull { it.stopId == selectedStopId } ?: allStops.firstOrNull()
                if (selectedStop != null) {
                    HorizontalDivider(color = BoardDivider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BoardSurface)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (selectedStop.isTransferHub) {
                            TransferBadgeIcon(size = 26.dp)
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(BoardSurfaceElevated)
                                    .border(2.dp, lineColor, CircleShape)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedStop.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = BoardTextPrimary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                            val meta = buildString {
                                if (selectedStop.isTransferHub) {
                                    append(tr("Přestupní bod (T) · ", "Transfer hub (T) · "))
                                }
                                append(tr("Zastávka ${selectedStop.stopCode}", "Stop ${selectedStop.stopCode}"))
                                selectedStop.platformCode?.let { append(" · Dársena $it") }
                            }
                            Text(
                                text = meta,
                                style = BoardMonoStyles.platformNumber,
                                color = if (selectedStop.isTransferHub) LedAmber else BoardTextSecondary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    items(
                        items = stops.withIndex().toList(),
                        key = { "${it.index}_${it.value.stopId}" }
                    ) { indexedStop ->
                        SchematicRouteStopRow(
                            stop = indexedStop.value,
                            isFirst = indexedStop.index == 0,
                            isLast = indexedStop.index == stops.lastIndex,
                            lineColor = lineColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BusOnlyPill(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(StatusOnTimeContainer)
            .border(1.dp, StatusOnTime.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.DirectionsBus,
            contentDescription = null,
            tint = StatusOnTime,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = tr("Pouze autobusy", "Buses only"),
            style = MaterialTheme.typography.labelSmall,
            color = StatusOnTime,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IslandDiagramContent(
    uiState: TitsaLinesUiState,
    onSelectCorridor: (String?) -> Unit,
    onSelectNode: (String) -> Unit,
    onExpandFullScreen: () -> Unit,
    onOpenLineFromDiagram: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "legend") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = BoardSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BoardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TransferBadgeIcon(size = 22.dp)
                            Text(
                                text = tr(
                                    "Přestupní bod (T) · Intercambiador / Estación",
                                    "Transfer hub (T) · Intercambiador / Estación"
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = BoardTextPrimary,
                                softWrap = true
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(BoardSurface)
                                    .border(2.dp, BoardTextSecondary, CircleShape)
                            )
                            Text(
                                text = tr("Běžná zastávka", "Regular stop"),
                                style = MaterialTheme.typography.labelMedium,
                                color = BoardTextSecondary
                            )
                        }
                    }
                    Text(
                        text = tr(
                            "Diagram zobrazuje výhradně autobusové linky TITSA (bez tramvají). Klepnutím na „Celá obrazovka“ nebo na linku níže otevřete mapu přes celý displej.",
                            "This diagram shows TITSA bus lines exclusively (no trams). Tap “Full screen” or any line badge below to inspect it full screen."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextSecondary
                    )
                }
            }
        }

        item(key = "corridors") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val allSelected = uiState.selectedCorridorId == null
                FilterChip(
                    selected = allSelected,
                    onClick = { onSelectCorridor(null) },
                    label = {
                        Text(
                            text = tr("Celý ostrov", "Whole island"),
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BoardSurface,
                        labelColor = BoardTextSecondary,
                        selectedContainerColor = LedAmberContainer,
                        selectedLabelColor = LedAmber
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = allSelected,
                        borderColor = BoardBorder,
                        selectedBorderColor = LedAmber
                    )
                )

                uiState.corridors.forEach { corridor ->
                    val selected = uiState.selectedCorridorId == corridor.id
                    val corridorColor = Color(corridor.colorHex)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCorridor(corridor.id) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(corridorColor)
                            )
                        },
                        label = {
                            Text(
                                text = DynamicTextLocalizer.localizeCorridorName(corridor.name, LocalAppLanguage.current),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = BoardSurface,
                            labelColor = BoardTextSecondary,
                            selectedContainerColor = corridorColor.copy(alpha = 0.18f),
                            selectedLabelColor = BoardTextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = BoardBorder,
                            selectedBorderColor = corridorColor
                        )
                    )
                }
            }
        }

        item(key = "diagram") {
            IslandTransitDiagram(
                corridors = uiState.corridors,
                nodes = uiState.nodes,
                edges = uiState.edges,
                selectedCorridorId = uiState.selectedCorridorId,
                selectedNodeId = uiState.selectedNodeId,
                onSelectNode = onSelectNode,
                isFullScreen = false,
                onExpandFullScreen = onExpandFullScreen
            )
        }

        item(key = "selected_node") {
            SelectedNodeCard(
                node = uiState.selectedNode,
                onLineClick = onOpenLineFromDiagram
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedNodeCard(
    node: NetworkNode,
    onLineClick: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BoardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (node.isTransferHub) LedAmber.copy(alpha = 0.55f) else BoardBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (node.isTransferHub) {
                    TransferBadgeIcon(size = 28.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(BoardSurfaceElevated)
                            .border(2.dp, BoardTextSecondary, CircleShape)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = node.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = BoardTextPrimary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    val regionLabel = DynamicTextLocalizer.localizeRegionName(node.region, LocalAppLanguage.current)
                    Text(
                        text = if (node.isTransferHub) {
                            tr("Přestupní uzel (T) · $regionLabel", "Transfer hub (T) · $regionLabel")
                        } else {
                            tr("Průjezdní / cílová zastávka · $regionLabel", "Intermediate / terminus stop · $regionLabel")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (node.isTransferHub) LedAmber else BoardTextSecondary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                }
            }

            Text(
                text = tr(
                    "Hlavní autobusové linky (klepnutím otevřete mapu linky na celou obrazovku):",
                    "Main bus lines (tap to open the route map in full screen):"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = BoardTextSecondary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                node.lines.forEach { line ->
                    LineNumberBadge(
                        lineNumber = line,
                        colorHex = if (node.isTransferHub) 0xFF1D4ED8 else 0xFF334155,
                        modifier = Modifier.clickable { onLineClick(line) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BusRoutesListContent(
    uiState: TitsaLinesUiState,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectRoute: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "route_search") {
            OutlinedTextField(
                value = uiState.routeSearchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = BoardTextPrimary),
                placeholder = {
                    Text(
                        text = tr(
                            "Hledat linku nebo cíl (např. 050, Punta hidalgo)…",
                            "Search line or destination (e.g. 050, Punta hidalgo)…"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = BoardTextSecondary
                    )
                },
                trailingIcon = {
                    if (uiState.routeSearchQuery.isNotEmpty()) {
                        IconButton(onClick = onClearSearch) {
                            Icon(
                                imageVector = Icons.Outlined.Clear,
                                contentDescription = tr("Vymazat", "Clear"),
                                tint = BoardTextSecondary
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = BoardSurface,
                    unfocusedContainerColor = BoardSurface,
                    focusedBorderColor = LedAmber,
                    unfocusedBorderColor = BoardBorder,
                    cursorColor = LedAmber
                )
            )
        }

        if (uiState.filteredBusRoutes.isEmpty()) {
            item(key = "empty_routes") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = BoardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BoardBorder)
                ) {
                    Text(
                        text = tr(
                            "Žádná autobusová linka TITSA neodpovídá dotazu „${uiState.routeSearchQuery}“.",
                            "No TITSA bus line matches “${uiState.routeSearchQuery}”."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = uiState.filteredBusRoutes,
                key = { it.routeId }
            ) { route ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectRoute(route.routeId) },
                    color = BoardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BoardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LineNumberBadge(
                            lineNumber = route.shortName,
                            colorHex = route.colorHex
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = route.longName,
                                style = MaterialTheme.typography.titleSmall,
                                color = BoardTextPrimary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                            Text(
                                text = if (route.fromGtfs) {
                                    tr(
                                        "Klepnutím otevřete mapu linky na celou obrazovku",
                                        "Tap to open the route map in full screen"
                                    )
                                } else {
                                    tr(
                                        "Základní přehled (stáhněte GTFS pro mapu zastávek)",
                                        "Basic overview (download GTFS for stop map)"
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = BoardTextSecondary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SchematicRouteStopRow(
    stop: RouteDiagramStop,
    isFirst: Boolean,
    isLast: Boolean,
    lineColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        Box(
            modifier = Modifier
                .width(34.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            Canvas(modifier = Modifier.fillMaxHeight().width(34.dp)) {
                val centerX = size.width / 2f
                val dotY = 14.dp.toPx()
                val railColor = lineColor.copy(alpha = 0.8f)

                if (!isFirst) {
                    drawLine(
                        color = railColor,
                        start = Offset(centerX, 0f),
                        end = Offset(centerX, dotY),
                        strokeWidth = 3.dp.toPx()
                    )
                }
                if (!isLast) {
                    drawLine(
                        color = railColor,
                        start = Offset(centerX, dotY),
                        end = Offset(centerX, size.height),
                        strokeWidth = 3.dp.toPx()
                    )
                }

                if (stop.isTransferHub) {
                    drawCircle(
                        color = LedAmber.copy(alpha = 0.25f),
                        radius = 12.dp.toPx(),
                        center = Offset(centerX, dotY)
                    )
                    drawCircle(
                        color = LedAmber,
                        radius = 8.5.dp.toPx(),
                        center = Offset(centerX, dotY)
                    )
                    drawCircle(
                        color = BoardBackground,
                        radius = 8.5.dp.toPx(),
                        center = Offset(centerX, dotY),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                } else {
                    drawCircle(
                        color = BoardSurface,
                        radius = 4.5.dp.toPx(),
                        center = Offset(centerX, dotY)
                    )
                    drawCircle(
                        color = lineColor,
                        radius = 4.5.dp.toPx(),
                        center = Offset(centerX, dotY),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 2.dp, bottom = if (isLast) 2.dp else 12.dp)
        ) {
            if (stop.isTransferHub) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TransferBadgeIcon(size = 18.dp)
                    Text(
                        text = tr("PŘESTUPNÍ BOD", "TRANSFER HUB"),
                        style = MaterialTheme.typography.labelSmall,
                        color = LedAmber
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
            }

            Text(
                text = stop.name,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (stop.isTransferHub) FontWeight.Bold else FontWeight.Normal
                ),
                color = if (stop.isTransferHub) BoardTextPrimary else BoardTextPrimary.copy(alpha = 0.88f),
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )
            val meta = tr("Zastávka ${stop.stopCode}", "Stop ${stop.stopCode}") +
                (stop.platformCode?.let { " · Dársena $it" } ?: "")
            Text(
                text = meta,
                style = BoardMonoStyles.platformNumber,
                color = BoardTextMuted
            )
        }
    }
}

@Composable
private fun TransferBadgeIcon(
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(LedAmber)
            .border(1.dp, BoardBackground, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "T",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = BoardBackground,
            maxLines = 1,
            softWrap = false
        )
    }
}
