package cz.tenerife.doprava.feature.board.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardMonoStyles
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextMuted
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.data.gtfs.StopSearchGroup

/**
 * Dialog allowing users to search any stop or city directly in the local Room `gtfs_stops`
 * table and save it to their station switcher list, automatically grouping opposite-direction poles.
 */
@Composable
fun AddStationDialog(
    hasGtfsData: Boolean,
    searchResults: List<StopSearchGroup>,
    onSearchQueryChange: (String) -> Unit,
    onSelectStopGroup: (StopSearchGroup) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        containerColor = BoardSurface,
        titleContentColor = BoardTextPrimary,
        textContentColor = BoardTextSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddLocationAlt,
                    contentDescription = null,
                    tint = LedAmber
                )
                Text(
                    text = tr("Přidat stanici z GTFS", "Add station from GTFS"),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!hasGtfsData) {
                    Text(
                        text = tr(
                            "Pro vyhledávání všech zastávek na Tenerife nejprve stáhněte offline jízdní řády TITSA (GTFS).",
                            "Download offline TITSA timetables (GTFS) first to search all Tenerife bus stops."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextSecondary
                    )
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { next ->
                            query = next
                            onSearchQueryChange(next)
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = tr(
                                    "Název zastávky, město nebo kód (min. 2 znaky)…",
                                    "Stop name, town, or code (min. 2 chars)…"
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
                            if (query.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        query = ""
                                        onSearchQueryChange("")
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Clear,
                                        contentDescription = tr("Vymazat", "Clear"),
                                        tint = BoardTextSecondary
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BoardSurfaceElevated,
                            unfocusedContainerColor = BoardSurfaceElevated,
                            focusedBorderColor = LedAmber,
                            unfocusedBorderColor = BoardBorder,
                            cursorColor = LedAmber,
                            focusedTextColor = BoardTextPrimary,
                            unfocusedTextColor = BoardTextPrimary
                        )
                    )

                    when {
                        query.trim().length < 2 -> {
                            Text(
                                text = tr(
                                    "Zadejte např. „Adeje“, „Candelaria“, „Icod“ nebo kód zastávky.",
                                    "Enter e.g. “Adeje”, “Candelaria”, “Icod” or a stop code."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = BoardTextMuted
                            )
                        }
                        searchResults.isEmpty() -> {
                            Text(
                                text = tr(
                                    "Žádná zastávka v lokální GTFS databázi neodpovídá dotazu.",
                                    "No stop in the local GTFS database matches your query."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = BoardTextSecondary
                            )
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 280.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    items = searchResults,
                                    key = { it.primaryStop.stopId }
                                ) { group ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onSelectStopGroup(group) },
                                        color = BoardSurfaceElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, BoardBorder)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = group.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = BoardTextPrimary,
                                                softWrap = true,
                                                maxLines = Int.MAX_VALUE
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            val subtitle = if (group.isBidirectional) {
                                                val stopWord = if (group.stops.size in 2..4) {
                                                    "zastávky"
                                                } else {
                                                    "zastávek"
                                                }
                                                tr(
                                                    "Oba směry (${group.stops.size} $stopWord) · TITSA ${group.allStopCodes.joinToString()}",
                                                    "Both directions (${group.stops.size} stops) · TITSA ${group.allStopCodes.joinToString()}"
                                                )
                                            } else {
                                                tr("Kód TITSA: ${group.allStopCodes.first()}", "TITSA code: ${group.allStopCodes.first()}") +
                                                    (group.primaryStop.platformCode?.let { " · Dársena $it" } ?: "")
                                            }
                                            Text(
                                                text = subtitle,
                                                style = BoardMonoStyles.platformNumber,
                                                color = LedAmber,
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
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = tr("Zavřít", "Close"), color = LedAmber)
            }
        }
    )
}
