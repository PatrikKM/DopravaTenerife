package cz.tenerife.doprava.feature.planner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.TransferWithinAStation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.doprava.core.i18n.DynamicTextLocalizer
import cz.tenerife.doprava.core.i18n.LocalAppLanguage
import cz.tenerife.doprava.core.i18n.LocalToggleAppLanguage
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.WalkingMapApp
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.core.ui.components.BoardEmptyView
import cz.tenerife.doprava.core.ui.components.BoardErrorView
import cz.tenerife.doprava.core.ui.components.BoardLoadingView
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
import cz.tenerife.doprava.core.ui.theme.ModeSimulation
import cz.tenerife.doprava.core.ui.theme.ModeSimulationContainer
import cz.tenerife.doprava.core.ui.theme.StatusMajorDelay
import cz.tenerife.doprava.core.ui.theme.StatusOnTime
import cz.tenerife.doprava.core.ui.theme.StatusOnTimeContainer
import cz.tenerife.doprava.data.gtfs.GtfsSyncState
import cz.tenerife.doprava.feature.nearby.GoogleMapsWalkingLauncher
import cz.tenerife.doprava.feature.planner.components.PlannedRouteDiagramCanvas

@Composable
fun RoutePlannerRoute(
    viewModel: RoutePlannerViewModel,
    onBackClick: () -> Unit,
    onOpenTripDetail: (PlannedRouteLeg) -> Unit,
    onOpenStopBoard: (stopId: String, stopCode: String, stopName: String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    RoutePlannerScreen(
        uiState = uiState,
        onBackClick = onBackClick,
        onOriginQueryChange = viewModel::onOriginQueryChange,
        onDestinationQueryChange = viewModel::onDestinationQueryChange,
        onFocusField = viewModel::onFocusField,
        onClearOrigin = viewModel::onClearOrigin,
        onClearDestination = viewModel::onClearDestination,
        onSelectStopSuggestion = viewModel::onSelectStopSuggestion,
        onSwapEndpoints = viewModel::onSwapEndpoints,
        onSelectTimePreset = viewModel::onSelectTimePreset,
        onSetCustomDepartureTime = viewModel::onSetCustomDepartureTime,
        onSearchRoute = viewModel::onSearchRoute,
        onSearchTomorrowMorning = viewModel::onSearchTomorrowMorning,
        onSelectItinerary = viewModel::onSelectItinerary,
        onToggleLegStopsExpanded = viewModel::onToggleLegStopsExpanded,
        onSelectPreferredWalkingApp = viewModel::onSelectPreferredWalkingApp,
        onSyncGtfs = viewModel::onSyncGtfs,
        onOpenTripDetail = onOpenTripDetail,
        onOpenStopBoard = onOpenStopBoard
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutePlannerScreen(
    uiState: RoutePlannerUiState,
    onBackClick: () -> Unit,
    onOriginQueryChange: (String) -> Unit,
    onDestinationQueryChange: (String) -> Unit,
    onFocusField: (ActivePlannerField) -> Unit,
    onClearOrigin: () -> Unit,
    onClearDestination: () -> Unit,
    onSelectStopSuggestion: (PlannerStopSelection) -> Unit,
    onSwapEndpoints: () -> Unit,
    onSelectTimePreset: (DepartureTimePreset) -> Unit,
    onSetCustomDepartureTime: (Boolean, Int, Int) -> Unit,
    onSearchRoute: () -> Unit,
    onSearchTomorrowMorning: () -> Unit,
    onSelectItinerary: (String) -> Unit,
    onToggleLegStopsExpanded: (String) -> Unit,
    onSelectPreferredWalkingApp: (WalkingMapApp) -> Unit,
    onSyncGtfs: () -> Unit,
    onOpenTripDetail: (PlannedRouteLeg) -> Unit,
    onOpenStopBoard: (stopId: String, stopCode: String, stopName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val toggleLanguage = LocalToggleAppLanguage.current
    val focusManager = LocalFocusManager.current
    var showCustomTimeDialog by remember { mutableStateOf(false) }
    var fullScreenItinerary by remember { mutableStateOf<PlannedItinerary?>(null) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBackground),
        containerColor = BoardBackground,
        topBar = {
            Column(modifier = Modifier.statusBarsPadding()) {
                Surface(color = BoardSurface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = tr("Zpět", "Back"),
                                tint = BoardTextPrimary
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.TransferWithinAStation,
                            contentDescription = null,
                            tint = LedAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Plánovač trasy", "Route planner"),
                                style = MaterialTheme.typography.titleMedium,
                                color = BoardTextPrimary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                            Text(
                                text = tr(
                                    "Chytré spojení s přestupy (T) z GTFS",
                                    "Smart GTFS routing with (T) transfers"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = BoardTextSecondary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                        LanguageFlagButton(
                            language = lang,
                            onToggleLanguage = toggleLanguage
                        )
                    }
                }
                HorizontalDivider(color = BoardDivider)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "planner_search_form") {
                PlannerSearchFormCard(
                    uiState = uiState,
                    onOriginQueryChange = onOriginQueryChange,
                    onDestinationQueryChange = onDestinationQueryChange,
                    onFocusField = onFocusField,
                    onClearOrigin = onClearOrigin,
                    onClearDestination = onClearDestination,
                    onSwapEndpoints = onSwapEndpoints,
                    onSelectTimePreset = { preset ->
                        if (preset == DepartureTimePreset.CUSTOM) {
                            showCustomTimeDialog = true
                        } else {
                            onSelectTimePreset(preset)
                        }
                    },
                    onOpenCustomTimeDialog = { showCustomTimeDialog = true },
                    onSearchClick = {
                        focusManager.clearFocus()
                        onSearchRoute()
                    }
                )
            }

            if (!uiState.hasGtfsData) {
                item(key = "planner_missing_gtfs") {
                    MissingGtfsPlannerCard(
                        syncState = uiState.gtfsSyncState,
                        onDownloadClick = onSyncGtfs
                    )
                }
            }

            if (uiState.activeField != ActivePlannerField.NONE && uiState.stopSuggestions.isNotEmpty()) {
                item(key = "suggestions_heading") {
                    val targetLabel = if (uiState.activeField == ActivePlannerField.ORIGIN) {
                        tr("Vyberte výchozí zastávku:", "Select origin stop:")
                    } else {
                        tr("Vyberte cílovou zastávku:", "Select destination stop:")
                    }
                    Text(
                        text = targetLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = LedAmber
                    )
                }

                items(
                    items = uiState.stopSuggestions,
                    key = { "sug_${uiState.activeField}_${it.key}" }
                ) { suggestion ->
                    StopSuggestionCard(
                        suggestion = suggestion,
                        onClick = {
                            focusManager.clearFocus()
                            onSelectStopSuggestion(suggestion)
                        }
                    )
                }
            } else {
                when (val planState = uiState.planState) {
                    is RoutePlanContentState.Idle -> {
                        item(key = "planner_idle_hint") {
                            Surface(
                                color = BoardSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BoardBorder)
                            ) {
                                Text(
                                    text = tr(
                                        "Vyberte odkud a kam chcete jet. Aplikace sama najde přímé autobusy i nejvýhodnější přestupy (T), včetně chůze mezi protisměrnými zastávkami.",
                                        "Choose origin and destination stops. The app finds direct buses and optimal (T) transfers, including short cross-street walks."
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BoardTextSecondary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    is RoutePlanContentState.Loading -> {
                        item(key = "planner_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                            ) {
                                BoardLoadingView(
                                    message = tr(
                                        "Hledám nejlepší přímé a přestupní trasy…",
                                        "Searching best direct and transfer routes…"
                                    )
                                )
                            }
                        }
                    }

                    is RoutePlanContentState.Error -> {
                        item(key = "planner_error") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                            ) {
                                BoardErrorView(
                                    message = planState.message,
                                    onRetry = onSearchRoute
                                )
                            }
                        }
                    }

                    is RoutePlanContentState.Empty -> {
                        item(key = "planner_empty") {
                            Surface(
                                color = BoardSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, BoardBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(modifier = Modifier.height(170.dp)) {
                                        BoardEmptyView(
                                            title = tr("Trasa nenalezena", "No route found"),
                                            message = planState.message
                                        )
                                    }
                                    if (planState.canTryTomorrow) {
                                        OutlinedButton(
                                            onClick = onSearchTomorrowMorning,
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LedAmber),
                                            border = BorderStroke(1.dp, LedAmber)
                                        ) {
                                            Text(
                                                text = tr(
                                                    "Hledat zítra ráno (08:00)",
                                                    "Search tomorrow morning (08:00)"
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is RoutePlanContentState.Success -> {
                        item(key = "results_heading") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr(
                                        "Nalezená spojení (${planState.itineraries.size})",
                                        "Found routes (${planState.itineraries.size})"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = LedAmber
                                )
                                Text(
                                    text = "${tr("Od", "From")} ${
                                        uiState.effectiveSearchTime.format(SystemCanaryClock.TIME_FORMATTER)
                                    }",
                                    style = BoardMonoStyles.stopTime,
                                    color = BoardTextSecondary
                                )
                            }
                        }

                        items(
                            items = planState.itineraries,
                            key = { it.id }
                        ) { itinerary ->
                            val isSelected = itinerary.id == planState.selectedItineraryId
                            ItineraryResultCard(
                                itinerary = itinerary,
                                isSelected = isSelected,
                                currentCanaryTime = uiState.currentCanaryTime,
                                preferredWalkingApp = uiState.preferredWalkingApp,
                                expandedLegKeys = planState.expandedLegKeys,
                                onSelectCard = { onSelectItinerary(itinerary.id) },
                                onOpenFullScreenDiagram = { fullScreenItinerary = itinerary },
                                onToggleLegStopsExpanded = onToggleLegStopsExpanded,
                                onSelectPreferredWalkingApp = onSelectPreferredWalkingApp,
                                onOpenTripDetail = onOpenTripDetail,
                                onOpenStopBoard = onOpenStopBoard
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomTimeDialog) {
        CustomDepartureTimeDialog(
            initial = uiState.customDepartureTime,
            onDismiss = { showCustomTimeDialog = false },
            onConfirm = { isTomorrow, hour, minute ->
                showCustomTimeDialog = false
                onSetCustomDepartureTime(isTomorrow, hour, minute)
            }
        )
    }

    fullScreenItinerary?.let { selected ->
        FullScreenPlannedRouteDialog(
            itinerary = selected,
            onDismiss = { fullScreenItinerary = null }
        )
    }
}

@Composable
private fun PlannerSearchFormCard(
    uiState: RoutePlannerUiState,
    onOriginQueryChange: (String) -> Unit,
    onDestinationQueryChange: (String) -> Unit,
    onFocusField: (ActivePlannerField) -> Unit,
    onClearOrigin: () -> Unit,
    onClearDestination: () -> Unit,
    onSwapEndpoints: () -> Unit,
    onSelectTimePreset: (DepartureTimePreset) -> Unit,
    onOpenCustomTimeDialog: () -> Unit,
    onSearchClick: () -> Unit
) {
    val lang = LocalAppLanguage.current
    Surface(
        color = BoardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BoardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.originQuery,
                        onValueChange = onOriginQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    onFocusField(ActivePlannerField.ORIGIN)
                                }
                            },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        label = { Text(tr("Odkud (výchozí stanice)", "From (origin stop)")) },
                        placeholder = {
                            Text(tr("Např. Puerto de la Cruz, San Andres…", "E.g. Puerto de la Cruz, San Andres…"))
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = StatusOnTime
                            )
                        },
                        trailingIcon = {
                            if (uiState.originQuery.isNotEmpty()) {
                                IconButton(onClick = onClearOrigin) {
                                    Icon(
                                        imageVector = Icons.Outlined.Clear,
                                        contentDescription = tr("Vymazat výchozí stanici", "Clear origin"),
                                        tint = BoardTextSecondary
                                    )
                                }
                            }
                        },
                        colors = plannerTextFieldColors(
                            isFocusedField = uiState.activeField == ActivePlannerField.ORIGIN
                        )
                    )

                    OutlinedTextField(
                        value = uiState.destinationQuery,
                        onValueChange = onDestinationQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    onFocusField(ActivePlannerField.DESTINATION)
                                }
                            },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        label = { Text(tr("Kam (cílová stanice)", "To (destination stop)")) },
                        placeholder = {
                            Text(tr("Např. Costa Adeje, TFS, Punta del Hidalgo…", "E.g. Costa Adeje, TFS, Punta del Hidalgo…"))
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = StatusMajorDelay
                            )
                        },
                        trailingIcon = {
                            if (uiState.destinationQuery.isNotEmpty()) {
                                IconButton(onClick = onClearDestination) {
                                    Icon(
                                        imageVector = Icons.Outlined.Clear,
                                        contentDescription = tr("Vymazat cílovou stanici", "Clear destination"),
                                        tint = BoardTextSecondary
                                    )
                                }
                            }
                        },
                        colors = plannerTextFieldColors(
                            isFocusedField = uiState.activeField == ActivePlannerField.DESTINATION
                        )
                    )
                }

                IconButton(
                    onClick = onSwapEndpoints,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BoardSurfaceElevated)
                        .border(1.dp, BoardBorder, RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapVert,
                        contentDescription = tr("Prohodit Odkud a Kam", "Swap origin and destination"),
                        tint = LedAmber
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DepartureTimePreset.entries.forEach { preset ->
                    val selected = uiState.timePreset == preset
                    val label = if (preset == DepartureTimePreset.CUSTOM && selected) {
                        val dayTag = if (uiState.customDepartureTime.isTomorrow) {
                            tr("Zítra", "Tmrw")
                        } else {
                            tr("Dnes", "Today")
                        }
                        "$dayTag %02d:%02d".format(
                            uiState.customDepartureTime.hour,
                            uiState.customDepartureTime.minute
                        )
                    } else {
                        preset.localizedLabel(lang)
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (preset == DepartureTimePreset.CUSTOM) {
                                onOpenCustomTimeDialog()
                            } else {
                                onSelectTimePreset(preset)
                            }
                        },
                        label = { Text(text = label, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = if (preset == DepartureTimePreset.NOW || preset == DepartureTimePreset.CUSTOM) {
                            {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        } else {
                            null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = BoardSurfaceElevated,
                            labelColor = BoardTextSecondary,
                            iconColor = BoardTextSecondary,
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
            }

            Button(
                onClick = onSearchClick,
                enabled = uiState.canSearch,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LedAmber,
                    contentColor = BoardBackground,
                    disabledContainerColor = BoardSurfaceElevated,
                    disabledContentColor = BoardTextMuted
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tr("Vyhledat trasu", "Find route"),
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@Composable
private fun plannerTextFieldColors(isFocusedField: Boolean) = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = BoardSurfaceElevated,
    unfocusedContainerColor = BoardSurfaceElevated,
    focusedBorderColor = LedAmber,
    unfocusedBorderColor = if (isFocusedField) LedAmber.copy(alpha = 0.7f) else BoardBorder,
    focusedLabelColor = LedAmber,
    unfocusedLabelColor = BoardTextSecondary,
    focusedTextColor = BoardTextPrimary,
    unfocusedTextColor = BoardTextPrimary,
    cursorColor = LedAmber
)

@Composable
private fun StopSuggestionCard(
    suggestion: PlannerStopSelection,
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
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = LedAmber,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = suggestion.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = BoardTextPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
                Text(
                    text = DynamicTextLocalizer.localizeStationSubtitle(
                        suggestion.subtitle,
                        LocalAppLanguage.current
                    ) ?: suggestion.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = BoardTextSecondary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }
        }
    }
}

@Composable
private fun MissingGtfsPlannerCard(
    syncState: GtfsSyncState,
    onDownloadClick: () -> Unit
) {
    val isBusy = syncState is GtfsSyncState.Downloading || syncState is GtfsSyncState.Importing
    Surface(
        color = BoardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, LedAmber.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = tr(
                    "Pro plánování tras s přestupy po celém Tenerife stáhněte offline jízdní řády TITSA (GTFS).",
                    "Download offline TITSA timetables (GTFS) to plan routes with transfers across Tenerife."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = BoardTextPrimary
            )
            if (isBusy) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = LedAmber,
                    trackColor = BoardBorder
                )
            }
            Button(
                onClick = onDownloadClick,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LedAmber,
                    contentColor = BoardBackground
                )
            ) {
                Icon(imageVector = Icons.Outlined.CloudDownload, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isBusy) {
                        tr("Stahuji jízdní řády…", "Downloading timetables…")
                    } else {
                        tr("Stáhnout jízdní řády TITSA", "Download TITSA timetables")
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItineraryResultCard(
    itinerary: PlannedItinerary,
    isSelected: Boolean,
    currentCanaryTime: java.time.ZonedDateTime,
    preferredWalkingApp: WalkingMapApp,
    expandedLegKeys: Set<String>,
    onSelectCard: () -> Unit,
    onOpenFullScreenDiagram: () -> Unit,
    onToggleLegStopsExpanded: (String) -> Unit,
    onSelectPreferredWalkingApp: (WalkingMapApp) -> Unit,
    onOpenTripDetail: (PlannedRouteLeg) -> Unit,
    onOpenStopBoard: (stopId: String, stopCode: String, stopName: String) -> Unit
) {
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    val depStr = itinerary.departureTime.format(SystemCanaryClock.TIME_FORMATTER)
    val arrStr = itinerary.arrivalTime.format(SystemCanaryClock.TIME_FORMATTER)
    val minutesUntil = SystemCanaryClock.minutesUntil(itinerary.departureTime, currentCanaryTime)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelectCard),
        color = BoardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) LedAmber else BoardBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Badges + duration
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val transferLabel = when (itinerary.transferCount) {
                    0 -> tr("Přímý spoj", "Direct")
                    1 -> tr("1 přestup", "1 transfer")
                    else -> tr("${itinerary.transferCount} přestupy", "${itinerary.transferCount} transfers")
                }
                PlannerBadgePill(
                    text = transferLabel,
                    containerColor = if (itinerary.transferCount == 0) StatusOnTimeContainer else LedAmberContainer,
                    contentColor = if (itinerary.transferCount == 0) StatusOnTime else LedAmber
                )
                if (ItineraryBadge.FASTEST in itinerary.badges) {
                    PlannerBadgePill(
                        text = tr("Nejrychlejší", "Fastest"),
                        containerColor = ModeSimulationContainer,
                        contentColor = ModeSimulation
                    )
                }
                if (ItineraryBadge.TOMORROW in itinerary.badges) {
                    PlannerBadgePill(
                        text = tr("Zítra", "Tomorrow"),
                        containerColor = BoardSurfaceElevated,
                        contentColor = LedAmber
                    )
                }
            }

            // Times + duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = depStr,
                        style = BoardMonoStyles.departureTime,
                        color = LedAmber
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = BoardTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = arrStr,
                        style = BoardMonoStyles.departureTime,
                        color = BoardTextPrimary
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatDurationLabel(itinerary.totalDurationMinutes),
                        style = MaterialTheme.typography.titleSmall,
                        color = BoardTextPrimary
                    )
                    Text(
                        text = if (itinerary.isNextDay) {
                            tr("zítra", "tomorrow")
                        } else {
                            SystemCanaryClock.formatCountdown(minutesUntil, lang)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = BoardTextSecondary
                    )
                }
            }

            // Line chain badges
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itinerary.legs.forEachIndexed { idx, leg ->
                    LineNumberBadge(
                        lineNumber = leg.lineNumber,
                        colorHex = leg.routeColorHex,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    if (idx < itinerary.legs.lastIndex) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(LedAmber),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "T",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = BoardBackground
                            )
                        }
                    }
                }
            }

            // Quick transfer highlight even when collapsed
            itinerary.transfers.forEachIndexed { idx, transfer ->
                Surface(
                    color = LedAmberContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, LedAmber.copy(alpha = 0.35f))
                ) {
                    val prefix = if (itinerary.transfers.size > 1) {
                        tr("Přestup ${idx + 1} (T):", "Transfer ${idx + 1} (T):")
                    } else {
                        tr("Přestup (T):", "Transfer (T):")
                    }
                    val waitPart = tr("čekání ${transfer.waitMinutes} min", "wait ${transfer.waitMinutes} min")
                    val walkPart = if (transfer.requiresWalk) {
                        " · " + tr("chůze ~${transfer.walkDistanceMeters} m", "walk ~${transfer.walkDistanceMeters} m")
                    } else {
                        ""
                    }
                    Text(
                        text = "$prefix ${transfer.displayStopName} · $waitPart$walkPart",
                        style = MaterialTheme.typography.labelMedium,
                        color = BoardTextPrimary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            AnimatedVisibility(visible = isSelected) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = BoardDivider)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Diagram naplánované trasy", "Planned route diagram"),
                            style = MaterialTheme.typography.titleSmall,
                            color = LedAmber
                        )
                        TextButton(onClick = onOpenFullScreenDiagram) {
                            Icon(
                                imageVector = Icons.Outlined.Fullscreen,
                                contentDescription = null,
                                tint = LedAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = tr("Celá obrazovka", "Full screen"),
                                color = LedAmber,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    PlannedRouteDiagramCanvas(
                        itinerary = itinerary,
                        interactiveZoom = false,
                        onOpenFullScreen = onOpenFullScreenDiagram,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(215.dp)
                    )

                    itinerary.legs.forEachIndexed { legIdx, leg ->
                        val legKey = "${itinerary.id}_leg_$legIdx"
                        PlannedLegDetailCard(
                            legNumber = legIdx + 1,
                            leg = leg,
                            isStopsExpanded = legKey in expandedLegKeys,
                            onToggleStopsExpanded = { onToggleLegStopsExpanded(legKey) },
                            onOpenTripDetail = { onOpenTripDetail(leg) },
                            onOpenStopBoard = {
                                onOpenStopBoard(leg.boardingStopId, leg.boardingStopCode, leg.boardingStopName)
                            }
                        )

                        val transfer = itinerary.transfers.getOrNull(legIdx)
                        if (transfer != null) {
                            PlannedTransferBannerCard(
                                transferIndex = legIdx + 1,
                                transfer = transfer,
                                preferredWalkingApp = preferredWalkingApp,
                                onSelectPreferredWalkingApp = onSelectPreferredWalkingApp,
                                onLaunchWalking = { app ->
                                    val destLat = transfer.departureLat ?: return@PlannedTransferBannerCard
                                    val destLon = transfer.departureLon ?: return@PlannedTransferBannerCard
                                    onSelectPreferredWalkingApp(app)
                                    GoogleMapsWalkingLauncher.openWalkingDirectionsForApp(
                                        context = context,
                                        app = app,
                                        destinationLat = destLat,
                                        destinationLon = destLon,
                                        originLat = transfer.arrivalLat,
                                        originLon = transfer.arrivalLon
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlannerBadgePill(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor
        )
    }
}

@Composable
private fun PlannedLegDetailCard(
    legNumber: Int,
    leg: PlannedRouteLeg,
    isStopsExpanded: Boolean,
    onToggleStopsExpanded: () -> Unit,
    onOpenTripDetail: () -> Unit,
    onOpenStopBoard: () -> Unit
) {
    val lang = LocalAppLanguage.current
    Surface(
        color = BoardSurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BoardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LineNumberBadge(
                    lineNumber = leg.lineNumber,
                    colorHex = leg.routeColorHex
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${tr("Úsek $legNumber", "Leg $legNumber")} -> ${leg.headsign}",
                        style = MaterialTheme.typography.titleSmall,
                        color = BoardTextPrimary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    val platformText = leg.boardingPlatform?.let {
                        DynamicTextLocalizer.localizePlatformLabel(it, lang)
                    }
                    val meta = buildList {
                        add(formatDurationLabel(leg.durationMinutes))
                        platformText?.let { add(it) }
                    }.joinToString(" · ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = BoardTextSecondary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                }
            }

            // Boarding row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = leg.departureTime.format(SystemCanaryClock.TIME_FORMATTER),
                    style = BoardMonoStyles.stopTime,
                    color = StatusOnTime
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = leg.boardingStopName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextPrimary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    Text(
                        text = "${tr("Nástup", "Board")} · TITSA ${leg.boardingStopCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BoardTextSecondary
                    )
                }
            }

            // Intermediate stops expandable trigger
            if (leg.intermediateStopCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleStopsExpanded)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isStopsExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = LedAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = tr(
                            "${leg.intermediateStopCount} mezizastávek (zobrazit trasu)",
                            "${leg.intermediateStopCount} intermediate stops (show stops)"
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = LedAmber
                    )
                }

                AnimatedVisibility(visible = isStopsExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        leg.stops.drop(1).dropLast(1).forEach { midStop ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = midStop.time.format(SystemCanaryClock.TIME_FORMATTER),
                                    style = BoardMonoStyles.stopTime,
                                    color = BoardTextMuted
                                )
                                Text(
                                    text = if (midStop.isTransferHub) "(T) ${midStop.name}" else midStop.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (midStop.isTransferHub) LedAmber else BoardTextSecondary,
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Alighting row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = leg.arrivalTime.format(SystemCanaryClock.TIME_FORMATTER),
                    style = BoardMonoStyles.stopTime,
                    color = StatusMajorDelay
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = leg.alightingStopName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextPrimary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    Text(
                        text = "${tr("Výstup", "Alight")} · TITSA ${leg.alightingStopCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BoardTextSecondary
                    )
                }
            }

            // Integration actions to existing Detail & Board screens
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenTripDetail,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LedAmber),
                    border = BorderStroke(1.dp, LedAmber.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DirectionsBus,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tr("Detail spoje", "Trip detail"),
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                OutlinedButton(
                    onClick = onOpenStopBoard,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BoardTextPrimary),
                    border = BorderStroke(1.dp, BoardBorder)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tr("Odjezdy", "Board"),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlannedTransferBannerCard(
    transferIndex: Int,
    transfer: PlannedTransfer,
    preferredWalkingApp: WalkingMapApp,
    onSelectPreferredWalkingApp: (WalkingMapApp) -> Unit,
    onLaunchWalking: (WalkingMapApp) -> Unit
) {
    val lang = LocalAppLanguage.current
    Surface(
        color = LedAmberContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, LedAmber.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(LedAmber),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "T",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = BoardBackground
                    )
                }
                Text(
                    text = tr("PŘESTUP $transferIndex · ${transfer.displayStopName}", "TRANSFER $transferIndex · ${transfer.displayStopName}"),
                    style = MaterialTheme.typography.titleSmall,
                    color = LedAmber,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }

            val nextPlatform = transfer.departurePlatform?.let {
                " · " + DynamicTextLocalizer.localizePlatformLabel(it, lang)
            }.orEmpty()
            val waitText = tr(
                "Čekání na návazný spoj: ${transfer.waitMinutes} min$nextPlatform",
                "Wait for connecting bus: ${transfer.waitMinutes} min$nextPlatform"
            )
            Text(
                text = waitText,
                style = MaterialTheme.typography.bodySmall,
                color = BoardTextPrimary,
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )

            if (transfer.requiresWalk &&
                transfer.departureLat != null &&
                transfer.departureLon != null
            ) {
                Text(
                    text = tr(
                        "Pěší přesun na zastávku ${transfer.departureStopCode}: ~${transfer.walkDistanceMeters} m",
                        "Walk to stop ${transfer.departureStopCode}: ~${transfer.walkDistanceMeters} m"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = ModeSimulation
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WalkingMapApp.entries.forEach { app ->
                        val isPreferred = app == preferredWalkingApp
                        OutlinedButton(
                            onClick = { onLaunchWalking(app) },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (isPreferred) LedAmber else BoardTextPrimary
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isPreferred) LedAmber else BoardBorder
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DirectionsWalk,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${tr("Pěšky", "Walk")} (${app.localizedLabel(lang)})",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreenPlannedRouteDialog(
    itinerary: PlannedItinerary,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = BoardBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                Surface(color = BoardSurface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr(
                                    "Trasa ${itinerary.lineChainLabel}",
                                    "Route ${itinerary.lineChainLabel}"
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = BoardTextPrimary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                            Text(
                                text = "${itinerary.departureTime.format(SystemCanaryClock.TIME_FORMATTER)} -> " +
                                    "${itinerary.arrivalTime.format(SystemCanaryClock.TIME_FORMATTER)} · " +
                                    formatDurationLabel(itinerary.totalDurationMinutes),
                                style = MaterialTheme.typography.labelSmall,
                                color = LedAmber
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = tr("Zavřít", "Close"),
                                tint = BoardTextPrimary
                            )
                        }
                    }
                }
                HorizontalDivider(color = BoardDivider)
                PlannedRouteDiagramCanvas(
                    itinerary = itinerary,
                    interactiveZoom = true,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun CustomDepartureTimeDialog(
    initial: CustomDepartureTime,
    onDismiss: () -> Unit,
    onConfirm: (isTomorrow: Boolean, hour: Int, minute: Int) -> Unit
) {
    var isTomorrow by remember { mutableStateOf(initial.isTomorrow) }
    var hour by remember { mutableIntStateOf(initial.hour) }
    var minute by remember { mutableIntStateOf(initial.minute) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BoardSurfaceElevated,
        titleContentColor = BoardTextPrimary,
        textContentColor = BoardTextSecondary,
        title = {
            Text(tr("Vlastní čas odjezdu", "Custom departure time"))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isTomorrow,
                        onClick = { isTomorrow = false },
                        label = { Text(tr("Dnes", "Today")) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LedAmberContainer,
                            selectedLabelColor = LedAmber
                        )
                    )
                    FilterChip(
                        selected = isTomorrow,
                        onClick = { isTomorrow = true },
                        label = { Text(tr("Zítra", "Tomorrow")) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LedAmberContainer,
                            selectedLabelColor = LedAmber
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NumberStepper(
                        label = tr("Hodiny", "Hours"),
                        value = "%02d".format(hour),
                        onDecrement = { hour = (hour + 23) % 24 },
                        onIncrement = { hour = (hour + 1) % 24 }
                    )
                    Text(":", style = BoardMonoStyles.departureTime, color = LedAmber)
                    NumberStepper(
                        label = tr("Minuty", "Minutes"),
                        value = "%02d".format(minute),
                        onDecrement = { minute = (minute + 50) % 60 },
                        onIncrement = { minute = (minute + 10) % 60 }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(isTomorrow, hour, minute) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LedAmber,
                    contentColor = BoardBackground
                )
            ) {
                Text(tr("Použít", "Apply"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Zrušit", "Cancel"), color = BoardTextSecondary)
            }
        }
    )
}

@Composable
private fun NumberStepper(
    label: String,
    value: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = BoardTextSecondary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDecrement) {
                Icon(Icons.Outlined.Remove, contentDescription = null, tint = BoardTextPrimary)
            }
            Text(
                text = value,
                style = BoardMonoStyles.departureTime,
                color = LedAmber
            )
            IconButton(onClick = onIncrement) {
                Icon(Icons.Outlined.Add, contentDescription = null, tint = BoardTextPrimary)
            }
        }
    }
}

private fun formatDurationLabel(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return if (h > 0) "$h h $m min" else "$m min"
}
