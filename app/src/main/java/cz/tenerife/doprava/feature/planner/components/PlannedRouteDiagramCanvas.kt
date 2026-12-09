package cz.tenerife.doprava.feature.planner.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.ui.theme.BoardBackground
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.core.ui.theme.ModeSimulation
import cz.tenerife.doprava.core.ui.theme.StatusMajorDelay
import cz.tenerife.doprava.core.ui.theme.StatusOnTime
import cz.tenerife.doprava.feature.lines.TitsaIslandNetworkData
import cz.tenerife.doprava.feature.planner.PlannedItinerary
import kotlin.math.cos
import kotlin.math.pow

/**
 * Interactive geographic diagram rendering a multi-leg planned A -> B bus journey on Tenerife:
 * - Tenerife coastline context
 * - Distinct colored leg polylines with bus number pills (`050`, `110`, ...)
 * - Dashed cyan walking connector at cross-platform transfers
 * - Origin (green), `(T)` transfer hubs (amber), and Destination (red) markers
 */
@Composable
fun PlannedRouteDiagramCanvas(
    itinerary: PlannedItinerary,
    interactiveZoom: Boolean,
    onOpenFullScreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val coordPoints = remember(itinerary.id) {
        buildList {
            for (leg in itinerary.legs) {
                for (stop in leg.stops) {
                    val lat = stop.latitude
                    val lon = stop.longitude
                    if (lat != null && lon != null) add(lat to lon)
                }
            }
            for (transfer in itinerary.transfers) {
                if (transfer.arrivalLat != null && transfer.arrivalLon != null) {
                    add(transfer.arrivalLat to transfer.arrivalLon)
                }
                if (transfer.departureLat != null && transfer.departureLon != null) {
                    add(transfer.departureLat to transfer.departureLon)
                }
            }
        }
    }

    if (coordPoints.size < 2) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .background(BoardBackground)
                .border(1.dp, BoardBorder, RoundedCornerShape(12.dp))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tr(
                    "GPS souřadnice zastávek nejsou v GTFS u této trasy k dispozici.",
                    "GPS coordinates for stops on this route are not present in GTFS."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = BoardTextSecondary
            )
        }
        return
    }

    val geoBounds = remember(coordPoints) {
        var minLat = coordPoints.minOf { it.first }
        var maxLat = coordPoints.maxOf { it.first }
        var minLon = coordPoints.minOf { it.second }
        var maxLon = coordPoints.maxOf { it.second }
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
        PlannerGeoBounds(minLat, maxLat, minLon, maxLon, lonScale)
    }

    var scale by remember(itinerary.id, interactiveZoom) { mutableFloatStateOf(1f) }
    var offset by remember(itinerary.id, interactiveZoom) { mutableStateOf(Offset.Zero) }

    val outlinePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BoardBackground.toArgb()
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
    }
    val fillPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val letterPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BoardBackground.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val pillBgPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val pillTextPaint = remember {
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
        val gestureModifier = if (interactiveZoom) {
            Modifier
                .fillMaxSize()
                .pointerInput(itinerary.id) {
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

        Canvas(modifier = gestureModifier) {
            val pad = if (interactiveZoom) 46.dp.toPx() else 28.dp.toPx()
            val projector = geoBounds.createProjector(size.width, size.height, pad)
            val detailScale = 1f / scale.pow(0.55f)

            withTransform({
                translate(left = offset.x, top = offset.y)
                scale(scaleX = scale, scaleY = scale, pivot = center)
            }) {
                // 1. Tenerife coastline backdrop
                val coastline = TitsaIslandNetworkData.tenerifeGeoCoastline
                if (coastline.isNotEmpty()) {
                    val coastPath = Path().apply {
                        val first = projector.project(coastline.first().first, coastline.first().second)
                        moveTo(first.x, first.y)
                        for (i in 1 until coastline.size) {
                            val pt = projector.project(coastline[i].first, coastline[i].second)
                            lineTo(pt.x, pt.y)
                        }
                        close()
                    }
                    drawPath(path = coastPath, color = BoardSurface)
                    drawPath(
                        path = coastPath,
                        color = BoardBorder,
                        style = Stroke(width = 1.4.dp.toPx() * detailScale, join = StrokeJoin.Round)
                    )
                }

                // 2. Walking transfer links (dashed cyan)
                for (transfer in itinerary.transfers) {
                    val aLat = transfer.arrivalLat
                    val aLon = transfer.arrivalLon
                    val dLat = transfer.departureLat
                    val dLon = transfer.departureLon
                    if (transfer.requiresWalk && aLat != null && aLon != null && dLat != null && dLon != null) {
                        val p1 = projector.project(aLat, aLon)
                        val p2 = projector.project(dLat, dLon)
                        drawLine(
                            color = ModeSimulation.copy(alpha = 0.9f),
                            start = p1,
                            end = p2,
                            strokeWidth = 2.6.dp.toPx() * detailScale,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(7.dp.toPx() * detailScale, 5.dp.toPx() * detailScale),
                                0f
                            )
                        )
                    }
                }

                // 3. Bus route legs
                for (leg in itinerary.legs) {
                    val legPts = leg.stops.mapNotNull { stop ->
                        val lat = stop.latitude ?: return@mapNotNull null
                        val lon = stop.longitude ?: return@mapNotNull null
                        stop to projector.project(lat, lon)
                    }
                    if (legPts.size >= 2) {
                        val legColor = Color(leg.routeColorHex)
                        val legPath = Path().apply {
                            moveTo(legPts.first().second.x, legPts.first().second.y)
                            for (i in 1 until legPts.size) {
                                val pt = legPts[i].second
                                lineTo(pt.x, pt.y)
                            }
                        }
                        drawPath(
                            path = legPath,
                            color = legColor.copy(alpha = 0.92f),
                            style = Stroke(
                                width = 3.6.dp.toPx() * detailScale,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        for (i in 1 until legPts.lastIndex) {
                            val (stop, pt) = legPts[i]
                            drawCircle(
                                color = BoardTextPrimary.copy(alpha = 0.72f),
                                radius = (if (stop.isTransferHub) 3.4.dp else 2.2.dp).toPx() * detailScale,
                                center = pt
                            )
                        }

                        // Midpoint line pill
                        val midPt = legPts[legPts.size / 2].second
                        val pillW = 30.dp.toPx() * detailScale
                        val pillH = 15.dp.toPx() * detailScale
                        pillBgPaint.color = legColor.toArgb()
                        drawContext.canvas.nativeCanvas.drawRoundRect(
                            midPt.x - pillW / 2f,
                            midPt.y - pillH / 2f,
                            midPt.x + pillW / 2f,
                            midPt.y + pillH / 2f,
                            4.dp.toPx() * detailScale,
                            4.dp.toPx() * detailScale,
                            pillBgPaint
                        )
                        pillTextPaint.textSize = 9.dp.toPx() * detailScale
                        drawContext.canvas.nativeCanvas.drawText(
                            leg.lineNumber,
                            midPt.x,
                            midPt.y + pillTextPaint.textSize * 0.35f,
                            pillTextPaint
                        )
                    }
                }

                // 4. Transfer hub (T) markers
                itinerary.transfers.forEachIndexed { idx, transfer ->
                    val tLat = transfer.departureLat ?: transfer.arrivalLat
                    val tLon = transfer.departureLon ?: transfer.arrivalLon
                    if (tLat != null && tLon != null) {
                        val pt = projector.project(tLat, tLon)
                        val radius = 8.5.dp.toPx() * detailScale
                        drawCircle(color = LedAmber, radius = radius, center = pt)
                        drawCircle(
                            color = BoardBackground,
                            radius = radius,
                            center = pt,
                            style = Stroke(width = 1.4.dp.toPx() * detailScale)
                        )
                        letterPaint.textSize = 9.5.dp.toPx() * detailScale
                        drawContext.canvas.nativeCanvas.drawText(
                            "T",
                            pt.x,
                            pt.y + letterPaint.textSize * 0.35f,
                            letterPaint
                        )
                        drawOutlinedText(
                            canvas = drawContext.canvas.nativeCanvas,
                            text = "T${idx + 1}: ${transfer.displayStopName}",
                            x = pt.x + 10.dp.toPx() * detailScale,
                            y = pt.y + 4.dp.toPx() * detailScale,
                            textSize = (if (interactiveZoom) 10.5.dp else 9.dp).toPx() * detailScale,
                            color = LedAmber.toArgb(),
                            outlinePaint = outlinePaint,
                            fillPaint = fillPaint
                        )
                    }
                }

                // 5. Origin stop marker (green)
                val firstStop = itinerary.legs.firstOrNull()?.stops?.firstOrNull {
                    it.latitude != null && it.longitude != null
                }
                if (firstStop?.latitude != null && firstStop.longitude != null) {
                    val pt = projector.project(firstStop.latitude, firstStop.longitude)
                    drawCircle(color = StatusOnTime.copy(alpha = 0.25f), radius = 13.dp.toPx() * detailScale, center = pt)
                    drawCircle(color = StatusOnTime, radius = 6.5.dp.toPx() * detailScale, center = pt)
                    drawCircle(color = BoardBackground, radius = 2.4.dp.toPx() * detailScale, center = pt)
                    drawOutlinedText(
                        canvas = drawContext.canvas.nativeCanvas,
                        text = firstStop.name,
                        x = pt.x + 10.dp.toPx() * detailScale,
                        y = pt.y - 6.dp.toPx() * detailScale,
                        textSize = (if (interactiveZoom) 10.5.dp else 9.dp).toPx() * detailScale,
                        color = StatusOnTime.toArgb(),
                        outlinePaint = outlinePaint,
                        fillPaint = fillPaint
                    )
                }

                // 6. Destination stop marker (red)
                val lastStop = itinerary.legs.lastOrNull()?.stops?.lastOrNull {
                    it.latitude != null && it.longitude != null
                }
                if (lastStop?.latitude != null && lastStop.longitude != null) {
                    val pt = projector.project(lastStop.latitude, lastStop.longitude)
                    drawCircle(color = StatusMajorDelay.copy(alpha = 0.25f), radius = 13.dp.toPx() * detailScale, center = pt)
                    drawCircle(color = StatusMajorDelay, radius = 6.5.dp.toPx() * detailScale, center = pt)
                    drawCircle(color = BoardBackground, radius = 2.4.dp.toPx() * detailScale, center = pt)
                    drawOutlinedText(
                        canvas = drawContext.canvas.nativeCanvas,
                        text = lastStop.name,
                        x = pt.x + 10.dp.toPx() * detailScale,
                        y = pt.y + 12.dp.toPx() * detailScale,
                        textSize = (if (interactiveZoom) 10.5.dp else 9.dp).toPx() * detailScale,
                        color = StatusMajorDelay.toArgb(),
                        outlinePaint = outlinePaint,
                        fillPaint = fillPaint
                    )
                }
            }
        }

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

private data class PlannerGeoBounds(
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double,
    val lonScale: Double
) {
    fun createProjector(width: Float, height: Float, paddingPx: Float): PlannerGeoProjector {
        val availW = (width - paddingPx * 2f).coerceAtLeast(10f)
        val availH = (height - paddingPx * 2f).coerceAtLeast(10f)
        val latSpan = (maxLat - minLat).coerceAtLeast(0.001)
        val lonSpanScaled = ((maxLon - minLon) * lonScale).coerceAtLeast(0.001)
        val scale = minOf(availW / lonSpanScaled.toFloat(), availH / latSpan.toFloat())
        val contentW = lonSpanScaled.toFloat() * scale
        val contentH = latSpan.toFloat() * scale
        val offsetX = paddingPx + (availW - contentW) / 2f
        val offsetY = paddingPx + (availH - contentH) / 2f
        return PlannerGeoProjector(minLat, maxLat, minLon, lonScale, scale, offsetX, offsetY)
    }
}

private class PlannerGeoProjector(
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
