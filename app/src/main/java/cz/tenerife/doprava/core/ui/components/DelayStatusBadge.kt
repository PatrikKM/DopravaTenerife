package cz.tenerife.doprava.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cz.tenerife.doprava.core.i18n.LocalAppLanguage
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.DelayStatus
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardMonoStyles
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.StatusMajorDelay
import cz.tenerife.doprava.core.ui.theme.StatusMajorDelayContainer
import cz.tenerife.doprava.core.ui.theme.StatusOnTime
import cz.tenerife.doprava.core.ui.theme.StatusOnTimeContainer
import cz.tenerife.doprava.core.ui.theme.StatusSlightDelay
import cz.tenerife.doprava.core.ui.theme.StatusSlightDelayContainer

@Composable
fun DelayStatusBadge(
    delayMinutes: Int,
    modifier: Modifier = Modifier,
    isLiveTracked: Boolean = true
) {
    if (!isLiveTracked) {
        Row(
            modifier = modifier
                .clip(RoundedCornerShape(6.dp))
                .background(BoardSurfaceElevated)
                .border(1.dp, BoardBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr("Jízdní řád", "Timetable"),
                style = BoardMonoStyles.platformNumber,
                color = BoardTextSecondary,
                maxLines = 1
            )
        }
        return
    }

    val status = DelayStatus.fromMinutes(delayMinutes)
    val (foreground, background) = when (status) {
        DelayStatus.ON_TIME -> StatusOnTime to StatusOnTimeContainer
        DelayStatus.SLIGHT_DELAY -> StatusSlightDelay to StatusSlightDelayContainer
        DelayStatus.MAJOR_DELAY -> StatusMajorDelay to StatusMajorDelayContainer
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .border(1.dp, foreground.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(RoundedCornerShape(50))
                .background(foreground)
        )
        Text(
            text = status.formatLabel(delayMinutes, LocalAppLanguage.current),
            style = BoardMonoStyles.platformNumber,
            color = foreground,
            maxLines = 1
        )
    }
}
