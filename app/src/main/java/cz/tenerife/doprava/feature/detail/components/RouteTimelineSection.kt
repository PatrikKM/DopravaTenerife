package cz.tenerife.doprava.feature.detail.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.tenerife.doprava.core.i18n.DynamicTextLocalizer
import cz.tenerife.doprava.core.i18n.LocalAppLanguage
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.RouteStop
import cz.tenerife.doprava.core.model.StopRole
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardDivider
import cz.tenerife.doprava.core.ui.theme.BoardMonoStyles
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextMuted
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.core.ui.theme.StatusOnTime

/**
 * Vertical timeline displaying the trip's route from the boarding station (`ORIGIN`) to the
 * final destination (`DESTINATION`). If the bus arrives from earlier stops (`PRECEDING`),
 * those stops can be toggled open in a visually muted style.
 */
@Composable
fun RouteTimelineSection(
    activeTripId: String,
    stops: List<RouteStop>,
    lineColorHex: Long,
    delayMinutes: Int,
    modifier: Modifier = Modifier
) {
    val lineColor = Color(lineColorHex)
    var showPrecedingStops by rememberSaveable(activeTripId) { mutableStateOf(false) }

    val precedingStops = stops.filter { it.role == StopRole.PRECEDING }
    val forwardStops = stops.filter { it.role != StopRole.PRECEDING }
    val visibleStops = if (showPrecedingStops) stops else forwardStops

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr("Trasa spoje", "Trip route"),
                style = MaterialTheme.typography.titleMedium,
                color = BoardTextPrimary
            )
            Text(
                text = tr("${forwardStops.size} zastávek", "${forwardStops.size} stops"),
                style = MaterialTheme.typography.labelMedium,
                color = BoardTextSecondary
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = BoardSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, BoardBorder)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (precedingStops.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BoardSurfaceElevated)
                            .clickable { showPrecedingStops = !showPrecedingStops }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (showPrecedingStops) {
                                tr(
                                    "Skrýt předchozí úsek (${precedingStops.size} zastávek)",
                                    "Hide previous section (${precedingStops.size} stops)"
                                )
                            } else {
                                tr(
                                    "Spoj přijíždí z ${precedingStops.first().name} (+${precedingStops.size} zast.)",
                                    "Arriving from ${precedingStops.first().name} (+${precedingStops.size} stops)"
                                )
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = BoardTextSecondary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showPrecedingStops) {
                                Icons.Outlined.KeyboardArrowUp
                            } else {
                                Icons.Outlined.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = BoardTextSecondary
                        )
                    }
                    HorizontalDivider(color = BoardDivider)
                }

                AnimatedContent(
                    targetState = Triple(activeTripId, showPrecedingStops, visibleStops),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "route_timeline_transition"
                ) { (_, _, animatedStops) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        animatedStops.forEachIndexed { index, stop ->
                            TimelineStopRow(
                                stop = stop,
                                isFirst = index == 0,
                                isLast = index == animatedStops.lastIndex,
                                lineColor = lineColor,
                                hasDelay = delayMinutes > 0
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineStopRow(
    stop: RouteStop,
    isFirst: Boolean,
    isLast: Boolean,
    lineColor: Color,
    hasDelay: Boolean
) {
    val isPreceding = stop.role == StopRole.PRECEDING
    val isEndpoint = stop.role == StopRole.ORIGIN || stop.role == StopRole.DESTINATION
    val scheduledText = stop.scheduledTime.format(SystemCanaryClock.TIME_FORMATTER)
    val estimatedText = stop.estimatedTime.format(SystemCanaryClock.TIME_FORMATTER)

    val nodeColor = when (stop.role) {
        StopRole.PRECEDING -> BoardTextMuted
        StopRole.ORIGIN -> StatusOnTime
        StopRole.DESTINATION -> LedAmber
        StopRole.INTERMEDIATE -> lineColor
    }

    val railColor = if (isPreceding) {
        BoardTextMuted.copy(alpha = 0.45f)
    } else {
        lineColor.copy(alpha = 0.75f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 60.dp)
                .padding(top = 6.dp, bottom = if (isLast) 2.dp else 14.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = if (hasDelay) estimatedText else scheduledText,
                style = BoardMonoStyles.stopTime,
                color = when {
                    isPreceding -> BoardTextMuted
                    isEndpoint -> BoardTextPrimary
                    else -> BoardTextSecondary
                },
                maxLines = 1,
                softWrap = false
            )
            if (hasDelay && estimatedText != scheduledText) {
                Text(
                    text = scheduledText,
                    style = MaterialTheme.typography.labelSmall,
                    color = BoardTextMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Box(
            modifier = Modifier
                .width(34.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            Canvas(modifier = Modifier.fillMaxHeight().width(34.dp)) {
                val centerX = size.width / 2f
                val dotY = 16.dp.toPx()
                val dashedEffect = if (isPreceding) {
                    PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                } else {
                    null
                }

                if (!isFirst) {
                    drawLine(
                        color = railColor,
                        start = Offset(centerX, 0f),
                        end = Offset(centerX, dotY),
                        strokeWidth = 3.dp.toPx(),
                        pathEffect = dashedEffect
                    )
                }
                if (!isLast) {
                    drawLine(
                        color = railColor,
                        start = Offset(centerX, dotY),
                        end = Offset(centerX, size.height),
                        strokeWidth = 3.dp.toPx(),
                        pathEffect = dashedEffect
                    )
                }

                if (isEndpoint) {
                    drawCircle(
                        color = nodeColor,
                        radius = 7.dp.toPx(),
                        center = Offset(centerX, dotY)
                    )
                    drawCircle(
                        color = Color(0xFF0B0F14),
                        radius = 3.dp.toPx(),
                        center = Offset(centerX, dotY)
                    )
                } else {
                    drawCircle(
                        color = BoardSurface,
                        radius = if (isPreceding) 4.dp.toPx() else 5.dp.toPx(),
                        center = Offset(centerX, dotY)
                    )
                    drawCircle(
                        color = nodeColor,
                        radius = if (isPreceding) 4.dp.toPx() else 5.dp.toPx(),
                        center = Offset(centerX, dotY),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 4.dp, bottom = if (isLast) 2.dp else 14.dp)
        ) {
            val lang = LocalAppLanguage.current
            if (isEndpoint) {
                val roleLabel = if (stop.role == StopRole.ORIGIN) {
                    tr("NÁSTUPNÍ STANICE", "BOARDING STATION")
                } else {
                    tr("CÍLOVÁ STANICE", "DESTINATION")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = roleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = nodeColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(nodeColor.copy(alpha = 0.14f))
                            .border(1.dp, nodeColor.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    stop.platform?.let { bay ->
                        Text(
                            text = bay,
                            style = BoardMonoStyles.platformNumber,
                            color = BoardTextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            Text(
                text = stop.name,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isEndpoint) FontWeight.Bold else FontWeight.Normal
                ),
                color = when {
                    isPreceding -> BoardTextMuted
                    isEndpoint -> BoardTextPrimary
                    else -> BoardTextPrimary.copy(alpha = 0.9f)
                },
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )

            val metaParts = buildList {
                if (isPreceding) {
                    add(tr("Předchozí zastávka", "Previous stop"))
                }
                add(tr("Zastávka ${stop.titsaStopCode}", "Stop ${stop.titsaStopCode}"))
                if (!isEndpoint && stop.platform != null) {
                    add(DynamicTextLocalizer.localizePlatformLabel(stop.platform, lang))
                }
                if (stop.note != null) {
                    add(stop.note)
                }
            }
            Text(
                text = metaParts.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = BoardTextMuted
            )
        }
    }
}
