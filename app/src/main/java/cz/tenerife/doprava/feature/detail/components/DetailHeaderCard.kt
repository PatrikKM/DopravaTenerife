package cz.tenerife.doprava.feature.detail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cz.tenerife.doprava.core.model.DelayStatus
import cz.tenerife.doprava.core.model.DepartureDetail
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.core.ui.components.DelayStatusBadge
import cz.tenerife.doprava.core.ui.components.DepartureTagsRow
import cz.tenerife.doprava.core.ui.components.LineNumberBadge
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardDivider
import cz.tenerife.doprava.core.ui.theme.BoardMonoStyles
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.core.ui.theme.ModeSimulation
import cz.tenerife.doprava.core.ui.theme.ModeSimulationContainer
import cz.tenerife.doprava.core.ui.theme.StatusMajorDelay
import cz.tenerife.doprava.core.ui.theme.StatusOnTime
import cz.tenerife.doprava.core.ui.theme.StatusSlightDelay
import cz.tenerife.doprava.core.ui.theme.StatusSlightDelayContainer
import java.time.ZonedDateTime

/**
 * Header summary card for Departure Detail.
 * Includes [headerActions] slot reserved for future actions (e.g., favorites, alerts, sharing).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailHeaderCard(
    detail: DepartureDetail,
    currentCanaryTime: ZonedDateTime,
    modifier: Modifier = Modifier,
    headerActions: @Composable RowScope.() -> Unit = {}
) {
    val departure = detail.departure
    val scheduledText = detail.activeScheduledDeparture.format(SystemCanaryClock.TIME_FORMATTER)
    val estimatedText = detail.activeEstimatedDeparture.format(SystemCanaryClock.TIME_FORMATTER)
    val minutesUntil = detail.minutesUntilActiveDeparture(currentCanaryTime)
    val countdownText = SystemCanaryClock.formatCountdown(minutesUntil)
    val platformZone = detail.station.resolvePlatformZone(departure.platform)

    val countdownColor = when (detail.activeDelayStatus) {
        DelayStatus.ON_TIME -> if (minutesUntil <= 5L) LedAmber else StatusOnTime
        DelayStatus.SLIGHT_DELAY -> StatusSlightDelay
        DelayStatus.MAJOR_DELAY -> StatusMajorDelay
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = BoardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BoardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LineNumberBadge(
                    lineNumber = departure.lineNumber,
                    colorHex = departure.lineColorHex,
                    large = true
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = departure.lineType.displayLabel +
                            (departure.tariffZone?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        color = BoardTextSecondary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    val activeBadge = when {
                        detail.activeDayNote != null -> detail.activeDayNote to (ModeSimulation to ModeSimulationContainer)
                        detail.isLastTripOfDay && detail.isShowingOriginalTrip ->
                            "Poslední dnešní spoj" to (StatusSlightDelay to StatusSlightDelayContainer)
                        else -> null
                    }
                    activeBadge?.let { (label, colors) ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.first,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(colors.second)
                                .border(1.dp, colors.first.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    headerActions()
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = departure.originStationName,
                    style = MaterialTheme.typography.titleSmall,
                    color = BoardTextSecondary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
                Text(
                    text = "→ ${detail.activeDestination}",
                    style = MaterialTheme.typography.titleMedium,
                    color = BoardTextPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }

            HorizontalDivider(color = BoardDivider)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricBlock(
                    label = "PLÁNOVANÝ ODJEZD",
                    value = scheduledText
                )
                MetricBlock(
                    label = if (detail.activeIsLiveTracked) "ŽIVĚ PŘEDPOKLÁDANÝ" else "DÁLE DLE ŘÁDU",
                    value = estimatedText,
                    valueColor = if (detail.activeIsLiveTracked && detail.activeDelayMinutes > 0) {
                        countdownColor
                    } else {
                        BoardTextPrimary
                    }
                )
                MetricBlock(
                    label = "ODPOČET",
                    value = countdownText,
                    valueColor = countdownColor
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoBox(
                    label = "NÁSTUPIŠTĚ",
                    value = buildString {
                        append(detail.activePlatformLabel)
                        if (platformZone != null) {
                            append(" ($platformZone)")
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                InfoBox(
                    label = "DOBA JÍZDY",
                    value = "${detail.activeTravelDurationMinutes} min",
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                DelayStatusBadge(
                    delayMinutes = detail.activeDelayMinutes,
                    isLiveTracked = detail.activeIsLiveTracked,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }

            if (departure.tags.isNotEmpty() || departure.operatorNote != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DepartureTagsRow(tags = departure.tags)
                    departure.operatorNote?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoardTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = BoardTextPrimary,
    alignEnd: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = BoardTextSecondary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = BoardMonoStyles.departureTimeLarge,
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun InfoBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(BoardSurfaceElevated)
            .border(1.dp, BoardBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = BoardTextSecondary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = BoardMonoStyles.platformNumber,
            color = BoardTextPrimary
        )
    }
}
