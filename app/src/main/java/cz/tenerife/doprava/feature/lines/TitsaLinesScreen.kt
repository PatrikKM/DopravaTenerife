package cz.tenerife.doprava.feature.lines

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsBus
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
    onOpenLineFromDiagram: (String) -> Unit,
    onRouteSearchQueryChange: (String) -> Unit,
    onClearRouteSearch: () -> Unit,
    onSelectRoute: (String) -> Unit,
    onClearSelectedRoute: () -> Unit,
    onToggleOnlyTransferStops: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                                text = "TITSA linky",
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
                                contentDescription = "Zpět na tabuli",
                                tint = BoardTextPrimary
                            )
                        }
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
                TitsaLinesTab.entries.forEach { tab ->
                    val selected = uiState.activeTab == tab
                    val label = if (tab == TitsaLinesTab.ROUTE_LIST) {
                        "${tab.label} (${uiState.busRoutes.size})"
                    } else {
                        tab.label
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
                        onOpenLineFromDiagram = onOpenLineFromDiagram
                    )
                }

                TitsaLinesTab.ROUTE_LIST -> {
                    BusRoutesListContent(
                        uiState = uiState,
                        onSearchQueryChange = onRouteSearchQueryChange,
                        onClearSearch = onClearRouteSearch,
                        onSelectRoute = onSelectRoute,
                        onClearSelectedRoute = onClearSelectedRoute,
                        onToggleOnlyTransferStops = onToggleOnlyTransferStops
                    )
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
            text = "Pouze autobusy",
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
                                text = "Přestupní bod (T) · Intercambiador / Estación",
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
                                text = "Běžná zastávka",
                                style = MaterialTheme.typography.labelMedium,
                                color = BoardTextSecondary
                            )
                        }
                    }
                    Text(
                        text = "Diagram zobrazuje výhradně autobusové linky TITSA na ostrově Tenerife (bez tramvají).",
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
                            text = "Celý ostrov",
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
                                text = corridor.name,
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
                onSelectNode = onSelectNode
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
                    Text(
                        text = if (node.isTransferHub) {
                            "Přestupní uzel (T) · ${node.region}"
                        } else {
                            "Průjezdní / cílová zastávka · ${node.region}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (node.isTransferHub) LedAmber else BoardTextSecondary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                }
            }

            Text(
                text = "Hlavní autobusové linky (klepnutím otevřete trasu linky):",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BusRoutesListContent(
    uiState: TitsaLinesUiState,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectRoute: (String) -> Unit,
    onClearSelectedRoute: () -> Unit,
    onToggleOnlyTransferStops: () -> Unit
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
                        text = "Hledat autobusovou linku nebo město (např. 110, 946)…",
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
                                contentDescription = "Vymazat",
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

        val activeRoute = uiState.selectedRoute
        if (activeRoute != null) {
            item(key = "selected_route_diagram") {
                RouteDiagramCard(
                    route = activeRoute,
                    stops = uiState.visibleRouteStops,
                    totalStopsCount = uiState.selectedRouteStops.size,
                    transferStopsCount = uiState.transferStopsCountOnRoute,
                    isLoading = uiState.isLoadingRouteStops,
                    onlyTransferStops = uiState.onlyTransferStopsOnRoute,
                    hasGtfsData = uiState.hasGtfsData,
                    onToggleOnlyTransferStops = onToggleOnlyTransferStops,
                    onClose = onClearSelectedRoute
                )
            }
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
                        text = "Žádná autobusová linka TITSA neodpovídá dotazu „${uiState.routeSearchQuery}“.",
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
                val isSelected = route.routeId == uiState.selectedRouteId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectRoute(route.routeId) },
                    color = if (isSelected) LedAmberContainer else BoardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) LedAmber else BoardBorder
                    )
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
                                color = if (isSelected) LedAmber else BoardTextPrimary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                            Text(
                                text = if (route.fromGtfs) {
                                    if (isSelected) "Zobrazen diagram trasy níže" else "Klepnutím zobrazíte schéma zastávek a body (T)"
                                } else {
                                    "Základní přehled (stáhněte GTFS pro detail zastávek)"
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RouteDiagramCard(
    route: BusRouteSummary,
    stops: List<RouteDiagramStop>,
    totalStopsCount: Int,
    transferStopsCount: Int,
    isLoading: Boolean,
    onlyTransferStops: Boolean,
    hasGtfsData: Boolean,
    onToggleOnlyTransferStops: () -> Unit,
    onClose: () -> Unit
) {
    val lineColor = Color(route.colorHex)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BoardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, LedAmber.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LineNumberBadge(
                    lineNumber = route.shortName,
                    colorHex = route.colorHex,
                    large = true
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = route.longName,
                        style = MaterialTheme.typography.titleMedium,
                        color = BoardTextPrimary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    if (totalStopsCount > 0) {
                        Text(
                            text = "$totalStopsCount zastávek · $transferStopsCount přestupních bodů (T)",
                            style = MaterialTheme.typography.labelSmall,
                            color = LedAmber,
                            softWrap = true
                        )
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Zavřít detail linky",
                        tint = BoardTextSecondary
                    )
                }
            }

            if (totalStopsCount > 0) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = onlyTransferStops,
                        onClick = onToggleOnlyTransferStops,
                        leadingIcon = { TransferBadgeIcon(size = 18.dp) },
                        label = {
                            Text(
                                text = "Jen přestupní body (T) ($transferStopsCount)",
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = LedAmber,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Načítám trasu a přestupní body…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoardTextSecondary
                        )
                    }
                }

                !hasGtfsData || stops.isEmpty() -> {
                    Text(
                        text = if (!hasGtfsData) {
                            "Pro zobrazení kompletního seznamu zastávek a bodů (T) stáhněte offline GTFS databázi v Nastavení."
                        } else {
                            "Pro zvolený filtr nejsou na této trase žádné zastávky."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextSecondary
                    )
                }

                else -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        stops.forEachIndexed { index, stop ->
                            SchematicRouteStopRow(
                                stop = stop,
                                isFirst = index == 0,
                                isLast = index == stops.lastIndex,
                                lineColor = lineColor
                            )
                        }
                    }
                    TextButton(
                        onClick = onClose,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(text = "Skrýt trasu", color = LedAmber)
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
                        text = "PŘESTUPNÍ BOD",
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
            val meta = "Zastávka ${stop.stopCode}" + (stop.platformCode?.let { " · Dársena $it" } ?: "")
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
