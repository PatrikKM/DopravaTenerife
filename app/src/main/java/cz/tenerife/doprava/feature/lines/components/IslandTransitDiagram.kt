package cz.tenerife.doprava.feature.lines.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.ui.theme.BoardBackground
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.feature.lines.BusCorridor
import cz.tenerife.doprava.feature.lines.NetworkEdge
import cz.tenerife.doprava.feature.lines.NetworkNode
import cz.tenerife.doprava.feature.lines.TitsaIslandNetworkData
import kotlin.math.hypot
import kotlin.math.pow

/**
 * Interactive pinch-zoomable and pannable Tenerife bus-only schematic diagram.
 * Transfer hubs (`isTransferHub == true`) are rendered as prominent amber `(T)` circles;
 * regular stops use compact hollow markers.
 */
@Composable
fun IslandTransitDiagram(
    corridors: List<BusCorridor>,
    nodes: List<NetworkNode>,
    edges: List<NetworkEdge>,
    selectedCorridorId: String?,
    selectedNodeId: String,
    onSelectNode: (String) -> Unit,
    modifier: Modifier = Modifier,
    isFullScreen: Boolean = false,
    onExpandFullScreen: (() -> Unit)? = null
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val nodeById = remember(nodes) { nodes.associateBy { it.id } }
    val corridorColorById = remember(corridors) {
        corridors.associate { it.id to Color(it.colorHex) }
    }
    val activeNodeIds = remember(edges, selectedCorridorId) {
        if (selectedCorridorId == null) {
            nodes.map { it.id }.toSet()
        } else {
            edges
                .filter { it.corridorId == selectedCorridorId }
                .flatMap { listOf(it.fromId, it.toId) }
                .toSet()
        }
    }

    val transferBadgePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BoardBackground.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val labelStrokePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BoardBackground.toArgb()
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
    }
    val labelFillPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }

    val maxZoom = if (isFullScreen) 4.8f else 3.2f

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = BoardBackground,
        shape = if (isFullScreen) RoundedCornerShape(0.dp) else RoundedCornerShape(14.dp),
        border = if (isFullScreen) null else BorderStroke(1.dp, BoardBorder)
    ) {
        val boxModifier = if (isFullScreen) {
            Modifier
                .fillMaxSize()
                .clipToBounds()
        } else {
            Modifier
                .fillMaxWidth()
                .height(340.dp)
                .clip(RoundedCornerShape(14.dp))
                .clipToBounds()
        }
        Box(modifier = boxModifier) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isFullScreen) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, maxZoom)
                            scale = nextScale
                            if (nextScale <= 1.02f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                val maxX = size.width * (nextScale - 1f) * 0.6f
                                val maxY = size.height * (nextScale - 1f) * 0.6f
                                offset = Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                )
                            }
                        }
                    }
                    .pointerInput(nodes, scale, offset) {
                        detectTapGestures { tapOffset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val canvasTap = Offset(
                                x = (tapOffset.x - offset.x - center.x) / scale + center.x,
                                y = (tapOffset.y - offset.y - center.y) / scale + center.y
                            )
                            val padX = 28.dp.toPx()
                            val padY = 28.dp.toPx()
                            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                            val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                            val tapThreshold = 26.dp.toPx() / scale.pow(0.55f)

                            var bestNode: NetworkNode? = null
                            var bestDistance = Float.MAX_VALUE
                            for (node in nodes) {
                                val nx = padX + node.x * usableW
                                val ny = padY + node.y * usableH
                                val dist = hypot(canvasTap.x - nx, canvasTap.y - ny)
                                if (dist < bestDistance) {
                                    bestDistance = dist
                                    bestNode = node
                                }
                            }
                            if (bestNode != null && bestDistance <= tapThreshold) {
                                onSelectNode(bestNode.id)
                            } else if (!isFullScreen) {
                                onExpandFullScreen?.invoke()
                            }
                        }
                    }
            ) {
                val padX = 28.dp.toPx()
                val padY = 28.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                val inverseDetailScale = 1f / scale.pow(0.48f)

                fun project(nx: Float, ny: Float): Offset = Offset(
                    x = padX + nx * usableW,
                    y = padY + ny * usableH
                )

                withTransform({
                    translate(left = offset.x, top = offset.y)
                    scale(scaleX = scale, scaleY = scale, pivot = center)
                }) {
                    // 1. Tenerife island silhouette contour
                    val outline = TitsaIslandNetworkData.islandOutlinePoints
                    if (outline.isNotEmpty()) {
                        val islandPath = Path().apply {
                            val first = project(outline.first().first, outline.first().second)
                            moveTo(first.x, first.y)
                            for (idx in 1 until outline.size) {
                                val pt = project(outline[idx].first, outline[idx].second)
                                lineTo(pt.x, pt.y)
                            }
                            close()
                        }
                        drawPath(
                            path = islandPath,
                            color = BoardSurface
                        )
                        drawPath(
                            path = islandPath,
                            color = BoardBorder.copy(alpha = 0.85f),
                            style = Stroke(
                                width = 1.5.dp.toPx() * inverseDetailScale,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // 2. Bus corridor routes
                    for (edge in edges) {
                        val fromNode = nodeById[edge.fromId] ?: continue
                        val toNode = nodeById[edge.toId] ?: continue
                        val isHighlighted = selectedCorridorId == null || edge.corridorId == selectedCorridorId
                        val corridorColor = corridorColorById[edge.corridorId] ?: LedAmber
                        drawLine(
                            color = corridorColor.copy(alpha = if (isHighlighted) 0.92f else 0.16f),
                            start = project(fromNode.x, fromNode.y),
                            end = project(toNode.x, toNode.y),
                            strokeWidth = (if (isHighlighted) 3.dp else 1.8.dp).toPx() * inverseDetailScale,
                            cap = StrokeCap.Round
                        )
                    }

                    // 3. Regular (non-transfer) stops first
                    val regularNodes = nodes.filter { !it.isTransferHub }
                    for (node in regularNodes) {
                        val pos = project(node.x, node.y)
                        val isSelected = node.id == selectedNodeId
                        val inCorridor = node.id in activeNodeIds
                        val alpha = if (inCorridor || isSelected) 1f else 0.25f
                        val radius = (if (isSelected) 6.5.dp else 4.2.dp).toPx() * inverseDetailScale

                        if (isSelected) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.28f),
                                radius = radius * 1.9f,
                                center = pos
                            )
                        }
                        drawCircle(
                            color = BoardSurface,
                            radius = radius,
                            center = pos
                        )
                        drawCircle(
                            color = BoardTextSecondary.copy(alpha = alpha),
                            radius = radius,
                            center = pos,
                            style = Stroke(width = 1.6.dp.toPx() * inverseDetailScale)
                        )
                    }

                    // 4. Transfer hub nodes ("T") on top with unmistakable amber/gold prominence
                    val transferNodes = nodes.filter { it.isTransferHub }
                    for (node in transferNodes) {
                        val pos = project(node.x, node.y)
                        val isSelected = node.id == selectedNodeId
                        val inCorridor = node.id in activeNodeIds
                        val alpha = if (inCorridor || isSelected) 1f else 0.28f
                        val outerRadius = (if (isSelected) 11.5.dp else 9.dp).toPx() * inverseDetailScale

                        if (isSelected) {
                            drawCircle(
                                color = LedAmber.copy(alpha = 0.34f),
                                radius = outerRadius * 1.65f,
                                center = pos
                            )
                        } else if (inCorridor) {
                            drawCircle(
                                color = LedAmber.copy(alpha = 0.18f),
                                radius = outerRadius * 1.32f,
                                center = pos
                            )
                        }

                        drawCircle(
                            color = LedAmber.copy(alpha = alpha),
                            radius = outerRadius,
                            center = pos
                        )
                        drawCircle(
                            color = BoardBackground.copy(alpha = alpha),
                            radius = outerRadius,
                            center = pos,
                            style = Stroke(width = 1.6.dp.toPx() * inverseDetailScale)
                        )

                        transferBadgePaint.textSize = outerRadius * 1.3f
                        transferBadgePaint.alpha = (255 * alpha).toInt()
                        val textY = pos.y - (transferBadgePaint.descent() + transferBadgePaint.ascent()) / 2f
                        drawContext.canvas.nativeCanvas.drawText("T", pos.x, textY, transferBadgePaint)
                    }

                    // 5. Crisp labels for transfer hubs, selected node, and (when zoomed) regular stops
                    for (node in nodes) {
                        val isSelected = node.id == selectedNodeId
                        val inCorridor = node.id in activeNodeIds
                        val showLabel = node.isTransferHub || isSelected || scale >= 1.35f ||
                            (selectedCorridorId != null && inCorridor)
                        if (!showLabel) continue

                        val pos = project(node.x, node.y)
                        val alpha = if (inCorridor || isSelected) 1f else 0.26f
                        val textPx = (if (node.isTransferHub || isSelected) 10.5.dp else 8.8.dp).toPx() * inverseDetailScale
                        val yOffset = (if (node.isTransferHub) 18.dp else 12.5.dp).toPx() * inverseDetailScale

                        labelStrokePaint.textSize = textPx
                        labelStrokePaint.strokeWidth = 3.2.dp.toPx() * inverseDetailScale
                        labelStrokePaint.typeface = if (node.isTransferHub || isSelected) {
                            Typeface.DEFAULT_BOLD
                        } else {
                            Typeface.DEFAULT
                        }
                        labelStrokePaint.textAlign = Paint.Align.CENTER
                        labelStrokePaint.alpha = (240 * alpha).toInt()

                        labelFillPaint.textSize = textPx
                        labelFillPaint.color = when {
                            isSelected -> LedAmber.toArgb()
                            node.isTransferHub -> BoardTextPrimary.toArgb()
                            else -> BoardTextSecondary.toArgb()
                        }
                        labelFillPaint.typeface = labelStrokePaint.typeface
                        labelFillPaint.textAlign = Paint.Align.CENTER
                        labelFillPaint.alpha = (255 * alpha).toInt()

                        val labelY = pos.y + yOffset
                        drawContext.canvas.nativeCanvas.drawText(
                            node.shortLabel,
                            pos.x,
                            labelY,
                            labelStrokePaint
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            node.shortLabel,
                            pos.x,
                            labelY,
                            labelFillPaint
                        )
                    }
                }
            }

            if (!isFullScreen && onExpandFullScreen != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(BoardSurfaceElevated.copy(alpha = 0.94f))
                        .border(1.dp, LedAmber.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onExpandFullScreen)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInFull,
                        contentDescription = tr(
                            "Otevřít mapu na celou obrazovku",
                            "Open map in full screen"
                        ),
                        tint = LedAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = tr("Celá obrazovka", "Full screen"),
                        style = MaterialTheme.typography.labelMedium,
                        color = LedAmber,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Zoom controls in top-right corner
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(BoardSurfaceElevated.copy(alpha = 0.92f))
                    .border(1.dp, BoardBorder, RoundedCornerShape(10.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { scale = (scale * 1.35f).coerceAtMost(maxZoom) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = tr("Přiblížit", "Zoom in"),
                        tint = BoardTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        val next = (scale / 1.35f).coerceAtLeast(1f)
                        scale = next
                        if (next <= 1.02f) {
                            scale = 1f
                            offset = Offset.Zero
                        }
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = tr("Oddálit", "Zoom out"),
                        tint = BoardTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (scale > 1.02f) {
                    IconButton(
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = tr("Obnovit pohled", "Reset view"),
                            tint = LedAmber,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Gesture hint pill in bottom-left corner
            Text(
                text = tr(
                    "Přiblížit prsty · Klepněte na bod",
                    "Pinch to zoom · Tap a stop"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = BoardTextSecondary,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(BoardSurfaceElevated.copy(alpha = 0.88f))
                    .border(1.dp, BoardBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
