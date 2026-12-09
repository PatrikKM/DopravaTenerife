package cz.tenerife.doprava.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cz.tenerife.doprava.core.i18n.LocalAppLanguage
import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.ui.theme.ModeLive
import cz.tenerife.doprava.core.ui.theme.ModeLiveContainer
import cz.tenerife.doprava.core.ui.theme.ModeSimulation
import cz.tenerife.doprava.core.ui.theme.ModeSimulationContainer
import cz.tenerife.doprava.core.ui.theme.StatusSlightDelay
import cz.tenerife.doprava.core.ui.theme.StatusSlightDelayContainer

@Composable
fun DataSourceBadge(
    mode: DataSourceMode,
    modifier: Modifier = Modifier
) {
    val (foreground, background) = when (mode) {
        DataSourceMode.SIMULATION -> ModeSimulation to ModeSimulationContainer
        DataSourceMode.OFFLINE_GTFS -> StatusSlightDelay to StatusSlightDelayContainer
        DataSourceMode.LIVE_TITSA, DataSourceMode.HYBRID -> ModeLive to ModeLiveContainer
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .border(1.dp, foreground.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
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
            text = mode.localizedLabel(LocalAppLanguage.current),
            style = MaterialTheme.typography.labelSmall,
            color = foreground,
            maxLines = 1
        )
    }
}
