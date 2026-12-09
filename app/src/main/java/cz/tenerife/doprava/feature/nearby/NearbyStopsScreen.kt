package cz.tenerife.doprava.feature.nearby

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.LocalAppLanguage
import cz.tenerife.doprava.core.i18n.LocalToggleAppLanguage
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.WalkingMapApp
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
import cz.tenerife.doprava.data.location.TenerifeGeoHelper
import cz.tenerife.doprava.feature.nearby.components.StopReachabilityCanvas
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun NearbyStopsRoute(
    viewModel: NearbyStopsViewModel,
    onBackClick: () -> Unit,
    onOpenStopOnBoard: (NearbyStopItem) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.onRequestMyLocation()
        } else {
            viewModel.onPermissionDenied()
        }
    }

    val requestLocationWithPermission: () -> Unit = {
        if (viewModel.hasLocationPermission()) {
            viewModel.onRequestMyLocation()
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        if (uiState.status is NearbyStopsStatus.Initial && viewModel.hasLocationPermission()) {
            viewModel.onRequestMyLocation()
        }
    }

    NearbyStopsScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBackClick = onBackClick,
        onLocateClick = requestLocationWithPermission,
        onStartDemoClick = viewModel::onStartDemoMode,
        onOpenDeviceLocationSettings = {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.onFailure {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        tr(
                            AppLanguageState.current,
                            "Nastavení polohy nelze otevřít na tomto zařízení.",
                            "Location settings cannot be opened on this device."
                        )
                    )
                }
            }
        },
        onToggleStopExpanded = viewModel::onToggleStopExpanded,
        onSelectRouteFilter = viewModel::onSelectRouteFilter,
        onOpenDiagramFullScreen = viewModel::onOpenDiagramFullScreen,
        onCloseDiagramFullScreen = viewModel::onCloseDiagramFullScreen,
        onSelectWalkingMapApp = viewModel::onSelectWalkingMapApp,
        onWalkWithMapAppClick = { stop, ready, mapApp ->
            val origin = when (mapApp) {
                WalkingMapApp.GOOGLE_MAPS ->
                    if (ready.mode == NearbyLocationMode.DEMO_RANDOM) ready.currentPoint else null
                WalkingMapApp.MAPY_COM -> ready.currentPoint
            }
            val launched = GoogleMapsWalkingLauncher.openWalkingDirectionsForApp(
                context = context,
                app = mapApp,
                destinationLat = stop.latitude,
                destinationLon = stop.longitude,
                originLat = origin?.latitude,
                originLon = origin?.longitude
            )
            if (!launched) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        tr(
                            AppLanguageState.current,
                            "Na zařízení chybí mapová aplikace ani prohlížeč.",
                            "No map application or web browser found on this device."
                        )
                    )
                }
            }
        },
        onOpenStopOnBoard = onOpenStopOnBoard
    )
}

@Composable
fun NearbyStopsScreen(
    uiState: NearbyStopsUiState,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onLocateClick: () -> Unit,
    onStartDemoClick: () -> Unit,
    onOpenDeviceLocationSettings: () -> Unit,
    onToggleStopExpanded: (String) -> Unit,
    onSelectRouteFilter: (String?) -> Unit,
    onOpenDiagramFullScreen: () -> Unit,
    onCloseDiagramFullScreen: () -> Unit,
    onSelectWalkingMapApp: (WalkingMapApp) -> Unit,
    onWalkWithMapAppClick: (NearbyStopItem, NearbyStopsStatus.Ready, WalkingMapApp) -> Unit,
    onOpenStopOnBoard: (NearbyStopItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = BoardBackground,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = BoardSurfaceElevated,
                    contentColor = BoardTextPrimary,
                    actionColor = LedAmber
                )
            }
        },
        topBar = {
            Surface(color = BoardSurface, tonalElevation = 0.dp) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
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
                        Icon(
                            imageVector = Icons.Outlined.MyLocation,
                            contentDescription = null,
                            tint = LedAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Moje poloha", "My location"),
                                style = MaterialTheme.typography.titleLarge,
                                color = BoardTextPrimary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                            Text(
                                text = tr(
                                    "3 nejbližší odjíždějící zastávky na Tenerife",
                                    "3 nearest departing bus stops on Tenerife"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = BoardTextSecondary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                        LanguageFlagButton(
                            language = LocalAppLanguage.current,
                            onToggleLanguage = LocalToggleAppLanguage.current,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                    HorizontalDivider(color = BoardBorder)
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            when (val status = uiState.status) {
                NearbyStopsStatus.Initial -> {
                    NearbyActionPromptCard(
                        icon = Icons.Outlined.MyLocation,
                        iconTint = LedAmber,
                        title = tr(
                            "Najít nejbližší autobusové zastávky",
                            "Find nearest bus stops"
                        ),
                        message = tr(
                            "Zjistíme vaši aktuální polohu bez použití externích placených API. Pokud jste na Tenerife, ukážeme 3 nejbližší odjíždějící zastávky, jejich linky, diagram spojení i pěší trasu v Google Mapách. Mimo ostrov můžete vyzkoušet režim Demo s náhodnou polohou na Tenerife.",
                            "We detect your location without any paid APIs. If you are on Tenerife, you will see the 3 nearest departing bus stops, their lines, a reachability diagram, and walking directions in Google Maps. Outside Tenerife, try Demo mode with a random island location."
                        ),
                        primaryActionText = tr("Zjistit moji polohu", "Find my location"),
                        onPrimaryAction = onLocateClick,
                        secondaryActionText = tr(
                            "Spustit Demo (náhodná poloha na Tenerife)",
                            "Start Demo (random location on Tenerife)"
                        ),
                        onSecondaryAction = onStartDemoClick
                    )
                }

                NearbyStopsStatus.Locating -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = LedAmber)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = tr(
                                "Zjišťuji polohu a hledám 3 nejbližší autobusové zastávky…",
                                "Detecting location and finding the 3 nearest bus stops…"
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = BoardTextPrimary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                    }
                }

                NearbyStopsStatus.PermissionRequired -> {
                    NearbyActionPromptCard(
                        icon = Icons.Outlined.MyLocation,
                        iconTint = LedAmber,
                        title = tr(
                            "Oprávnění k poloze není uděleno",
                            "Location permission not granted"
                        ),
                        message = tr(
                            "Pro určení nejbližších zastávek podle vaší reálné GPS polohy povolte přístup k poloze. Nebo rovnou vyzkoušejte Demo režim s náhodnou polohou na Tenerife.",
                            "Grant location access to find the nearest stops from your real GPS position, or launch Demo mode with a random Tenerife location."
                        ),
                        primaryActionText = tr(
                            "Povolit polohu a zjistit",
                            "Allow location & locate"
                        ),
                        onPrimaryAction = onLocateClick,
                        secondaryActionText = tr(
                            "Spustit Demo na Tenerife",
                            "Start Demo on Tenerife"
                        ),
                        onSecondaryAction = onStartDemoClick
                    )
                }

                NearbyStopsStatus.LocationDisabled -> {
                    NearbyActionPromptCard(
                        icon = Icons.Outlined.LocationOff,
                        iconTint = LedAmber,
                        title = tr(
                            "Polohové služby (GPS) jsou vypnuté",
                            "Location services (GPS) are turned off"
                        ),
                        message = tr(
                            "Zapněte polohu v nastavení telefonu, nebo si funkci prohlédněte hned v režimu Demo na náhodném místě na Tenerife.",
                            "Turn on location in your phone settings, or preview the feature right away in Demo mode at a random Tenerife location."
                        ),
                        primaryActionText = tr(
                            "Otevřít nastavení polohy",
                            "Open location settings"
                        ),
                        onPrimaryAction = onOpenDeviceLocationSettings,
                        secondaryActionText = tr(
                            "Spustit Demo na Tenerife",
                            "Start Demo on Tenerife"
                        ),
                        onSecondaryAction = onStartDemoClick,
                        tertiaryActionText = tr(
                            "Zkusit polohu znovu",
                            "Try location again"
                        ),
                        onTertiaryAction = onLocateClick
                    )
                }

                is NearbyStopsStatus.OutsideTenerife -> {
                    val latStr = String.format(Locale.US, "%.4f", status.userPoint.latitude)
                    val lonStr = String.format(Locale.US, "%.4f", status.userPoint.longitude)
                    NearbyActionPromptCard(
                        icon = Icons.Outlined.Public,
                        iconTint = LedAmber,
                        title = tr(
                            "Nejste na ostrově Tenerife",
                            "You are not on Tenerife"
                        ),
                        message = tr(
                            "Vaše aktuální poloha ($latStr, $lonStr) je přibližně ${status.distanceToTenerifeKm} km od Tenerife.\n\nPro prohlédnutí a vyzkoušení aplikace spusťte Demo – vybereme náhodné místo na Tenerife a zobrazíme 3 nejbližší zastávky, diagram tras i pěší trasu.",
                            "Your current location ($latStr, $lonStr) is approximately ${status.distanceToTenerifeKm} km from Tenerife.\n\nStart Demo mode to pick a random location on Tenerife and explore the 3 nearest bus stops, route diagram, and walking directions."
                        ),
                        primaryActionText = tr(
                            "Spustit Demo (náhodná poloha na Tenerife)",
                            "Start Demo (random location on Tenerife)"
                        ),
                        onPrimaryAction = onStartDemoClick,
                        secondaryActionText = tr(
                            "Znovu zkontrolovat moji polohu",
                            "Check my location again"
                        ),
                        onSecondaryAction = onLocateClick
                    )
                }

                is NearbyStopsStatus.Error -> {
                    NearbyActionPromptCard(
                        icon = Icons.Outlined.LocationOff,
                        iconTint = Color(0xFFF87171),
                        title = tr(
                            "Polohu se nepodařilo načíst",
                            "Could not load location"
                        ),
                        message = status.message,
                        primaryActionText = tr(
                            "Spustit Demo na Tenerife",
                            "Start Demo on Tenerife"
                        ),
                        onPrimaryAction = onStartDemoClick,
                        secondaryActionText = tr(
                            "Zkusit polohu znovu",
                            "Try location again"
                        ),
                        onSecondaryAction = onLocateClick
                    )
                }

                is NearbyStopsStatus.Ready -> {
                    NearbyReadyContent(
                        ready = status,
                        uiState = uiState,
                        onRefreshRealLocation = onLocateClick,
                        onStartDemoMode = onStartDemoClick,
                        onToggleStopExpanded = onToggleStopExpanded,
                        onSelectRouteFilter = onSelectRouteFilter,
                        onOpenDiagramFullScreen = onOpenDiagramFullScreen,
                        onSelectWalkingMapApp = onSelectWalkingMapApp,
                        onWalkWithMapAppClick = { stop, app -> onWalkWithMapAppClick(stop, status, app) },
                        onOpenStopOnBoard = onOpenStopOnBoard
                    )

                    val expandedStop = status.stops.firstOrNull {
                        it.primaryStopId == uiState.expandedStopId
                    }
                    if (uiState.isDiagramFullScreen && expandedStop != null) {
                        FullScreenReachabilityDialog(
                            ready = status,
                            stop = expandedStop,
                            selectedRouteKey = uiState.selectedRouteKey,
                            preferredWalkingMapApp = uiState.preferredWalkingMapApp,
                            onSelectRouteFilter = onSelectRouteFilter,
                            onWalkWithMapAppClick = { app -> onWalkWithMapAppClick(expandedStop, status, app) },
                            onDismiss = onCloseDiagramFullScreen
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NearbyActionPromptCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    message: String,
    primaryActionText: String,
    onPrimaryAction: () -> Unit,
    secondaryActionText: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    tertiaryActionText: String? = null,
    onTertiaryAction: (() -> Unit)? = null
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = BoardSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BoardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = BoardTextPrimary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                    }
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextSecondary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    Button(
                        onClick = onPrimaryAction,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LedAmber,
                            contentColor = BoardBackground
                        )
                    ) {
                        Text(
                            text = primaryActionText,
                            fontWeight = FontWeight.Bold,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                    }
                    if (secondaryActionText != null && onSecondaryAction != null) {
                        OutlinedButton(
                            onClick = onSecondaryAction,
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, BoardBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BoardTextPrimary)
                        ) {
                            Text(
                                text = secondaryActionText,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                    }
                    if (tertiaryActionText != null && onTertiaryAction != null) {
                        OutlinedButton(
                            onClick = onTertiaryAction,
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, BoardBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LedAmber)
                        ) {
                            Text(
                                text = tertiaryActionText,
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
private fun NearbyReadyContent(
    ready: NearbyStopsStatus.Ready,
    uiState: NearbyStopsUiState,
    onRefreshRealLocation: () -> Unit,
    onStartDemoMode: () -> Unit,
    onToggleStopExpanded: (String) -> Unit,
    onSelectRouteFilter: (String?) -> Unit,
    onOpenDiagramFullScreen: () -> Unit,
    onSelectWalkingMapApp: (WalkingMapApp) -> Unit,
    onWalkWithMapAppClick: (NearbyStopItem, WalkingMapApp) -> Unit,
    onOpenStopOnBoard: (NearbyStopItem) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "mode_banner") {
            val isDemo = ready.mode == NearbyLocationMode.DEMO_RANDOM
            Surface(
                color = BoardSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isDemo) LedAmber.copy(alpha = 0.55f) else StatusOnTime.copy(alpha = 0.55f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = if (isDemo) LedAmberContainer else StatusOnTimeContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Text(
                                text = if (isDemo) {
                                    tr("Demo · náhodná poloha na Tenerife", "Demo · random Tenerife location")
                                } else {
                                    tr("Reálná GPS na Tenerife", "Live GPS on Tenerife")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isDemo) LedAmber else StatusOnTime,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                        if (ready.isOfflineFallback) {
                            Surface(
                                color = BoardSurfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, BoardBorder),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Text(
                                    text = tr(
                                        "Ukázkový katalog (bez GTFS DB)",
                                        "Sample catalog (no GTFS DB)"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BoardTextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE
                                )
                            }
                        }
                    }

                    val lang = LocalAppLanguage.current
                    val localizedArea = localizeNearbyAreaLabel(ready.areaLabel, lang)
                    val coords = String.format(
                        Locale.US,
                        "%.5f, %.5f",
                        ready.currentPoint.latitude,
                        ready.currentPoint.longitude
                    )
                    Text(
                        text = tr("Oblast", "Area") + ": $localizedArea · GPS $coords",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextSecondary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isDemo) {
                            Button(
                                onClick = onStartDemoMode,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LedAmber,
                                    contentColor = BoardBackground
                                ),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shuffle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tr("Jiná náhodná poloha", "Another random spot"),
                                    fontWeight = FontWeight.Bold,
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE
                                )
                            }
                            OutlinedButton(
                                onClick = onRefreshRealLocation,
                                border = BorderStroke(1.dp, BoardBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = BoardTextPrimary),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MyLocation,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tr("Moje GPS", "My GPS"),
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE
                                )
                            }
                        } else {
                            Button(
                                onClick = onRefreshRealLocation,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StatusOnTime,
                                    contentColor = BoardBackground
                                ),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tr("Obnovit polohu", "Refresh location"),
                                    fontWeight = FontWeight.Bold,
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE
                                )
                            }
                            OutlinedButton(
                                onClick = onStartDemoMode,
                                border = BorderStroke(1.dp, BoardBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = LedAmber),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shuffle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tr("Demo poloha", "Demo location"),
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = BoardDivider)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = tr(
                                "Pěší navigace k zastávce (bez API):",
                                "Walking navigation to stop (zero API):"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = BoardTextSecondary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WalkingMapApp.entries.forEach { app ->
                                val selected = uiState.preferredWalkingMapApp == app
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectWalkingMapApp(app) },
                                    label = {
                                        Text(
                                            text = app.localizedChipLabel(lang),
                                            style = MaterialTheme.typography.labelMedium,
                                            softWrap = true,
                                            maxLines = Int.MAX_VALUE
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
                                    ),
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "section_heading") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tr(
                        "${ready.stops.size} nejbližší odjíždějící zastávky",
                        "${ready.stops.size} nearest departing bus stops"
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = BoardTextPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
                Text(
                    text = tr(
                        "Rozkliknutím zastávky zobrazíte, kam se odsud dostanete (diagram, linky, trasy) a pěší navigaci (Google Mapy / Mapy.com).",
                        "Tap a stop to view reachable destinations (diagram, bus numbers, routes) and walking directions (Google Maps / Mapy.com)."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoardTextSecondary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }
        }

        ready.stops.forEach { stop ->
            item(key = "stop_${stop.primaryStopId}") {
                NearbyStopCard(
                    stop = stop,
                    userPoint = ready.currentPoint,
                    isExpanded = uiState.expandedStopId == stop.primaryStopId,
                    selectedRouteKey = if (uiState.expandedStopId == stop.primaryStopId) uiState.selectedRouteKey else null,
                    preferredWalkingMapApp = uiState.preferredWalkingMapApp,
                    onToggleExpand = { onToggleStopExpanded(stop.primaryStopId) },
                    onSelectRouteFilter = onSelectRouteFilter,
                    onOpenDiagramFullScreen = onOpenDiagramFullScreen,
                    onWalkWithMapAppClick = { app -> onWalkWithMapAppClick(stop, app) },
                    onOpenStopOnBoard = { onOpenStopOnBoard(stop) }
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NearbyStopCard(
    stop: NearbyStopItem,
    userPoint: cz.tenerife.doprava.data.location.GeoPoint,
    isExpanded: Boolean,
    selectedRouteKey: String?,
    preferredWalkingMapApp: WalkingMapApp,
    onToggleExpand: () -> Unit,
    onSelectRouteFilter: (String?) -> Unit,
    onOpenDiagramFullScreen: () -> Unit,
    onWalkWithMapAppClick: (WalkingMapApp) -> Unit,
    onOpenStopOnBoard: () -> Unit
) {
    Surface(
        color = BoardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isExpanded) LedAmber.copy(alpha = 0.7f) else BoardBorder
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(LedAmberContainer)
                        .border(1.dp, LedAmber, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#${stop.rank}",
                        style = BoardMonoStyles.platformNumber.copy(fontWeight = FontWeight.ExtraBold),
                        color = LedAmber
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stop.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = BoardTextPrimary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val lang = LocalAppLanguage.current
                        val distLabel = "${TenerifeGeoHelper.formatDistance(stop.distanceMeters, lang)} · ~${stop.walkingMinutes} " +
                            tr("min pěšky", "min walk")
                        Surface(
                            color = BoardSurfaceElevated,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, BoardBorder),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Text(
                                text = distLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF38BDF8),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }

                        if (stop.isTransferHub) {
                            Surface(
                                color = LedAmberContainer,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Text(
                                    text = tr("Přestup (T)", "Transfer (T)"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LedAmber,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (stop.isBidirectional) {
                            Surface(
                                color = StatusOnTimeContainer,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Text(
                                    text = tr("Oba směry", "Both directions"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusOnTime,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = "ID ${stop.allStopCodes.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BoardTextMuted,
                            modifier = Modifier.align(Alignment.CenterVertically),
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                    }

                    if (stop.lineBadges.isNotEmpty()) {
                        val previewBadges = stop.lineBadges.take(12)
                        val hiddenCount = stop.lineBadges.size - previewBadges.size
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            previewBadges.forEach { badge ->
                                CompactBusChip(
                                    lineNumber = badge.shortName,
                                    colorHex = badge.colorHex,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                            if (hiddenCount > 0) {
                                Text(
                                    text = tr("+$hiddenCount další", "+$hiddenCount more"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BoardTextSecondary,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }
                    }
                }

                Icon(
                    imageVector = if (isExpanded) {
                        Icons.Outlined.KeyboardArrowUp
                    } else {
                        Icons.Outlined.KeyboardArrowDown
                    },
                    contentDescription = if (isExpanded) tr("Sbalit", "Collapse") else tr("Rozbalit", "Expand"),
                    tint = LedAmber
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = BoardDivider)

                    // Primary stop actions: Walking (Google Maps / Mapy.com) + Departure Board
                    val cardLang = LocalAppLanguage.current
                    val alternateMapApp = if (preferredWalkingMapApp == WalkingMapApp.GOOGLE_MAPS) {
                        WalkingMapApp.MAPY_COM
                    } else {
                        WalkingMapApp.GOOGLE_MAPS
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onWalkWithMapAppClick(preferredWalkingMapApp) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LedAmber,
                                contentColor = BoardBackground
                            ),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NearMe,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr(
                                    "Pěšky (${preferredWalkingMapApp.localizedLabel(cardLang)})",
                                    "Walk (${preferredWalkingMapApp.localizedLabel(cardLang)})"
                                ),
                                fontWeight = FontWeight.Bold,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }

                        OutlinedButton(
                            onClick = { onWalkWithMapAppClick(alternateMapApp) },
                            border = BorderStroke(1.dp, LedAmber.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LedAmber),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NearMe,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr(
                                    "Pěšky (${alternateMapApp.localizedLabel(cardLang)})",
                                    "Walk (${alternateMapApp.localizedLabel(cardLang)})"
                                ),
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenStopOnBoard,
                            border = BorderStroke(1.dp, BoardBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BoardTextPrimary),
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr("Odjezdová tabule", "Departure board"),
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                    }

                    if (stop.isLoadingRoutes) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = LedAmber,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = tr(
                                    "Načítám autobusové linky a diagram cílů…",
                                    "Loading bus lines and destination diagram…"
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = BoardTextSecondary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                    } else if (stop.reachableRoutes.isEmpty()) {
                        Text(
                            text = tr(
                                "Pro tuto zastávku se nepodařilo načíst podrobné trasy linek.",
                                "Could not load detailed line routes for this stop."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoardTextSecondary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tr(
                                    "Kam se odsud dostanete – diagram",
                                    "Where you can go from here – diagram"
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = BoardTextPrimary,
                                modifier = Modifier.weight(1f),
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                            IconButton(onClick = onOpenDiagramFullScreen) {
                                Icon(
                                    imageVector = Icons.Outlined.Fullscreen,
                                    contentDescription = tr("Mapa na celou obrazovku", "Full screen map"),
                                    tint = LedAmber
                                )
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedRouteKey == null,
                                onClick = { onSelectRouteFilter(null) },
                                label = {
                                    Text(
                                        text = tr(
                                            "Všechny (${stop.reachableRoutes.size})",
                                            "All (${stop.reachableRoutes.size})"
                                        ),
                                        softWrap = true,
                                        maxLines = Int.MAX_VALUE
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = LedAmberContainer,
                                    selectedLabelColor = LedAmber,
                                    labelColor = BoardTextSecondary
                                ),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            stop.reachableRoutes.take(12).forEach { route ->
                                FilterChip(
                                    selected = selectedRouteKey == route.key,
                                    onClick = { onSelectRouteFilter(route.key) },
                                    label = {
                                        Text(
                                            text = route.shortName,
                                            style = BoardMonoStyles.platformNumber
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(route.colorHex).copy(alpha = 0.25f),
                                        selectedLabelColor = Color(route.colorHex),
                                        labelColor = BoardTextPrimary
                                    ),
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }

                        StopReachabilityCanvas(
                            userPoint = userPoint,
                            originStop = stop,
                            routes = stop.reachableRoutes,
                            selectedRouteKey = selectedRouteKey,
                            interactiveZoom = false,
                            onOpenFullScreen = onOpenDiagramFullScreen,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                        )

                        Text(
                            text = tr(
                                "Odjíždějící linky a trasy (${stop.reachableRoutes.size})",
                                "Departing bus lines & routes (${stop.reachableRoutes.size})"
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = BoardTextPrimary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )

                        stop.reachableRoutes.forEach { route ->
                            ReachableRouteCard(route = route)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReachableRouteCard(
    route: ReachableRoute
) {
    var showAllStops by remember(route.key) { mutableStateOf(false) }

    Surface(
        color = BoardSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BoardDivider)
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
                    lineNumber = route.shortName,
                    colorHex = route.colorHex
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "→ ${route.destinationName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = BoardTextPrimary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    val metaParts = buildList {
                        add(tr("${route.onwardStops.size} zastávek", "${route.onwardStops.size} stops"))
                        if (route.estimatedMinutes != null) {
                            add("~${route.estimatedMinutes} min")
                        }
                    }
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = BoardTextSecondary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                }
            }

            // Key schematic chain
            val chainText = route.keyStops.joinToString(" → ") { stop ->
                if (stop.isTransferHub) "(T) ${stop.name}" else stop.name
            }
            Text(
                text = chainText,
                style = MaterialTheme.typography.bodySmall,
                color = BoardTextSecondary,
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )

            if (route.onwardStops.size > route.keyStops.size) {
                Text(
                    text = if (showAllStops) {
                        tr("Skrýt kompletní seznam zastávek", "Hide full stop list")
                    } else {
                        tr(
                            "Zobrazit všech ${route.onwardStops.size} zastávek na trase",
                            "Show all ${route.onwardStops.size} stops along route"
                        )
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = LedAmber,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { showAllStops = !showAllStops }
                        .padding(vertical = 2.dp),
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }

            AnimatedVisibility(visible = showAllStops) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    route.onwardStops.forEachIndexed { idx, stop ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (stop.isTransferHub) 18.dp else 10.dp)
                                    .clip(CircleShape)
                                    .background(if (stop.isTransferHub) LedAmberContainer else Color.Transparent)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (stop.isTransferHub) LedAmber else Color(route.colorHex),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (stop.isTransferHub) {
                                    Text(
                                        text = "T",
                                        style = BoardMonoStyles.platformNumber,
                                        color = LedAmber
                                    )
                                }
                            }
                            Text(
                                text = "${idx + 1}. ${stop.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (idx == 0 || idx == route.onwardStops.lastIndex) {
                                    BoardTextPrimary
                                } else {
                                    BoardTextSecondary
                                },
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
private fun CompactBusChip(
    lineNumber: String,
    colorHex: Long,
    modifier: Modifier = Modifier
) {
    val bg = Color(colorHex)
    val fg = if (bg.luminance() > 0.45f) Color(0xFF0B0F14) else Color(0xFFF8FAFC)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = lineNumber,
            style = BoardMonoStyles.platformNumber.copy(fontWeight = FontWeight.ExtraBold),
            color = fg,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullScreenReachabilityDialog(
    ready: NearbyStopsStatus.Ready,
    stop: NearbyStopItem,
    selectedRouteKey: String?,
    preferredWalkingMapApp: WalkingMapApp,
    onSelectRouteFilter: (String?) -> Unit,
    onWalkWithMapAppClick: (WalkingMapApp) -> Unit,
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
                    .navigationBarsPadding()
            ) {
                Surface(color = BoardSurface, tonalElevation = 0.dp) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = tr("Zavřít mapu", "Close map"),
                                    tint = BoardTextPrimary
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.DirectionsBus,
                                contentDescription = null,
                                tint = LedAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            val lang = LocalAppLanguage.current
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stop.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BoardTextPrimary,
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE
                                )
                                Text(
                                    text = "${TenerifeGeoHelper.formatDistance(stop.distanceMeters, lang)} · " +
                                        tr(
                                            "${stop.reachableRoutes.size} odjíždějících tras · pinch-to-zoom",
                                            "${stop.reachableRoutes.size} departing routes · pinch-to-zoom"
                                        ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BoardTextSecondary,
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE
                                )
                            }
                            LanguageFlagButton(
                                language = lang,
                                onToggleLanguage = LocalToggleAppLanguage.current
                            )
                        }

                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedRouteKey == null,
                                onClick = { onSelectRouteFilter(null) },
                                label = { Text(tr("Všechny", "All")) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = LedAmberContainer,
                                    selectedLabelColor = LedAmber,
                                    labelColor = BoardTextSecondary
                                ),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            stop.reachableRoutes.take(10).forEach { route ->
                                FilterChip(
                                    selected = selectedRouteKey == route.key,
                                    onClick = { onSelectRouteFilter(route.key) },
                                    label = {
                                        Text(
                                            text = route.shortName,
                                            style = BoardMonoStyles.platformNumber
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(route.colorHex).copy(alpha = 0.25f),
                                        selectedLabelColor = Color(route.colorHex),
                                        labelColor = BoardTextPrimary
                                    ),
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                            val dialogLang = LocalAppLanguage.current
                            OutlinedButton(
                                onClick = { onWalkWithMapAppClick(preferredWalkingMapApp) },
                                border = BorderStroke(1.dp, LedAmber),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = LedAmber),
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NearMe,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(preferredWalkingMapApp.localizedLabel(dialogLang))
                            }
                        }
                        HorizontalDivider(color = BoardBorder)
                    }
                }

                StopReachabilityCanvas(
                    userPoint = ready.currentPoint,
                    originStop = stop,
                    routes = stop.reachableRoutes,
                    selectedRouteKey = selectedRouteKey,
                    interactiveZoom = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(10.dp)
                )
            }
        }
    }
}

private fun localizeNearbyAreaLabel(area: String, lang: AppLanguage): String {
    if (lang == AppLanguage.CS) return area
    return area
        .replace("· Pobřeží", "· Coast")
        .replace("· Jih", "· South")
}
