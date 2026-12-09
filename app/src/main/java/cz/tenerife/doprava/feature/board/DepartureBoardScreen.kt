package cz.tenerife.doprava.feature.board

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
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
    onTitsaLinesClick: () -> Unit = {},
    onNearbyClick: () -> Unit = {},
    onHelpClick: () -> Unit = {},
    onExitApp: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val chromeState by viewModel.chromeState.collectAsStateWithLifecycle()
    val stopSearchResults by viewModel.stopSearchResults.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAddStationDialog by remember { mutableStateOf(false) }

    LaunchedEffect(
        lifecycleOwner,
        chromeState.selectedStation?.id,
        chromeState.liveRefreshInterval
    ) {
        if (chromeState.selectedStation == null) return@LaunchedEffect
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
        onBackToSearch = viewModel::onBackToSearch,
        onPinStationClick = viewModel::onPinSelectedStation,
        onStationSearchQueryChange = viewModel::onStationSearchQueryChange,
        onClearStationSearch = viewModel::onClearStationSearch,
        onSubmitStationSearch = viewModel::onSubmitStationSearch,
        onOpenSearchResult = viewModel::onOpenSearchResult,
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
        onNearbyClick = onNearbyClick,
        onHelpClick = onHelpClick,
        onExitApp = onExitApp,
        onPreviewSimulationClick = viewModel::onEnableSimulationPreview,
        onDepartureClick = { departureId ->
            val stationId = chromeState.selectedStation?.id ?: return@DepartureBoardScreen
            onDepartureClick(stationId, departureId)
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
    onBackToSearch: () -> Unit = {},
    onPinStationClick: () -> Unit = {},
    onStationSearchQueryChange: (String) -> Unit = {},
    onClearStationSearch: () -> Unit = {},
    onSubmitStationSearch: () -> Unit = {},
    onOpenSearchResult: (StationSearchResult) -> Unit = {},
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
    onNearbyClick: () -> Unit = {},
    onHelpClick: () -> Unit = {},
    onExitApp: () -> Unit = {},
    onPreviewSimulationClick: () -> Unit,
    onDepartureClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(
        enabled = chromeState.selectedStation != null || chromeState.stationSearchQuery.isNotEmpty()
    ) {
        if (chromeState.selectedStation != null) {
            onBackToSearch()
        } else {
            onClearStationSearch()
        }
    }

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
                    onBackToSearch = onBackToSearch,
                    onPinStationClick = onPinStationClick,
                    onAddStationClick = onAddStationClick,
                    onRefreshLiveClick = onRefreshLiveClick,
                    onSyncGtfsClick = onDownloadGtfsClick,
                    onSettingsClick = onSettingsClick,
                    onTitsaLinesClick = onTitsaLinesClick,
                    onNearbyClick = onNearbyClick,
                    onHelpClick = onHelpClick,
                    onExitApp = onExitApp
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
            if (chromeState.selectedStation == null || uiState is DepartureBoardUiState.NoStationSelected) {
                StationSearchHomeContent(
                    chromeState = chromeState,
                    onQueryChange = onStationSearchQueryChange,
                    onClearQuery = onClearStationSearch,
                    onSubmitSearch = onSubmitStationSearch,
                    onOpenSearchResult = onOpenSearchResult,
                    onDownloadGtfsClick = onDownloadGtfsClick,
                    onOpenTitsaLinesClick = onTitsaLinesClick,
                    onOpenNearbyClick = onNearbyClick,
                    onOpenHelpClick = onHelpClick
                )
                return@Column
            }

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
                    is DepartureBoardUiState.NoStationSelected -> Unit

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
private fun StationSearchHomeContent(
    chromeState: BoardChromeState,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onSubmitSearch: () -> Unit,
    onOpenSearchResult: (StationSearchResult) -> Unit,
    onDownloadGtfsClick: () -> Unit,
    onOpenTitsaLinesClick: () -> Unit,
    onOpenNearbyClick: () -> Unit,
    onOpenHelpClick: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val customStations = remember(chromeState.stations) {
        chromeState.stations.filter { it.isCustom }.map { StationSearchResult.SavedStation(it) }
    }
    val builtInStations = remember(chromeState.stations) {
        chromeState.stations.filterNot { it.isCustom }.map { StationSearchResult.SavedStation(it) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "search_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Vyhledat stanici nebo zastávku",
                    style = MaterialTheme.typography.titleMedium,
                    color = BoardTextPrimary
                )
                Text(
                    text = "Zadejte název zastávky, města nebo kód TITSA. Po výběru či potvrzení se rovnou otevřou odjezdy v obou směrech i trasy linek.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoardTextSecondary
                )
                OutlinedTextField(
                    value = chromeState.stationSearchQuery,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = BoardTextPrimary),
                    placeholder = {
                        Text(
                            text = "Např. San Andres, Adeje, Icod, 9181…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoardTextMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = LedAmber
                        )
                    },
                    trailingIcon = {
                        if (chromeState.stationSearchQuery.isNotEmpty()) {
                            IconButton(onClick = onClearQuery) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = "Vymazat vyhledávání",
                                    tint = BoardTextSecondary
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            onSubmitSearch()
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BoardSurface,
                        unfocusedContainerColor = BoardSurface,
                        focusedBorderColor = LedAmber,
                        unfocusedBorderColor = BoardBorder,
                        cursorColor = LedAmber
                    )
                )
            }
        }

        if (chromeState.gtfsLastUpdatedFormatted == null &&
            chromeState.dataSourceMode != DataSourceMode.SIMULATION
        ) {
            item(key = "missing_gtfs_home") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = BoardSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, LedAmber.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Pro vyhledání všech zastávek na Tenerife stáhněte offline jízdní řády TITSA (GTFS).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoardTextPrimary
                        )
                        Button(
                            onClick = onDownloadGtfsClick,
                            enabled = !chromeState.isRefreshing,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LedAmber,
                                contentColor = BoardBackground
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDownload,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (chromeState.isRefreshing) {
                                    "Stahuji jízdní řády…"
                                } else {
                                    "Stáhnout jízdní řády TITSA"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        val queryTrimmed = chromeState.stationSearchQuery.trim()
        if (queryTrimmed.isNotEmpty()) {
            item(key = "search_results_heading") {
                Text(
                    text = "Výsledky vyhledávání (${chromeState.stationSearchResults.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = LedAmber
                )
            }

            if (chromeState.stationSearchResults.isEmpty()) {
                item(key = "search_empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = BoardSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BoardBorder)
                    ) {
                        Text(
                            text = "Pro „$queryTrimmed“ nebyla nalezena žádná stanice ani zastávka TITSA.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoardTextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(
                    items = chromeState.stationSearchResults,
                    key = { it.key }
                ) { result ->
                    StationSearchResultCard(
                        result = result,
                        onClick = { onOpenSearchResult(result) }
                    )
                }
            }
        } else {
            item(key = "nearby_location_shortcut") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenNearbyClick),
                    color = BoardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, LedAmber.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MyLocation,
                            contentDescription = null,
                            tint = LedAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Moje poloha – 3 nejbližší zastávky",
                                style = MaterialTheme.typography.titleSmall,
                                color = BoardTextPrimary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                            Text(
                                text = "GPS na Tenerife nebo Demo · diagram linek a pěší trasa",
                                style = MaterialTheme.typography.labelSmall,
                                color = BoardTextSecondary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = LedAmber
                        )
                    }
                }
            }
            item(key = "titsa_lines_shortcut") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenTitsaLinesClick),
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
                        Icon(
                            imageVector = Icons.Outlined.DirectionsBus,
                            contentDescription = null,
                            tint = LedAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TITSA linky – Diagram ostrova",
                                style = MaterialTheme.typography.titleSmall,
                                color = BoardTextPrimary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                            Text(
                                text = "Přehled autobusových tras a přestupních bodů (T)",
                                style = MaterialTheme.typography.labelSmall,
                                color = BoardTextSecondary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = BoardTextSecondary
                        )
                    }
                }
            }
            item(key = "help_shortcut") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenHelpClick),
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
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                            contentDescription = null,
                            tint = LedAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nápověda",
                                style = MaterialTheme.typography.titleSmall,
                                color = BoardTextPrimary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                            Text(
                                text = "Jak hledat spoje, živá data, zpoždění a mapy (T)",
                                style = MaterialTheme.typography.labelSmall,
                                color = BoardTextSecondary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = BoardTextSecondary
                        )
                    }
                }
            }

            if (customStations.isNotEmpty()) {
                item(key = "saved_custom_heading") {
                    Text(
                        text = "Uložené zastávky (${customStations.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = LedAmber
                    )
                }
                items(
                    items = customStations,
                    key = { it.key }
                ) { item ->
                    StationSearchResultCard(
                        result = item,
                        onClick = { onOpenSearchResult(item) }
                    )
                }
            }

            item(key = "builtin_hubs_heading") {
                Text(
                    text = "Hlavní dopravní uzly Tenerife",
                    style = MaterialTheme.typography.labelMedium,
                    color = BoardTextSecondary
                )
            }
            items(
                items = builtInStations,
                key = { it.key }
            ) { item ->
                StationSearchResultCard(
                    result = item,
                    onClick = { onOpenSearchResult(item) }
                )
            }
        }
    }
}

@Composable
private fun StationSearchResultCard(
    result: StationSearchResult,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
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
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = LedAmber,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = BoardTextPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = result.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = BoardTextSecondary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = BoardTextSecondary
            )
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
