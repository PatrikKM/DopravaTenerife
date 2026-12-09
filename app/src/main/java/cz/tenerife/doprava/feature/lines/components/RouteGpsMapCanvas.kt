package cz.tenerife.doprava.feature.lines.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import cz.tenerife.doprava.feature.lines.RouteDiagramStop
import cz.tenerife.doprava.feature.lines.TitsaIslandNetworkData
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow

/**
 * Full-screen interactive real-GPS bus route map rendering a line's ordered stops over the
 * Tenerife coastline outline, highlighting `(T)` transfer stops with prominent amber markers.
 */
@Composable
fun RouteGpsMapCanvas(
    stops: List<RouteDiagramStop>,
    lineColor: Color,
    selectedStopId: String?,
    onSelectStop: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val geoStops = remember(stops) {
        stops.filter { it.latitude != null && it.longitude != null }
    }

    if (geoStops.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(BoardBackground)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = tr("GPS mapa linky není k dispozici", "GPS route map unavailable"),
                    style = MaterialTheme.typography.titleMedium,
                    color = BoardTextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = tr(
                        "Pro zobrazení přesné mapy zastávek stáhněte offline GTFS data nebo přepněte na Seznam zastávek.",
                        "Download offline GTFS data or switch to Stop list to inspect stops on this route."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoardTextSecondary
                )
            }
        }
        return
    }

    val bounds = remember(geoStops) {
        var minLat = geoStops.minOf { it.latitude!! }
        var maxLat = geoStops.maxOf { it.latitude!! }
        var minLon = geoStops.minOf { it.longitude!! }
        var maxLon = geoStops.maxOf { it.longitude!! }
        if (maxLat - minLat < 0.012) {
            minLat -= 0.008
            maxLat += 0.008
        }
        if (maxLon - minLon < 0.012) {
            minLon -= 0.008
            maxLon += 0.008
        }
        val midLatRad = Math.toRadians((minLat + maxLat) / 2.0)
        val lonCos = cos(midLatRad).coerceAtLeast(0.5)
        GeoBounds(minLat = minLat, maxLat = maxLat, minLon = minLon, maxLon = maxLon, lonScale = lonCos)
    }

    var scale by remember(geoStops) { mutableFloatStateOf(1f) }
    var offset by remember(geoStops) { mutableStateOf(Offset.Zero) }

    val transferPaint = remember {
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBackground)
            .clipToBounds()
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(geoStops) {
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
                .pointerInput(geoStops, bounds, scale, offset) {
                    detectTapGestures { tapOffset ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val canvasTap = Offset(
                            x = (tapOffset.x - offset.x - center.x) / scale + center.x,
                            y = (tapOffset.y - offset.y - center.y) / scale + center.y
                        )
                        val pad = 42.dp.toPx()
                        val projector = bounds.createProjector(
                            width = size.width.toFloat(),
                            height = size.height.toFloat(),
                            paddingPx = pad
                        )
                        val threshold = 28.dp.toPx() / scale.pow(0.55f)

                        var bestStop: RouteDiagramStop? = null
                        var bestDistance = Float.MAX_VALUE
                        for (stop in geoStops) {
                            val pt = projector.project(stop.latitude!!, stop.longitude!!)
                            val dist = hypot(canvasTap.x - pt.x, canvasTap.y - pt.y)
                            if (dist < bestDistance) {
                                bestDistance = dist
                                bestStop = stop
                            }
                        }
                        if (bestStop != null && bestDistance <= threshold) {
                            onSelectStop(bestStop.stopId)
                        }
                    }
                }
        ) {
            val pad = 42.dp.toPx()
            val projector = bounds.createProjector(
                width = size.width,
                height = size.height,
                paddingPx = pad
            )
            val inverseDetailScale = 1f / scale.pow(0.5f)

            withTransform({
                translate(left = offset.x, top = offset.y)
                scale(scaleX = scale, scaleY = scale, pivot = center)
            }) {
                // 1. Tenerife coastline context in real WGS-84 coordinates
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
                        style = Stroke(width = 1.6.dp.toPx() * inverseDetailScale, join = StrokeJoin.Round)
                    )
                }

                // 2. Bus route polyline
                val projectedStops = geoStops.map { stop ->
                    stop to projector.project(stop.latitude!!, stop.longitude!!)
                }
                if (projectedStops.size >= 2) {
                    val routePath = Path().apply {
                        moveTo(projectedStops.first().second.x, projectedStops.first().second.y)
                        for (i in 1 until projectedStops.size) {
                            val pt = projectedStops[i].second
                            lineTo(pt.x, pt.y)
                        }
                    }
                    drawPath(
                        path = routePath,
                        color = lineColor,
                        style = Stroke(
                            width = 4.dp.toPx() * inverseDetailScale,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // 3. Regular stops first
                projectedStops.forEachIndexed { index, (stop, pt) ->
                    if (stop.isTransferHub) return@forEachIndexed
                    val isEndpoint = index == 0 || index == projectedStops.lastIndex
                    val isSelected = stop.stopId == selectedStopId
                    val radius = when {
                        isSelected -> 7.5.dp
                        isEndpoint -> 6.5.dp
                        else -> 4.2.dp
                    }.toPx() * inverseDetailScale

                    if (isSelected) {
                        drawCircle(
                            color = LedAmber.copy(alpha = 0.35f),
                            radius = radius * 1.9f,
                            center = pt
                        )
                    }
                    drawCircle(
                        color = if (isSelected) LedAmber else BoardSurface,
                        radius = radius,
                        center = pt
                    )
                    drawCircle(
                        color = if (isEndpoint || isSelected) BoardTextPrimary else lineColor,
                        radius = radius,
                        center = pt,
                        style = Stroke(width = 2.dp.toPx() * inverseDetailScale)
                    )
                }

                // 4. Transfer stops ("T") prominently highlighted in amber
                for ((stop, pt) in projectedStops) {
                    if (!stop.isTransferHub) continue
                    val isSelected = stop.stopId == selectedStopId
                    val outerRadius = (if (isSelected) 12.dp else 9.5.dp).toPx() * inverseDetailScale

                    drawCircle(
                        color = LedAmber.copy(alpha = if (isSelected) 0.38f else 0.22f),
                        radius = outerRadius * 1.55f,
                        center = pt
                    )
                    drawCircle(color = LedAmber, radius = outerRadius, center = pt)
                    drawCircle(
                        color = BoardBackground,
                        radius = outerRadius,
                        center = pt,
                        style = Stroke(width = 1.6.dp.toPx() * inverseDetailScale)
                    )

                    transferPaint.textSize = outerRadius * 1.28f
                    val textY = pt.y - (transferPaint.descent() + transferPaint.ascent()) / 2f
                    drawContext.canvas.nativeCanvas.drawText("T", pt.x, textY, transferPaint)
                }

                // 5. Smart labels for endpoints, (T) hubs, selected stop, and zoomed stops
                projectedStops.forEachIndexed { index, (stop, pt) ->
                    val isEndpoint = index == 0 || index == projectedStops.lastIndex
                    val isSelected = stop.stopId == selectedStopId
                    val showLabel = isEndpoint || stop.isTransferHub || isSelected || scale >= 1.85f
                    if (!showLabel) return@forEachIndexed

                    val textPx = (if (stop.isTransferHub || isEndpoint || isSelected) 11.dp else 9.dp)
                        .toPx() * inverseDetailScale
                    val yOffset = (if (stop.isTransferHub) 19.dp else 13.5.dp)
                        .toPx() * inverseDetailScale

                    labelStrokePaint.textSize = textPx
                    labelStrokePaint.strokeWidth = 3.4.dp.toPx() * inverseDetailScale
                    labelStrokePaint.typeface = if (stop.isTransferHub || isEndpoint || isSelected) {
                        Typeface.DEFAULT_BOLD
                    } else {
                        Typeface.DEFAULT
                    }
                    labelStrokePaint.textAlign = Paint.Align.CENTER

                    labelFillPaint.textSize = textPx
                    labelFillPaint.color = when {
                        isSelected -> LedAmber.toArgb()
                        stop.isTransferHub || isEndpoint -> BoardTextPrimary.toArgb()
                        else -> BoardTextSecondary.toArgb()
                    }
                    labelFillPaint.typeface = labelStrokePaint.typeface
                    labelFillPaint.textAlign = Paint.Align.CENTER

                    val labelY = pt.y + yOffset
                    drawContext.canvas.nativeCanvas.drawText(stop.name, pt.x, labelY, labelStrokePaint)
                    drawContext.canvas.nativeCanvas.drawText(stop.name, pt.x, labelY, labelFillPaint)
                }
            }
        }

        // Zoom controls
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(BoardSurfaceElevated.copy(alpha = 0.92f))
                .border(1.dp, BoardBorder, RoundedCornerShape(10.dp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { scale = (scale * 1.45f).coerceAtMost(6f) },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = tr("Přiblížit", "Zoom in"),
                    tint = BoardTextPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = {
                    val next = (scale / 1.45f).coerceAtLeast(1f)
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
                    modifier = Modifier.size(19.dp)
                )
            }
            if (scale > 1.02f) {
                IconButton(
                    onClick = {
                        scale = 1f
                        offset = Offset.Zero
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = tr("Obnovit pohled", "Reset view"),
                        tint = LedAmber,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        Text(
            text = tr(
                "Přiblížit prsty · Klepněte na zastávku",
                "Pinch to zoom · Tap a stop"
            ),
            style = MaterialTheme.typography.labelSmall,
            color = BoardTextSecondary,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(BoardSurfaceElevated.copy(alpha = 0.9f))
                .border(1.dp, BoardBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private data class GeoBounds(
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double,
    val lonScale: Double
) {
    fun createProjector(
        width: Float,
        height: Float,
        paddingPx: Float
    ): GeoProjector {
        val usableW = (width - paddingPx * 2f).coerceAtLeast(1f)
        val usableH = (height - paddingPx * 2f).coerceAtLeast(1f)
        val spanLon = ((maxLon - minLon) * lonScale).coerceAtLeast(0.001)
        val spanLat = (maxLat - minLat).coerceAtLeast(0.001)
        val pxPerDeg = kotlin.math.min(usableW / spanLon, usableH / spanLat).toFloat()
        val drawnW = (spanLon * pxPerDeg).toFloat()
        val drawnH = (spanLat * pxPerDeg).toFloat()
        val startX = paddingPx + (usableW - drawnW) / 2f
        val startY = paddingPx + (usableH - drawnH) / 2f

        return GeoProjector(
            minLat = minLat,
            maxLat = maxLat,
            minLon = minLon,
            lonScale = lonScale,
            pxPerDeg = pxPerDeg,
            startX = startX,
            startY = startY
        )
    }
}

private class GeoProjector(
    private val minLat: Double,
    private val maxLat: Double,
    private val minLon: Double,
    private val lonScale: Double,
    private val pxPerDeg: Float,
    private val startX: Float,
    private val startY: Float
) {
    fun project(lat: Double, lon: Double): Offset {
        val x = startX + ((lon - minLon) * lonScale * pxPerDeg).toFloat()
        val y = startY + ((maxLat - lat) * pxPerDeg).toFloat()
        return Offset(x = x, y = y)
    }
}
