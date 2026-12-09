package cz.tenerife.doprava.feature.nearby.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Fullscreen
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import cz.tenerife.doprava.core.i18n.LocalAppLanguage
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.ui.theme.BoardBackground
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.core.ui.theme.LedAmberContainer
import cz.tenerife.doprava.data.location.GeoPoint
import cz.tenerife.doprava.feature.lines.TitsaIslandNetworkData
import cz.tenerife.doprava.feature.nearby.NearbyStopItem
import cz.tenerife.doprava.feature.nearby.ReachableRoute
import kotlin.math.cos
import kotlin.math.pow

private val UserPinColor = Color(0xFF38BDF8)

/**
 * Interactive reachability diagram showing the user's position, walking link to the selected
 * bus stop, outbound bus routes with bus number pills, and `(T)` transfer hubs.
 */
@Composable
fun StopReachabilityCanvas(
    userPoint: GeoPoint,
    originStop: NearbyStopItem,
    routes: List<ReachableRoute>,
    selectedRouteKey: String?,
    interactiveZoom: Boolean,
    onOpenFullScreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val visibleRoutes = remember(routes, selectedRouteKey) {
        if (selectedRouteKey == null) {
            routes
        } else {
            val focused = routes.filter { it.key == selectedRouteKey }
            focused.ifEmpty { routes }
        }
    }

    val geoBounds = remember(userPoint, originStop, visibleRoutes) {
        val points = buildList {
            add(userPoint)
            add(GeoPoint(originStop.latitude, originStop.longitude))
            for (route in visibleRoutes) {
                for (stop in route.onwardStops) {
                    val lat = stop.latitude
                    val lon = stop.longitude
                    if (lat != null && lon != null) {
                        add(GeoPoint(lat, lon))
                    }
                }
            }
        }
        var minLat = points.minOf { it.latitude }
        var maxLat = points.maxOf { it.latitude }
        var minLon = points.minOf { it.longitude }
        var maxLon = points.maxOf { it.longitude }
        if (maxLat - minLat < 0.014) {
            minLat -= 0.008
            maxLat += 0.008
        }
        if (maxLon - minLon < 0.014) {
            minLon -= 0.008
            maxLon += 0.008
        }
        val midLatRad = Math.toRadians((minLat + maxLat) / 2.0)
        val lonScale = cos(midLatRad).coerceAtLeast(0.5)
        ReachBounds(
            minLat = minLat,
            maxLat = maxLat,
            minLon = minLon,
            maxLon = maxLon,
            lonScale = lonScale
        )
    }

    var scale by remember(originStop.primaryStopId, selectedRouteKey, interactiveZoom) {
        mutableFloatStateOf(1f)
    }
    var offset by remember(originStop.primaryStopId, selectedRouteKey, interactiveZoom) {
        mutableStateOf(Offset.Zero)
    }

    val outlinePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BoardBackground.toArgb()
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
    }
    val myLocationCanvasLabel = tr("Moje poloha", "My location")
    val fillPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }
    val transferLetterPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BoardBackground.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val linePillBgPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }
    val linePillTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BoardBackground.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(BoardBackground)
            .border(1.dp, BoardBorder, RoundedCornerShape(12.dp))
            .clipToBounds()
            .then(
                if (!interactiveZoom && onOpenFullScreen != null) {
                    Modifier.clickable(onClick = onOpenFullScreen)
                } else {
                    Modifier
                }
            )
    ) {
        val canvasGestureModifier = if (interactiveZoom) {
            Modifier
                .fillMaxSize()
                .pointerInput(originStop.primaryStopId, selectedRouteKey) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 6f)
                        scale = nextScale
                        if (nextScale <= 1.02f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            val maxX = size.width * (nextScale - 1f) * 0.65f
                            val maxY = size.height * (nextScale - 1f) * 0.65f
                            offset = Offset(
                                x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                            )
                        }
                    }
                }
        } else {
            Modifier.fillMaxSize()
        }

        Canvas(modifier = canvasGestureModifier) {
            val pad = if (interactiveZoom) 44.dp.toPx() else 28.dp.toPx()
            val projector = geoBounds.createProjector(
                width = size.width,
                height = size.height,
                paddingPx = pad
            )
            val detailScale = 1f / scale.pow(0.55f)

            withTransform({
                translate(left = offset.x, top = offset.y)
                scale(scaleX = scale, scaleY = scale, pivot = center)
            }) {
                // 1. Tenerife coastline context
                val coastline = TitsaIslandNetworkData.tenerifeGeoCoastline
                if (coastline.isNotEmpty()) {
                    val islandPath = Path().apply {
                        val first = projector.project(coastline.first().first, coastline.first().second)
                        moveTo(first.x, first.y)
                        for (i in 1 until coastline.size) {
                            val pt = projector.project(coastline[i].first, coastline[i].second)
                            lineTo(pt.x, pt.y)
                        }
                        close()
                    }
                    drawPath(path = islandPath, color = BoardSurface)
                    drawPath(
                        path = islandPath,
                        color = BoardBorder,
                        style = Stroke(width = 1.4.dp.toPx() * detailScale, join = StrokeJoin.Round)
                    )
                }

                // 2. Outbound bus routes from selected stop
                visibleRoutes.forEachIndexed { routeIdx, route ->
                    val geoPoints = route.onwardStops.mapNotNull { stop ->
                        val lat = stop.latitude ?: return@mapNotNull null
                        val lon = stop.longitude ?: return@mapNotNull null
                        stop to projector.project(lat, lon)
                    }
                    if (geoPoints.size >= 2) {
                        val lineColor = Color(route.colorHex)
                        val routePath = Path().apply {
                            moveTo(geoPoints.first().second.x, geoPoints.first().second.y)
                            for (i in 1 until geoPoints.size) {
                                val pt = geoPoints[i].second
                                lineTo(pt.x, pt.y)
                            }
                        }
                        val strokeWidth = if (selectedRouteKey == route.key) 4.4.dp.toPx() else 2.8.dp.toPx()
                        drawPath(
                            path = routePath,
                            color = lineColor.copy(alpha = 0.88f),
                            style = Stroke(
                                width = strokeWidth * detailScale,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // Intermediate stops + (T) hubs
                        for (i in 1 until geoPoints.size) {
                            val (stop, pt) = geoPoints[i]
                            val isTerminus = i == geoPoints.lastIndex
                            if (stop.isTransferHub) {
                                val radius = (if (isTerminus) 7.5.dp else 6.5.dp).toPx() * detailScale
                                drawCircle(
                                    color = LedAmber,
                                    radius = radius,
                                    center = pt
                                )
                                drawCircle(
                                    color = BoardBackground,
                                    radius = radius,
                                    center = pt,
                                    style = Stroke(width = 1.2.dp.toPx() * detailScale)
                                )
                                transferLetterPaint.textSize = 8.5.dp.toPx() * detailScale
                                drawContext.canvas.nativeCanvas.drawText(
                                    "T",
                                    pt.x,
                                    pt.y + transferLetterPaint.textSize * 0.35f,
                                    transferLetterPaint
                                )
                            } else {
                                val radius = (if (isTerminus) 4.8.dp else 2.6.dp).toPx() * detailScale
                                drawCircle(
                                    color = if (isTerminus) lineColor else BoardTextPrimary.copy(alpha = 0.72f),
                                    radius = radius,
                                    center = pt
                                )
                            }

                            val shouldDrawLabel = isTerminus ||
                                (interactiveZoom && stop.isTransferHub) ||
                                (selectedRouteKey != null && stop.isTransferHub)
                            if (shouldDrawLabel) {
                                val labelSize = (if (interactiveZoom) 10.dp else 8.8.dp).toPx() * detailScale
                                val textColor = if (stop.isTransferHub) LedAmber else BoardTextPrimary
                                val shortName = shortenLabel(stop.name)
                                drawOutlinedText(
                                    canvas = drawContext.canvas.nativeCanvas,
                                    text = shortName,
                                    x = pt.x + 8.dp.toPx() * detailScale,
                                    y = pt.y + labelSize * 0.3f,
                                    textSize = labelSize,
                                    color = textColor.toArgb(),
                                    outlinePaint = outlinePaint,
                                    fillPaint = fillPaint
                                )
                            }
                        }

                        // Bus number pill at midpoint
                        if (routeIdx < 8 || selectedRouteKey != null) {
                            val midPt = geoPoints[geoPoints.size / 2].second
                            val pillW = 28.dp.toPx() * detailScale
                            val pillH = 14.dp.toPx() * detailScale
                            linePillBgPaint.color = lineColor.toArgb()
                            drawContext.canvas.nativeCanvas.drawRoundRect(
                                midPt.x - pillW / 2f,
                                midPt.y - pillH / 2f,
                                midPt.x + pillW / 2f,
                                midPt.y + pillH / 2f,
                                4.dp.toPx() * detailScale,
                                4.dp.toPx() * detailScale,
                                linePillBgPaint
                            )
                            linePillTextPaint.textSize = 8.5.dp.toPx() * detailScale
                            drawContext.canvas.nativeCanvas.drawText(
                                route.shortName,
                                midPt.x,
                                midPt.y + linePillTextPaint.textSize * 0.35f,
                                linePillTextPaint
                            )
                        }
                    }
                }

                // 3. Walking vector from user position to the selected origin stop
                val userCanvas = projector.project(userPoint.latitude, userPoint.longitude)
                val stopCanvas = projector.project(originStop.latitude, originStop.longitude)
                drawLine(
                    color = UserPinColor.copy(alpha = 0.85f),
                    start = userCanvas,
                    end = stopCanvas,
                    strokeWidth = 2.4.dp.toPx() * detailScale,
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(8.dp.toPx() * detailScale, 6.dp.toPx() * detailScale),
                        0f
                    )
                )

                // Origin stop prominent marker
                drawCircle(
                    color = LedAmber.copy(alpha = 0.25f),
                    radius = 14.dp.toPx() * detailScale,
                    center = stopCanvas
                )
                drawCircle(
                    color = LedAmber,
                    radius = 7.dp.toPx() * detailScale,
                    center = stopCanvas
                )
                drawCircle(
                    color = BoardBackground,
                    radius = 2.6.dp.toPx() * detailScale,
                    center = stopCanvas
                )
                drawOutlinedText(
                    canvas = drawContext.canvas.nativeCanvas,
                    text = originStop.name,
                    x = stopCanvas.x + 10.dp.toPx() * detailScale,
                    y = stopCanvas.y - 8.dp.toPx() * detailScale,
                    textSize = (if (interactiveZoom) 11.dp else 9.5.dp).toPx() * detailScale,
                    color = LedAmber.toArgb(),
                    outlinePaint = outlinePaint,
                    fillPaint = fillPaint
                )

                // User current position marker
                drawCircle(
                    color = UserPinColor.copy(alpha = 0.25f),
                    radius = 12.dp.toPx() * detailScale,
                    center = userCanvas
                )
                drawCircle(
                    color = UserPinColor,
                    radius = 5.5.dp.toPx() * detailScale,
                    center = userCanvas
                )
                drawCircle(
                    color = BoardBackground,
                    radius = 5.5.dp.toPx() * detailScale,
                    center = userCanvas,
                    style = Stroke(width = 1.3.dp.toPx() * detailScale)
                )
                drawOutlinedText(
                    canvas = drawContext.canvas.nativeCanvas,
                    text = myLocationCanvasLabel,
                    x = userCanvas.x + 8.dp.toPx() * detailScale,
                    y = userCanvas.y + 12.dp.toPx() * detailScale,
                    textSize = 9.dp.toPx() * detailScale,
                    color = UserPinColor.toArgb(),
                    outlinePaint = outlinePaint,
                    fillPaint = fillPaint
                )
            }
        }

        // Bottom-right overlay controls
        if (interactiveZoom) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(BoardSurfaceElevated.copy(alpha = 0.92f))
                    .border(1.dp, BoardBorder, RoundedCornerShape(10.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { scale = (scale * 1.4f).coerceIn(1f, 6f) },
                    modifier = Modifier.size(38.dp)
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
                        val next = (scale / 1.4f).coerceIn(1f, 6f)
                        scale = next
                        if (next <= 1.02f) {
                            scale = 1f
                            offset = Offset.Zero
                        }
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = tr("Oddálit", "Zoom out"),
                        tint = BoardTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        scale = 1f
                        offset = Offset.Zero
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = tr("Reset pohledu", "Reset view"),
                        tint = LedAmber,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else if (onOpenFullScreen != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clickable(onClick = onOpenFullScreen),
                color = BoardSurfaceElevated.copy(alpha = 0.92f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Fullscreen,
                        contentDescription = null,
                        tint = LedAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = tr("Celá obrazovka", "Full screen"),
                        style = MaterialTheme.typography.labelSmall,
                        color = BoardTextPrimary
                    )
                }
            }
        }
    }
}

private fun drawOutlinedText(
    canvas: android.graphics.Canvas,
    text: String,
    x: Float,
    y: Float,
    textSize: Float,
    color: Int,
    outlinePaint: Paint,
    fillPaint: Paint
) {
    outlinePaint.textSize = textSize
    outlinePaint.strokeWidth = textSize * 0.28f
    fillPaint.textSize = textSize
    fillPaint.color = color
    canvas.drawText(text, x, y, outlinePaint)
    canvas.drawText(text, x, y, fillPaint)
}

private fun shortenLabel(name: String): String {
    val cleaned = name.trim()
    return if (cleaned.length <= 24) cleaned else cleaned.take(22).trimEnd() + "…"
}

private data class ReachBounds(
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double,
    val lonScale: Double
) {
    fun createProjector(width: Float, height: Float, paddingPx: Float): ReachProjector {
        val availW = (width - paddingPx * 2f).coerceAtLeast(10f)
        val availH = (height - paddingPx * 2f).coerceAtLeast(10f)
        val latSpan = (maxLat - minLat).coerceAtLeast(0.001)
        val lonSpanScaled = ((maxLon - minLon) * lonScale).coerceAtLeast(0.001)
        val scale = minOf(availW / lonSpanScaled.toFloat(), availH / latSpan.toFloat())
        val contentW = lonSpanScaled.toFloat() * scale
        val contentH = latSpan.toFloat() * scale
        val offsetX = paddingPx + (availW - contentW) / 2f
        val offsetY = paddingPx + (availH - contentH) / 2f
        return ReachProjector(
            minLat = minLat,
            maxLat = maxLat,
            minLon = minLon,
            lonScale = lonScale,
            scale = scale,
            offsetX = offsetX,
            offsetY = offsetY
        )
    }
}

private class ReachProjector(
    private val minLat: Double,
    private val maxLat: Double,
    private val minLon: Double,
    private val lonScale: Double,
    private val scale: Float,
    private val offsetX: Float,
    private val offsetY: Float
) {
    fun project(lat: Double, lon: Double): Offset {
        val x = offsetX + (((lon - minLon) * lonScale).toFloat() * scale)
        val y = offsetY + (((maxLat - lat).coerceAtLeast(0.0)).toFloat() * scale)
        return Offset(x, y)
    }
}
