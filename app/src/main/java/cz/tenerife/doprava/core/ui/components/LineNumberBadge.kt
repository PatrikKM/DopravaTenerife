package cz.tenerife.doprava.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import cz.tenerife.doprava.core.ui.theme.BoardMonoStyles

@Composable
fun LineNumberBadge(
    lineNumber: String,
    colorHex: Long,
    modifier: Modifier = Modifier,
    large: Boolean = false
) {
    val backgroundColor = Color(colorHex)
    val contentColor = if (backgroundColor.luminance() > 0.45f) {
        Color(0xFF0B0F14)
    } else {
        Color(0xFFF8FAFC)
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = if (large) 72.dp else 58.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(
                horizontal = if (large) 14.dp else 10.dp,
                vertical = if (large) 8.dp else 6.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = lineNumber,
            style = if (large) BoardMonoStyles.lineBadgeLarge else BoardMonoStyles.lineBadge,
            color = contentColor,
            maxLines = 1
        )
    }
}
