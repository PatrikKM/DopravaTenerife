package cz.tenerife.doprava.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cz.tenerife.doprava.core.i18n.DynamicTextLocalizer
import cz.tenerife.doprava.core.i18n.LocalAppLanguage
import cz.tenerife.doprava.core.model.DepartureTag
import cz.tenerife.doprava.core.model.TagCategory
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.core.ui.theme.LedAmberContainer
import cz.tenerife.doprava.core.ui.theme.ModeSimulation
import cz.tenerife.doprava.core.ui.theme.ModeSimulationContainer
import cz.tenerife.doprava.core.ui.theme.StatusSlightDelay
import cz.tenerife.doprava.core.ui.theme.StatusSlightDelayContainer

/**
 * Modular tag container using [FlowRow] so additional trip attributes (Express, accessibility,
 * tariff zones, operator alerts) wrap cleanly without breaking row or header layouts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DepartureTagsRow(
    tags: List<DepartureTag>,
    modifier: Modifier = Modifier
) {
    if (tags.isEmpty()) return

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tags.forEach { tag ->
            val (fg, bg, border) = when (tag.category) {
                TagCategory.SERVICE_TYPE -> Triple(LedAmber, LedAmberContainer, LedAmber.copy(alpha = 0.4f))
                TagCategory.ACCESSIBILITY -> Triple(ModeSimulation, ModeSimulationContainer, ModeSimulation.copy(alpha = 0.4f))
                TagCategory.OPERATOR_NOTE -> Triple(StatusSlightDelay, StatusSlightDelayContainer, StatusSlightDelay.copy(alpha = 0.4f))
                TagCategory.TARIFF_ZONE,
                TagCategory.CUSTOM -> Triple(BoardTextSecondary, BoardSurfaceElevated, BoardBorder)
            }

            Text(
                text = DynamicTextLocalizer.localizeTagOrZone(tag.label, LocalAppLanguage.current),
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(5.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }
    }
}
