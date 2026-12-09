package cz.tenerife.doprava.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.core.ui.theme.LedAmberContainer

/**
 * Crisp vector flag of the Czech Republic drawn via Compose Canvas.
 */
@Composable
fun CzechFlagIcon(
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .width(20.dp)
            .height(14.dp)
            .clip(RoundedCornerShape(3.dp))
            .border(0.6.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(3.dp))
    ) {
        val w = size.width
        val h = size.height
        drawRect(color = Color.White, size = Size(w, h / 2f))
        drawRect(
            color = Color(0xFFD7141A),
            topLeft = Offset(0f, h / 2f),
            size = Size(w, h / 2f)
        )
        val triangle = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.5f, h / 2f)
            lineTo(0f, h)
            close()
        }
        drawPath(path = triangle, color = Color(0xFF11457E))
    }
}

/**
 * Crisp vector Union Jack flag (UK / English) drawn via Compose Canvas.
 */
@Composable
fun UkFlagIcon(
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .width(20.dp)
            .height(14.dp)
            .clip(RoundedCornerShape(3.dp))
            .border(0.6.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(3.dp))
    ) {
        val w = size.width
        val h = size.height
        val navy = Color(0xFF012169)
        val red = Color(0xFFC8102E)

        clipRect {
            drawRect(color = navy)

            // White diagonal saltires
            drawLine(
                color = Color.White,
                start = Offset(0f, 0f),
                end = Offset(w, h),
                strokeWidth = h * 0.24f
            )
            drawLine(
                color = Color.White,
                start = Offset(0f, h),
                end = Offset(w, 0f),
                strokeWidth = h * 0.24f
            )

            // Red diagonal saltires
            drawLine(
                color = red,
                start = Offset(0f, 0f),
                end = Offset(w, h),
                strokeWidth = h * 0.11f
            )
            drawLine(
                color = red,
                start = Offset(0f, h),
                end = Offset(w, 0f),
                strokeWidth = h * 0.11f
            )

            // White St. George cross fimbriation
            drawRect(
                color = Color.White,
                topLeft = Offset(w * 0.37f, 0f),
                size = Size(w * 0.26f, h)
            )
            drawRect(
                color = Color.White,
                topLeft = Offset(0f, h * 0.31f),
                size = Size(w, h * 0.38f)
            )

            // Red St. George cross
            drawRect(
                color = red,
                topLeft = Offset(w * 0.42f, 0f),
                size = Size(w * 0.16f, h)
            )
            drawRect(
                color = red,
                topLeft = Offset(0f, h * 0.39f),
                size = Size(w, h * 0.22f)
            )
        }
    }
}

/**
 * Compact header flag pill toggling Czech <-> English immediately on tap.
 */
@Composable
fun LanguageFlagButton(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = if (language == AppLanguage.CS) {
        "Jazyk: Čeština (klepnutím přepnete na angličtinu)"
    } else {
        "Language: English (tap to switch to Czech)"
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onToggleLanguage),
        color = BoardSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BoardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            FlagChoiceChip(
                selected = language == AppLanguage.CS,
                content = { CzechFlagIcon() }
            )
            FlagChoiceChip(
                selected = language == AppLanguage.EN,
                content = { UkFlagIcon() }
            )
        }
    }
}

@Composable
private fun FlagChoiceChip(
    selected: Boolean,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) LedAmberContainer else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) LedAmber else Color.Transparent,
                shape = RoundedCornerShape(7.dp)
            )
            .padding(horizontal = 4.dp, vertical = 3.dp)
            .alpha(if (selected) 1f else 0.45f),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Full-width flag cards used in Settings for explicit CS / EN selection.
 */
@Composable
fun LanguageSelectorRow(
    language: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LanguageOptionCard(
            selected = language == AppLanguage.CS,
            label = "Čeština",
            flag = { CzechFlagIcon() },
            onClick = { onSelectLanguage(AppLanguage.CS) },
            modifier = Modifier.weight(1f)
        )
        LanguageOptionCard(
            selected = language == AppLanguage.EN,
            label = "English",
            flag = { UkFlagIcon() },
            onClick = { onSelectLanguage(AppLanguage.EN) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun LanguageOptionCard(
    selected: Boolean,
    label: String,
    flag: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.RadioButton, onClick = onClick),
        color = if (selected) LedAmberContainer else BoardSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) LedAmber else BoardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            flag()
            Text(
                text = "  $label",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) LedAmber else BoardTextSecondary,
                softWrap = true,
                maxLines = Int.MAX_VALUE
            )
        }
    }
}
