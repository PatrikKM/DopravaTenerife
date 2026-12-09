package cz.tenerife.doprava.feature.board.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.core.ui.components.DataSourceBadge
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
import cz.tenerife.doprava.feature.board.BoardChromeState

/**
 * Station board header bar with:
 * - Prominent `Zpět` button (when a station is open) returning to the unselected search home,
 *   and `Ukončit` button cleanly terminating the application
 * - Full-width station switcher when a station is selected
 * - Live Atlantic/Canary clock + dynamic source badge + Refresh, Settings, and menu
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoardTopBar(
    chromeState: BoardChromeState,
    onSelectStation: (String) -> Unit,
    onBackToSearch: () -> Unit = {},
    onPinStationClick: () -> Unit = {},
    onAddStationClick: () -> Unit,
    onRefreshLiveClick: () -> Unit,
    onSyncGtfsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onTitsaLinesClick: () -> Unit = {},
    onNearbyClick: () -> Unit = {},
    onHelpClick: () -> Unit = {},
    onExitApp: () -> Unit = {},
    modifier: Modifier = Modifier,
    extraActions: @Composable RowScope.() -> Unit = {}
) {
    var stationMenuExpanded by remember { mutableStateOf(false) }
    var actionsMenuExpanded by remember { mutableStateOf(false) }
    val activeStation = chromeState.selectedStation

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = BoardSurface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (activeStation != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(BoardSurfaceElevated)
                            .border(1.dp, BoardBorder, RoundedCornerShape(8.dp))
                            .clickable(onClick = onBackToSearch)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Zpět na vyhledávání",
                            tint = LedAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Zpět",
                            style = MaterialTheme.typography.labelMedium,
                            color = BoardTextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DirectionsBus,
                            contentDescription = null,
                            tint = LedAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Doprava Tenerife",
                            style = MaterialTheme.typography.titleMedium,
                            color = BoardTextPrimary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(StatusMajorDelayContainer)
                        .border(1.dp, StatusMajorDelay.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onExitApp)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PowerSettingsNew,
                        contentDescription = "Ukončit aplikaci",
                        tint = StatusMajorDelay,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Ukončit",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusMajorDelay,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (activeStation != null) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    StationSelectorButton(
                        selectedStation = activeStation,
                        onClick = { stationMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    )

                    val dropdownWidth = (LocalConfiguration.current.screenWidthDp - 32).coerceAtLeast(280).dp
                    DropdownMenu(
                        expanded = stationMenuExpanded,
                        onDismissRequest = { stationMenuExpanded = false },
                        modifier = Modifier
                            .background(BoardSurfaceElevated)
                            .width(dropdownWidth)
                    ) {
                        chromeState.stations.forEach { station ->
                            val isSelected = station.id == activeStation.id
                            DropdownMenuItem(
                                text = {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = station.stationName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isSelected) LedAmber else BoardTextPrimary,
                                            softWrap = true,
                                            maxLines = Int.MAX_VALUE
                                        )
                                        val meta = if (station.titsaStopIds.isNotEmpty()) {
                                            "${station.city} · TITSA ${station.titsaStopIds.joinToString()}"
                                        } else {
                                            station.city
                                        }
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BoardTextSecondary,
                                            softWrap = true,
                                            maxLines = Int.MAX_VALUE
                                        )
                                    }
                                },
                                trailingIcon = {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = LedAmber
                                        )
                                    }
                                },
                                onClick = {
                                    stationMenuExpanded = false
                                    onSelectStation(station.id)
                                }
                            )
                        }

                        HorizontalDivider(color = BoardDivider)

                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Přidat další stanici…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = LedAmber
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.AddLocationAlt,
                                    contentDescription = null,
                                    tint = LedAmber
                                )
                            },
                            onClick = {
                                stationMenuExpanded = false
                                onAddStationClick()
                            }
                        )
                    }
                }

                if (!chromeState.isSelectedStationSaved) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(LedAmberContainer)
                            .border(1.dp, LedAmber.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .clickable(onClick = onPinStationClick)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkAdd,
                            contentDescription = null,
                            tint = LedAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Uložit zastávku mezi oblíbené stanice",
                            style = MaterialTheme.typography.labelMedium,
                            color = LedAmber,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(BoardSurfaceElevated)
                    .border(1.dp, BoardBorder, RoundedCornerShape(8.dp))
                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.CenterVertically),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = LedAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = chromeState.currentCanaryTimeFormatted,
                                style = BoardMonoStyles.clockLarge,
                                color = LedAmber,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        if (activeStation != null) {
                            DataSourceBadge(
                                mode = chromeState.dataSourceMode,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        extraActions()

                        if (activeStation != null) {
                            IconButton(
                                onClick = onRefreshLiveClick,
                                enabled = !chromeState.isRefreshing,
                                modifier = Modifier.size(36.dp)
                            ) {
                                if (chromeState.isRefreshing) {
                                    CircularProgressIndicator(
                                        color = LedAmber,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "Obnovit živá data",
                                        tint = BoardTextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onSettingsClick,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Nastavení",
                                tint = BoardTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { actionsMenuExpanded = true },
                                enabled = !chromeState.isRefreshing,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "Další možnosti",
                                    tint = BoardTextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = actionsMenuExpanded,
                                onDismissRequest = { actionsMenuExpanded = false },
                                modifier = Modifier.background(BoardSurfaceElevated)
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = "Moje poloha",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = BoardTextPrimary,
                                                softWrap = true,
                                                maxLines = Int.MAX_VALUE
                                            )
                                            Text(
                                                text = "3 nejbližší zastávky, diagram a pěší trasa",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BoardTextSecondary,
                                                softWrap = true,
                                                maxLines = Int.MAX_VALUE
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.MyLocation,
                                            contentDescription = null,
                                            tint = LedAmber
                                        )
                                    },
                                    onClick = {
                                        actionsMenuExpanded = false
                                        onNearbyClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = "TITSA linky",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = BoardTextPrimary
                                            )
                                            Text(
                                                text = "Diagram autobusových linek a přestupů (T)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BoardTextSecondary
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.DirectionsBus,
                                            contentDescription = null,
                                            tint = LedAmber
                                        )
                                    },
                                    onClick = {
                                        actionsMenuExpanded = false
                                        onTitsaLinesClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = "Nápověda",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = BoardTextPrimary,
                                                softWrap = true,
                                                maxLines = Int.MAX_VALUE
                                            )
                                            Text(
                                                text = "Průvodce vyhledáváním, živými daty a mapou",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BoardTextSecondary,
                                                softWrap = true,
                                                maxLines = Int.MAX_VALUE
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                                            contentDescription = null,
                                            tint = LedAmber
                                        )
                                    },
                                    onClick = {
                                        actionsMenuExpanded = false
                                        onHelpClick()
                                    }
                                )
                                HorizontalDivider(color = BoardDivider)
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = "Aktualizovat jízdní řády GTFS",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = BoardTextPrimary
                                            )
                                            val subtitle = chromeState.gtfsLastUpdatedFormatted
                                                ?.let { "Naposledy: $it" }
                                                ?: "Stáhnout offline databázi TITSA"
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BoardTextSecondary
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.CloudDownload,
                                            contentDescription = null,
                                            tint = LedAmber
                                        )
                                    },
                                    onClick = {
                                        actionsMenuExpanded = false
                                        onSyncGtfsClick()
                                    }
                                )
                                HorizontalDivider(color = BoardDivider)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Ukončit aplikaci",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = StatusMajorDelay
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.PowerSettingsNew,
                                            contentDescription = null,
                                            tint = StatusMajorDelay
                                        )
                                    },
                                    onClick = {
                                        actionsMenuExpanded = false
                                        onExitApp()
                                    }
                                )
                            }
                        }
                    }
                }

                val statusDetails = buildList {
                    add("Atlantic/Canary · ${chromeState.currentCanaryDateFormatted}")
                    if (activeStation != null &&
                        chromeState.dataSourceMode == DataSourceMode.LIVE_TITSA &&
                        chromeState.lastLiveUpdatedFormatted != null
                    ) {
                        add("Živě: ${chromeState.lastLiveUpdatedFormatted}")
                    }
                    chromeState.gtfsLastUpdatedFormatted?.let { updatedText ->
                        add("GTFS: $updatedText")
                    }
                }
                Text(
                    text = statusDetails.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = BoardTextSecondary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }

            GtfsSyncProgressBanner(syncState = chromeState.gtfsSyncState)
        }
    }
}

@Composable
private fun GtfsSyncProgressBanner(
    syncState: GtfsSyncState
) {
    val isVisible = syncState is GtfsSyncState.Downloading || syncState is GtfsSyncState.Importing

    AnimatedVisibility(visible = isVisible) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(BoardSurfaceElevated)
                .border(1.dp, LedAmber.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudDownload,
                    contentDescription = null,
                    tint = LedAmber,
                    modifier = Modifier.size(18.dp)
                )
                val statusLabel = when (syncState) {
                    is GtfsSyncState.Downloading -> {
                        val pct = syncState.progressPercent
                        if (pct != null) {
                            "Stahování jízdních řádů TITSA… $pct %"
                        } else {
                            val mb = syncState.bytesDownloaded / (1024.0 * 1024.0)
                            "Stahování jízdních řádů TITSA… %.1f MB".format(mb)
                        }
                    }
                    is GtfsSyncState.Importing -> {
                        if (syncState.processedRows > 0) {
                            "${syncState.stageLabel} (${syncState.processedRows} řádků)"
                        } else {
                            syncState.stageLabel
                        }
                    }
                    else -> ""
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = BoardTextPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }

            when (syncState) {
                is GtfsSyncState.Downloading -> {
                    val pct = syncState.progressPercent
                    if (pct != null) {
                        LinearProgressIndicator(
                            progress = { (pct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = LedAmber,
                            trackColor = BoardBorder
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = LedAmber,
                            trackColor = BoardBorder
                        )
                    }
                }
                is GtfsSyncState.Importing -> {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = LedAmber,
                        trackColor = BoardBorder
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun StationSelectorButton(
    selectedStation: StationConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(BoardSurfaceElevated)
            .border(1.dp, BoardBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.LocationOn,
            contentDescription = null,
            tint = LedAmber,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = selectedStation.stationName,
                style = MaterialTheme.typography.titleMedium,
                color = BoardTextPrimary,
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = selectedStation.subtitle ?: selectedStation.city,
                style = MaterialTheme.typography.labelSmall,
                color = BoardTextSecondary,
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )
        }
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = "Vybrat stanici",
            tint = BoardTextSecondary
        )
    }
}
