package cz.tenerife.doprava.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.LocalAppLanguage
import cz.tenerife.doprava.core.i18n.LocalSetAppLanguage
import cz.tenerife.doprava.core.i18n.LocalToggleAppLanguage
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.LiveRefreshInterval
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.core.ui.components.LanguageFlagButton
import cz.tenerife.doprava.core.ui.components.LanguageSelectorRow
import cz.tenerife.doprava.core.ui.theme.BoardBackground
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardDivider
import cz.tenerife.doprava.core.ui.theme.BoardMonoStyles
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.core.ui.theme.LedAmberContainer
import cz.tenerife.doprava.core.ui.theme.StatusMajorDelay
import cz.tenerife.doprava.core.ui.theme.StatusMajorDelayContainer
import cz.tenerife.doprava.data.gtfs.GtfsSyncState
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.errorEvents.collectLatest { message ->
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = tr(AppLanguageState.current, "Opakovat", "Retry"),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.onSyncGtfsNow()
            } else {
                viewModel.onDismissSyncError()
            }
        }
    }

    SettingsScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBackClick = onBackClick,
        onSyncGtfsNow = viewModel::onSyncGtfsNow,
        onToggleAutoWifiSync = viewModel::onToggleAutoGtfsWifiSync,
        onSelectLiveInterval = viewModel::onSelectLiveRefreshInterval,
        onRemoveCustomStation = viewModel::onRemoveCustomStation
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBackClick: () -> Unit,
    onSyncGtfsNow: () -> Unit,
    onToggleAutoWifiSync: (Boolean) -> Unit,
    onSelectLiveInterval: (LiveRefreshInterval) -> Unit,
    onRemoveCustomStation: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val toggleLanguage = LocalToggleAppLanguage.current
    val setLanguage = LocalSetAppLanguage.current
    val isSyncing = uiState.gtfsSyncState is GtfsSyncState.Downloading ||
        uiState.gtfsSyncState is GtfsSyncState.Importing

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
            Box {
                TopAppBar(
                    title = {
                        Text(
                            text = tr("Nastavení", "Settings"),
                            style = MaterialTheme.typography.titleLarge,
                            color = BoardTextPrimary
                        )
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
                            language = lang,
                            onToggleLanguage = toggleLanguage,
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "language_card") {
                SettingsSectionCard(title = tr("Jazyk aplikace", "App language")) {
                    Text(
                        text = tr(
                            "Přepněte jazyk celé aplikace okamžitě klepnutím na vlajku.",
                            "Switch the entire app language immediately by tapping a flag."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LanguageSelectorRow(
                        language = lang,
                        onSelectLanguage = setLanguage
                    )
                }
            }

            item(key = "gtfs_card") {
                SettingsSectionCard(title = tr("Databáze jízdních řádů (GTFS)", "Timetable database (GTFS)")) {
                    if (uiState.hasGtfsData) {
                        Text(
                            text = tr(
                                "Naposledy aktualizováno: ${uiState.gtfsLastUpdatedFormatted ?: "—"}",
                                "Last updated: ${uiState.gtfsLastUpdatedFormatted ?: "—"}"
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoardTextPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatBox(
                                label = tr("ZASTÁVKY", "STOPS"),
                                value = uiState.stopsCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            StatBox(
                                label = tr("LINKY", "LINES"),
                                value = uiState.routesCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            StatBox(
                                label = tr("SPOJE", "TRIPS"),
                                value = uiState.tripsCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Text(
                            text = tr(
                                "Lokální GTFS databáze zatím neobsahuje žádná data TITSA.",
                                "The local GTFS database does not contain any TITSA data yet."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoardTextSecondary
                        )
                    }

                    if (isSyncing) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val progressText = when (val s = uiState.gtfsSyncState) {
                            is GtfsSyncState.Downloading -> s.progressPercent?.let {
                                tr(
                                    "Stahování jízdních řádů TITSA… $it %",
                                    "Downloading TITSA timetables… $it %"
                                )
                            } ?: tr("Stahování jízdních řádů TITSA…", "Downloading TITSA timetables…")
                            is GtfsSyncState.Importing -> {
                                val rowsWord = tr("řádků", "rows")
                                "${s.stageLabel} (${s.processedRows} $rowsWord)"
                            }
                            GtfsSyncState.Idle, is GtfsSyncState.Success, is GtfsSyncState.Error -> ""
                        }
                        Text(
                            text = progressText,
                            style = MaterialTheme.typography.labelMedium,
                            color = LedAmber
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = LedAmber,
                            trackColor = BoardBorder
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onSyncGtfsNow,
                        enabled = !isSyncing,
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
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text(
                            text = if (isSyncing) {
                                tr("Probíhá aktualizace…", "Updating…")
                            } else {
                                tr("Aktualizovat jízdní řády nyní", "Update timetables now")
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            item(key = "background_sync_card") {
                SettingsSectionCard(title = tr("Automatická aktualizace GTFS", "Automatic GTFS update")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = tr("Aktualizovat na pozadí přes Wi-Fi", "Update in background over Wi-Fi"),
                                style = MaterialTheme.typography.titleSmall,
                                color = BoardTextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tr(
                                    "Jednou za 7 dní při připojení k neomezené Wi-Fi a dostatečné baterii.",
                                    "Once every 7 days when on unmetered Wi-Fi with sufficient battery."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = BoardTextSecondary
                            )
                        }
                        Switch(
                            checked = uiState.autoGtfsWifiSyncEnabled,
                            onCheckedChange = onToggleAutoWifiSync,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = BoardBackground,
                                checkedTrackColor = LedAmber,
                                uncheckedThumbColor = BoardTextSecondary,
                                uncheckedTrackColor = BoardSurfaceElevated
                            )
                        )
                    }
                }
            }

            item(key = "live_interval_card") {
                SettingsSectionCard(title = tr("Interval obnovování živých odjezdů", "Live departure refresh interval")) {
                    Text(
                        text = tr(
                            "Určuje, jak často se při zobrazené tabuli stahují aktuální odpočty z webu TITSA.",
                            "Controls how often live countdowns are fetched from TITSA while viewing a station board."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiveRefreshInterval.entries.forEach { interval ->
                            val selected = uiState.liveRefreshInterval == interval
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectLiveInterval(interval) },
                                label = {
                                    Text(
                                        text = interval.localizedLabel(lang),
                                        style = BoardMonoStyles.platformNumber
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
                }
            }

            item(key = "custom_stations_card") {
                SettingsSectionCard(title = tr("Vlastní přidané stanice", "Custom added stations")) {
                    if (uiState.customStations.isEmpty()) {
                        Text(
                            text = tr(
                                "Zatím jste nepřidali žádnou vlastní zastávku. Přidat ji můžete v přepínači stanic na odjezdové tabuli.",
                                "You have not added any custom stops yet. Add one from the search screen or station switcher."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoardTextSecondary
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.customStations.forEach { station ->
                                CustomStationRow(
                                    station = station,
                                    onRemoveClick = { onRemoveCustomStation(station.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BoardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BoardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = LedAmber
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(BoardSurfaceElevated)
            .border(1.dp, BoardBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = BoardTextSecondary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = BoardMonoStyles.departureTime,
            color = BoardTextPrimary
        )
    }
}

@Composable
private fun CustomStationRow(
    station: StationConfig,
    onRemoveClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BoardSurfaceElevated)
            .border(1.dp, BoardBorder, RoundedCornerShape(10.dp))
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = station.stationName,
                style = MaterialTheme.typography.titleSmall,
                color = BoardTextPrimary,
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )
            Text(
                text = "TITSA ${station.titsaStopIds.joinToString()}",
                style = BoardMonoStyles.platformNumber,
                color = BoardTextSecondary
            )
        }
        IconButton(onClick = onRemoveClick) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = tr(
                    "Odebrat stanici ${station.stationName}",
                    "Remove station ${station.stationName}"
                ),
                tint = StatusMajorDelay
            )
        }
    }
}
