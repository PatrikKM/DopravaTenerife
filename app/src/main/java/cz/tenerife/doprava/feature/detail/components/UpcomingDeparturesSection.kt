package cz.tenerife.doprava.feature.detail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import cz.tenerife.doprava.core.model.UpcomingTrip
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.core.ui.components.DelayStatusBadge
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardMonoStyles
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.core.ui.theme.LedAmberContainer
import cz.tenerife.doprava.core.ui.theme.ModeSimulation
import cz.tenerife.doprava.core.ui.theme.ModeSimulationContainer
import java.time.ZonedDateTime

/**
 * Displays up to 5 subsequent departures of the same line in the same direction.
 * Handles end-of-day rollovers (`"Zítra"`) and last-trip-of-day states cleanly.
 */
@Composable
fun UpcomingDeparturesSection(
    lineNumber: String,
    upcomingTrips: List<UpcomingTrip>,
    activeTripId: String,
    isShowingOriginalTrip: Boolean,
    isLastTripOfDay: Boolean,
    currentCanaryTime: ZonedDateTime,
    onSelectTrip: (String) -> Unit,
    onResetToOriginalTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val heading = if (upcomingTrips.size == 5 || upcomingTrips.isEmpty()) {
                    tr("Následujících 5 spojů", "Next 5 departures")
                } else {
                    tr("Následující spoje (${upcomingTrips.size})", "Next departures (${upcomingTrips.size})")
                }
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleMedium,
                    color = BoardTextPrimary
                )
                val subtitle = when {
                    isLastTripOfDay && upcomingTrips.isNotEmpty() ->
                        tr(
                            "Poslední dnešní spoj · níže jsou první spoje zítra",
                            "Last trip today · first departures tomorrow below"
                        )
                    upcomingTrips.isEmpty() ->
                        tr(
                            "Linka $lineNumber · dnes již další spoje nejedou",
                            "Line $lineNumber · no more departures today"
                        )
                    else ->
                        tr(
                            "Linka $lineNumber · kliknutím přepnete trasu spoje",
                            "Line $lineNumber · tap to view trip route"
                        )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = BoardTextSecondary
                )
            }

            if (!isShowingOriginalTrip) {
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onResetToOriginalTrip,
                    border = BorderStroke(1.dp, LedAmber.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LedAmber)
                ) {
                    Text(
                        text = tr("Původní spoj", "Original trip"),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        if (upcomingTrips.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = BoardSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BoardBorder)
            ) {
                Text(
                    text = tr(
                        "Toto je poslední naplánovaný spoj této linky ve zvoleném směru v aktuálním jízdním řádu.",
                        "This is the last scheduled departure of this line in this direction in the current timetable."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoardTextSecondary,
                    modifier = Modifier.padding(14.dp)
                )
            }
            return
        }

        val lang = LocalAppLanguage.current
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            upcomingTrips.forEachIndexed { index, trip ->
                val isSelected = trip.tripId == activeTripId
                val scheduledText = trip.scheduledDeparture.format(SystemCanaryClock.TIME_FORMATTER)
                val minutesUntil = trip.minutesUntilDeparture(currentCanaryTime)
                val countdownText = SystemCanaryClock.formatCountdown(minutesUntil, lang)

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTrip(trip.tripId) },
                    color = if (isSelected) LedAmberContainer else BoardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) LedAmber else BoardBorder
                    )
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
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = if (isSelected) LedAmber else BoardSurfaceElevated,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "#${index + 1}",
                                        style = BoardMonoStyles.platformNumber,
                                        color = if (isSelected) BoardSurface else BoardTextSecondary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }

                                Text(
                                    text = scheduledText,
                                    style = BoardMonoStyles.departureTime,
                                    color = if (isSelected) LedAmber else BoardTextPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )

                                trip.dayNote?.let { note ->
                                    Text(
                                        text = DynamicTextLocalizer.localizeDayNote(note, lang) ?: note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ModeSimulation,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(ModeSimulationContainer)
                                            .border(
                                                1.dp,
                                                ModeSimulation.copy(alpha = 0.45f),
                                                RoundedCornerShape(4.dp)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = countdownText,
                                style = BoardMonoStyles.countdown,
                                color = if (isSelected) LedAmber else BoardTextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isSelected) {
                                    tr("Zobrazeno na časové ose", "Shown on timeline")
                                } else {
                                    tr("Zobrazit trasu spoje", "View trip route")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = BoardTextSecondary,
                                softWrap = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            DelayStatusBadge(
                                delayMinutes = trip.delayMinutes,
                                isLiveTracked = trip.isLiveTracked
                            )
                        }
                    }
                }
            }
        }
    }
}
