package cz.tenerife.doprava.feature.board.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cz.tenerife.doprava.core.i18n.DynamicTextLocalizer
import cz.tenerife.doprava.core.i18n.LocalAppLanguage
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.DelayStatus
import cz.tenerife.doprava.core.model.Departure
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.core.ui.components.DelayStatusBadge
import cz.tenerife.doprava.core.ui.components.DepartureTagsRow
import cz.tenerife.doprava.core.ui.components.LineNumberBadge
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardMonoStyles
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextMuted
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.core.ui.theme.StatusMajorDelay
import cz.tenerife.doprava.core.ui.theme.StatusOnTime
import cz.tenerife.doprava.core.ui.theme.StatusSlightDelay
import java.time.ZonedDateTime

/**
 * Single departure row styled after a station LED/LCD departure board.
 * Separates the destination header from the platform/status/favorite meta row so long
 * destination names remain readable without truncation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DepartureRowCard(
    departure: Departure,
    currentCanaryTime: ZonedDateTime,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val scheduledFormatted = departure.scheduledDeparture.format(SystemCanaryClock.TIME_FORMATTER)
    val estimatedFormatted = departure.estimatedDeparture.format(SystemCanaryClock.TIME_FORMATTER)
    val minutesUntil = departure.minutesUntilDeparture(currentCanaryTime)
    val countdownText = SystemCanaryClock.formatCountdown(minutesUntil, lang)
    val countdownColor = when (departure.delayStatus) {
        DelayStatus.ON_TIME -> if (minutesUntil <= 5L) LedAmber else StatusOnTime
        DelayStatus.SLIGHT_DELAY -> StatusSlightDelay
        DelayStatus.MAJOR_DELAY -> StatusMajorDelay
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = BoardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BoardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LineNumberBadge(
                    lineNumber = departure.lineNumber,
                    colorHex = departure.lineColorHex
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = scheduledFormatted,
                        style = BoardMonoStyles.departureTime,
                        color = BoardTextPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (departure.isLiveTracked && departure.delayMinutes > 0) {
                        Text(
                            text = "${tr("oček.", "est.")} $estimatedFormatted",
                            style = BoardMonoStyles.platformNumber,
                            color = BoardTextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = countdownText,
                        style = BoardMonoStyles.countdown,
                        color = countdownColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Text(
                text = departure.destination,
                style = MaterialTheme.typography.titleMedium,
                color = BoardTextPrimary,
                softWrap = true,
                maxLines = Int.MAX_VALUE,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PlatformPill(label = DynamicTextLocalizer.localizePlatformLabel(departure.platformLabel, lang))
                    DelayStatusBadge(
                        delayMinutes = departure.delayMinutes,
                        isLiveTracked = departure.isLiveTracked
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (departure.isFavorite) {
                            Icons.Filled.Star
                        } else {
                            Icons.Outlined.StarOutline
                        },
                        contentDescription = if (departure.isFavorite) {
                            tr("Odebrat linku z oblíbených", "Remove line from favorites")
                        } else {
                            tr("Přidat linku do oblíbených", "Add line to favorites")
                        },
                        tint = if (departure.isFavorite) LedAmber else BoardTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (departure.tags.isNotEmpty() || departure.operatorNote != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DepartureTagsRow(tags = departure.tags)
                    departure.operatorNote?.let { note ->
                        Text(
                            text = DynamicTextLocalizer.localizeTagOrZone(note, lang),
                            style = MaterialTheme.typography.bodyMedium,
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

@Composable
private fun PlatformPill(
    label: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = label,
        style = BoardMonoStyles.platformNumber,
        color = BoardTextPrimary,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(BoardSurfaceElevated)
            .border(1.dp, BoardBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
