package cz.tenerife.doprava.feature.board

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.ui.components.BoardEmptyView
import cz.tenerife.doprava.core.ui.components.BoardErrorView
import cz.tenerife.doprava.core.ui.components.BoardLoadingView
import cz.tenerife.doprava.core.ui.theme.BoardBackground
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardDivider
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextMuted
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.core.ui.theme.LedAmberContainer
import cz.tenerife.doprava.core.ui.theme.StatusMajorDelayContainer
import cz.tenerife.doprava.feature.board.components.AddStationDialog
import cz.tenerife.doprava.feature.board.components.BoardTopBar
import cz.tenerife.doprava.feature.board.components.DepartureRowCard
import cz.tenerife.doprava.feature.board.components.DepartureSearchBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@Composable
fun DepartureBoardRoute(
    viewModel: DepartureBoardViewModel,
    onDepartureClick: (stationId: String, departureId: String) -> Unit,
    onSettingsClick: () -> Unit,
    onTitsaLinesClick: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val chromeState by viewModel.chromeState.collectAsStateWithLifecycle()
    val stopSearchResults by viewModel.stopSearchResults.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAddStationDialog by remember { mutableStateOf(false) }

    LaunchedEffect(
        lifecycleOwner,
        chromeState.selectedStation.id,
        chromeState.liveRefreshInterval
    ) {
        val intervalSeconds = chromeState.liveRefreshInterval.seconds
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (intervalSeconds == null) {
                viewModel.onRefreshLive()
            } else {
                while (true) {
                    viewModel.onRefreshLive()
                    delay(intervalSeconds * 1_000L)
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.syncErrorEvents.collectLatest { message ->
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "Opakovat",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.onSyncGtfs()
            } else {
                viewModel.onDismissSyncError()
            }
        }
    }

    DepartureBoardScreen(
        uiState = uiState,
        chromeState = chromeState,
        snackbarHostState = snackbarHostState,
        onSelectStation = viewModel::onSelectStation,
        onAddStationClick = { showAddStationDialog = true },
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onClearSearch = viewModel::onClearSearch,
        onToggleFavoritesFilter = viewModel::onToggleFavoritesOnlyFilter,
        onDisableFavoritesFilter = viewModel::onDisableFavoritesFilter,
        onToggleFavoriteLine = viewModel::onToggleFavoriteLine,
        onRefreshLiveClick = viewModel::onRefreshLive,
        onDownloadGtfsClick = viewModel::onSyncGtfs,
        onSettingsClick = onSettingsClick,
        onTitsaLinesClick = onTitsaLinesClick,
        onPreviewSimulationClick = viewModel::onEnableSimulationPreview,
        onDepartureClick = { departureId ->
            onDepartureClick(chromeState.selectedStation.id, departureId)
        }
    )

    if (showAddStationDialog) {
        AddStationDialog(
            hasGtfsData = chromeState.gtfsLastUpdatedFormatted != null,
            searchResults = stopSearchResults,
            onSearchQueryChange = viewModel::onSearchStopsForAdd,
            onSelectStopGroup = { group ->
                viewModel.onAddCustomStation(group)
                showAddStationDialog = false
            },
            onDismiss = {
                viewModel.onClearStopSearch()
                showAddStationDialog = false
            }
        )
    }
}

@Composable
fun DepartureBoardScreen(
    uiState: DepartureBoardUiState,
    chromeState: BoardChromeState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onSelectStation: (String) -> Unit,
    onAddStationClick: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onToggleFavoritesFilter: () -> Unit = {},
    onDisableFavoritesFilter: () -> Unit = {},
    onToggleFavoriteLine: (String) -> Unit = {},
    onRefreshLiveClick: () -> Unit,
    onDownloadGtfsClick: () -> Unit,
    onSettingsClick: () -> Unit = {},
    onTitsaLinesClick: () -> Unit = {},
    onPreviewSimulationClick: () -> Unit,
    onDepartureClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBackground),
        containerColor = BoardBackground,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = StatusMajorDelayContainer,
                    contentColor = BoardTextPrimary,
                    actionColor = LedAmber
                )
            }
        },
        topBar = {
            Column(modifier = Modifier.statusBarsPadding()) {
                BoardTopBar(
                    chromeState = chromeState,
                    onSelectStation = onSelectStation,
                    onAddStationClick = onAddStationClick,
                    onRefreshLiveClick = onRefreshLiveClick,
                    onSyncGtfsClick = onDownloadGtfsClick,
                    onSettingsClick = onSettingsClick,
                    onTitsaLinesClick = onTitsaLinesClick
                )
                HorizontalDivider(color = BoardDivider)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (chromeState.dataSourceMode == DataSourceMode.SIMULATION &&
                chromeState.gtfsLastUpdatedFormatted == null
            ) {
                SimulationNoticeStrip(
                    isBusy = chromeState.isRefreshing,
                    onDownloadClick = onDownloadGtfsClick,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            DepartureSearchBar(
                query = chromeState.searchQuery,
                onQueryChange = onSearchQueryChange,
                onClearClick = onClearSearch,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val favCount = chromeState.favoriteLines.size
                FilterChip(
                    selected = chromeState.onlyFavoritesFilter,
                    onClick = onToggleFavoritesFilter,
                    label = {
                        Text(
                            text = if (favCount > 0) "Jen oblíbené ($favCount)" else "Jen oblíbené",
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (chromeState.onlyFavoritesFilter) {
                                Icons.Filled.Star
                            } else {
                                Icons.Outlined.StarOutline
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BoardSurface,
                        labelColor = BoardTextSecondary,
                        iconColor = BoardTextSecondary,
                        selectedContainerColor = LedAmberContainer,
                        selectedLabelColor = LedAmber,
                        selectedLeadingIconColor = LedAmber
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = chromeState.onlyFavoritesFilter,
                        borderColor = BoardBorder,
                        selectedBorderColor = LedAmber
                    )
                )
            }

            BoardColumnsHeader(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (uiState) {
                    is DepartureBoardUiState.Loading -> {
                        BoardLoadingView()
                    }

                    is DepartureBoardUiState.Empty -> {
                        if (uiState.isMissingGtfsData) {
                            MissingGtfsPromptView(
                                stationName = uiState.stationName,
                                description = uiState.reason,
                                isDownloading = chromeState.isRefreshing,
                                onDownloadGtfsClick = onDownloadGtfsClick,
                                onPreviewSimulationClick = onPreviewSimulationClick
                            )
                        } else {
                            BoardEmptyView(
                                title = "Žádné naplánované odjezdy",
                                message = uiState.reason,
                                actionLabel = "Obnovit data",
                                onActionClick = onRefreshLiveClick
                            )
                        }
                    }

                    is DepartureBoardUiState.Error -> {
                        BoardErrorView(
                            message = uiState.message,
                            onRetry = onRefreshLiveClick
                        )
                    }

                    is DepartureBoardUiState.Success -> {
                        when {
                            uiState.isFavoritesFilterEmpty -> {
                                BoardEmptyView(
                                    title = "Žádná oblíbená linka na této stanici",
                                    message = "Označte libovolnou linku hvězdičkou na tabuli nebo v detailu spoje.",
                                    actionLabel = "Vypnout filtr oblíbených",
                                    onActionClick = onDisableFavoritesFilter
                                )
                            }
                            uiState.isFilteredEmpty -> {
                                BoardEmptyView(
                                    title = "Žádný odpovídající spoj",
                                    message = "Pro dotaz „${chromeState.searchQuery}“ nebyla nalezena žádná linka ani cíl.",
                                    actionLabel = "Zrušit filtr",
                                    onActionClick = onClearSearch
                                )
                            }
                            else -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 8.dp,
                                        bottom = 24.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(
                                        items = uiState.filteredDepartures,
                                        key = { it.id }
                                    ) { departure ->
                                        DepartureRowCard(
                                            departure = departure,
                                            currentCanaryTime = chromeState.currentCanaryTime,
                                            onClick = { onDepartureClick(departure.id) },
                                            onToggleFavorite = { onToggleFavoriteLine(departure.lineNumber) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingGtfsPromptView(
    stationName: String,
    description: String,
    isDownloading: Boolean,
    onDownloadGtfsClick: () -> Unit,
    onPreviewSimulationClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = BoardSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, BoardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudDownload,
                    contentDescription = null,
                    tint = LedAmber,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Reálná data TITSA zatím nejsou stažena",
                    style = MaterialTheme.typography.titleMedium,
                    color = BoardTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "$stationName · $description",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoardTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onDownloadGtfsClick,
                    enabled = !isDownloading,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LedAmber,
                        contentColor = BoardBackground
                    )
                ) {
                    Text(
                        text = if (isDownloading) {
                            "Probíhá stahování GTFS…"
                        } else {
                            "Stáhnout jízdní řády TITSA"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onPreviewSimulationClick,
                    enabled = !isDownloading,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, BoardBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BoardTextPrimary)
                ) {
                    Text(
                        text = "Zobrazit testovací data (Simulace)",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun SimulationNoticeStrip(
    isBusy: Boolean,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = BoardSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BoardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Zobrazena testovací data",
                style = MaterialTheme.typography.bodyMedium,
                color = BoardTextSecondary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = onDownloadClick,
                enabled = !isBusy
            ) {
                Text(
                    text = "Stáhnout GTFS",
                    color = LedAmber,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun BoardColumnsHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "LINKA · CÍL · DÁRSENA",
            style = MaterialTheme.typography.labelSmall,
            color = BoardTextMuted
        )
        Text(
            text = "ODJEZD · ODPOČET",
            style = MaterialTheme.typography.labelSmall,
            color = BoardTextSecondary
        )
    }
}
