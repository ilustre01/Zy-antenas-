package com.example.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.LocalAppCopy
import com.example.core.PhysicsConstants.round1
import com.example.domain.AntennaDesignSpec
import com.example.domain.ElementRole
import com.example.domain.PolarizationType
import com.example.domain.RfSweepPoint
import com.example.domain.ValueOrigin
import com.example.domain.Vec3
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralCritical
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.TechCyan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun ZyLogoMark(modifier: Modifier = Modifier, size: Dp = 56.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val apexY = h * 0.34f

        // Concentric cyan & electric blue RF wave arcs
        listOf(
            Triple(w * 0.16f, TechCyan, 3.2f),
            Triple(w * 0.27f, ElectricBlue, 2.8f),
            Triple(w * 0.38f, TechCyan, 2.4f)
        ).forEach { (r, color, strokeW) ->
            drawArc(
                color = color,
                startAngle = 145f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(cx - r, apexY - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -35f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(cx - r, apexY - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }

        // Lattice antenna tower
        val leftBase = Offset(cx - w * 0.22f, h * 0.90f)
        val rightBase = Offset(cx + w * 0.22f, h * 0.90f)
        val apex = Offset(cx, apexY)
        val towerColor = Color(0xFFDCEBF7)
        drawLine(towerColor, apex, leftBase, strokeWidth = 3.2f, cap = StrokeCap.Round)
        drawLine(towerColor, apex, rightBase, strokeWidth = 3.2f, cap = StrokeCap.Round)
        drawLine(towerColor, leftBase, rightBase, strokeWidth = 3.2f, cap = StrokeCap.Round)
        // Cross braces
        val midL = Offset(cx - w * 0.12f, h * 0.65f)
        val midR = Offset(cx + w * 0.12f, h * 0.65f)
        drawLine(TechCyan.copy(alpha = 0.85f), midL, rightBase, strokeWidth = 2.0f)
        drawLine(TechCyan.copy(alpha = 0.85f), midR, leftBase, strokeWidth = 2.0f)
        drawCircle(TechCyan, radius = w * 0.055f, center = apex)
    }
}

@Composable
fun OfflineStatusPill(
    modifier: Modifier = Modifier,
    isOnline: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val copy = LocalAppCopy.current
    val badgeColor = if (isOnline) TechCyan else SignalGreen
    val badgeText = if (isOnline) copy.onlineBadge else copy.offlineBadge
    val badgeIcon = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CheckCircle
    Surface(
        modifier = if (onClick != null) modifier.clickable { onClick() } else modifier,
        shape = RoundedCornerShape(50),
        color = badgeColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = badgeIcon,
                contentDescription = badgeText,
                tint = badgeColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun OriginBadge(origin: ValueOrigin, modifier: Modifier = Modifier) {
    val copy = LocalAppCopy.current
    val (label, color) = when (origin) {
        ValueOrigin.CALCULATED -> copy.calculatedLabel to ElectricBlue
        ValueOrigin.SIMULATED -> copy.simulatedLabel to TechCyan
        ValueOrigin.MEASURED -> copy.measuredLabel to SignalGreen
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

@Composable
fun InteractiveAntenna3DViewport(
    spec: AntennaDesignSpec,
    compareSpec: AntennaDesignSpec? = null,
    yawDeg: Float,
    pitchDeg: Float,
    zoom: Float,
    onRotateDelta: (dx: Float, dy: Float) -> Unit,
    showReflector: Boolean = true,
    showBoom: Boolean = true,
    showFeedPoint: Boolean = true,
    showDimensions: Boolean = true,
    showPolarizationArrow: Boolean = true,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    Box(
        modifier = modifier
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0E253D), surfaceColor)
                ),
                shape = RoundedCornerShape(16.dp)
            )
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onRotateDelta(dragAmount.x * 0.45f, dragAmount.y * 0.45f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f

            // Perspective ground reference grid
            val gridStep = 28f
            for (i in -6..6) {
                val p = i * gridStep
                drawLine(gridColor, Offset(cx + p, h * 0.15f), Offset(cx + p, h * 0.90f), strokeWidth = 0.8f)
                drawLine(gridColor, Offset(w * 0.1f, cy + p * 0.6f), Offset(w * 0.9f, cy + p * 0.6f), strokeWidth = 0.8f)
            }

            // Compute auto-scale from bounding box
            val maxCoord = spec.segments3D.flatMap {
                listOf(
                    kotlin.math.abs(it.start.x), kotlin.math.abs(it.start.y), kotlin.math.abs(it.start.z),
                    kotlin.math.abs(it.end.x), kotlin.math.abs(it.end.y), kotlin.math.abs(it.end.z)
                )
            }.maxOrNull()?.coerceAtLeast(40f) ?: 200f
            val baseScale = (minOf(w, h) * 0.36f / maxCoord) * zoom.coerceIn(0.45f, 3.2f)

            val yaw = Math.toRadians(yawDeg.toDouble())
            val pitch = Math.toRadians(pitchDeg.toDouble())
            val cosY = cos(yaw).toFloat(); val sinY = sin(yaw).toFloat()
            val cosP = cos(pitch).toFloat(); val sinP = sin(pitch).toFloat()

            fun project(v: Vec3): Pair<Offset, Float> {
                // Rotate around Y (yaw) then X (pitch)
                val rx = v.x * cosY + v.z * sinY
                val rz1 = -v.x * sinY + v.z * cosY
                val ry = v.y * cosP - rz1 * sinP
                val rz = v.y * sinP + rz1 * cosP
                val fov = 950f
                val depthFactor = (fov / (fov + rz * 0.35f)).coerceIn(0.45f, 1.8f)
                val sx = cx + rx * baseScale * depthFactor
                val sy = cy - ry * baseScale * depthFactor
                return Offset(sx, sy) to rz
            }

            // Draw optional Ghost Comparison Model
            compareSpec?.segments3D?.forEach { seg ->
                val (p1, _) = project(seg.start)
                val (p2, _) = project(seg.end)
                drawLine(
                    color = AmberWarn.copy(alpha = 0.38f),
                    start = p1,
                    end = p2,
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }

            // Sort segments painter's algorithm by Z depth
            val visibleSegments = spec.segments3D.filter { seg ->
                when (seg.role) {
                    ElementRole.REFLECTOR, ElementRole.PATCH_PLATE, ElementRole.DISH_SHELL -> showReflector
                    ElementRole.BOOM -> showBoom
                    ElementRole.FEED_POINT -> showFeedPoint
                    else -> true
                }
            }.map { seg ->
                val (p1, z1) = project(seg.start)
                val (p2, z2) = project(seg.end)
                Triple(seg, p1 to p2, (z1 + z2) / 2f)
            }.sortedByDescending { it.third }

            visibleSegments.forEach { (seg, pts, _) ->
                val (p1, p2) = pts
                if (seg.role == ElementRole.FEED_POINT) {
                    val mid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
                    drawCircle(TechCyan.copy(alpha = 0.35f), radius = 16f, center = mid)
                    drawCircle(TechCyan, radius = 7f, center = mid)
                } else {
                    val segColor = when (seg.role) {
                        ElementRole.BOOM -> Color(0xFF687E94)
                        ElementRole.REFLECTOR, ElementRole.DISH_SHELL -> Color(0xFFA7BBD0)
                        ElementRole.DRIVEN, ElementRole.HELIX_COIL -> TechCyan
                        ElementRole.DIRECTOR -> Color(0xFFD5E4F2)
                        ElementRole.GROUND_PLANE -> ElectricBlue.copy(alpha = 0.85f)
                        ElementRole.PATCH_PLATE -> ElectricBlue.copy(alpha = 0.25f)
                        ElementRole.FEED_POINT -> TechCyan
                    }
                    val strokeW = (seg.diameterMm * baseScale * 0.75f).coerceIn(2.5f, 14f)
                    // Metallic shadow + highlight core
                    drawLine(Color.Black.copy(alpha = 0.35f), p1 + Offset(2f, 2f), p2 + Offset(2f, 2f), strokeWidth = strokeW, cap = StrokeCap.Round)
                    drawLine(segColor, p1, p2, strokeWidth = strokeW, cap = StrokeCap.Round)
                    drawLine(Color.White.copy(alpha = 0.4f), p1, p2, strokeWidth = (strokeW * 0.25f).coerceAtLeast(1f), cap = StrokeCap.Round)
                }
            }

            // Polarization vector indicator
            if (showPolarizationArrow) {
                val polStart = Offset(w * 0.12f, h * 0.82f)
                val polEnd = when (spec.polarization) {
                    PolarizationType.HORIZONTAL -> Offset(w * 0.24f, h * 0.82f)
                    PolarizationType.SLANT_45 -> Offset(w * 0.20f, h * 0.70f)
                    else -> Offset(w * 0.12f, h * 0.66f)
                }
                drawLine(SignalGreen, polStart, polEnd, strokeWidth = 3f, cap = StrokeCap.Round)
                drawCircle(SignalGreen, radius = 4f, center = polEnd)
            }
        }

        if (showDimensions) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                color = Color(0xAA060D17),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, TechCyan.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                    Text(
                        text = "${spec.input.antennaType.displayNameEs} · ${spec.input.targetFreqMHz.toInt()} MHz",
                        style = MaterialTheme.typography.labelSmall,
                        color = TechCyan
                    )
                    Text(
                        text = "L: ${round1(spec.totalLengthMm / 10.0)} cm | W: ${round1(spec.totalWidthMm / 10.0)} cm",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }

        if (compareSpec != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                color = Color(0xAA1F1605),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AmberWarn)
            ) {
                Text(
                    text = "VS ${compareSpec.input.modelName}",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarn
                )
            }
        }
    }
}

@Composable
fun TechnicalBlueprint2DCanvas(
    spec: AntennaDesignSpec,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFF3F7FB),
        border = BorderStroke(1.5.dp, Color(0xFF90B2D4))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val gridColor = Color(0xFFD5E3F0)
                val step = 24f
                var x = 0f
                while (x < w) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                    x += step
                }
                var y = 0f
                while (y < h) {
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                    y += step
                }

                // Draw top-down projection of antenna segments
                val minZ = spec.segments3D.minOfOrNull { minOf(it.start.z, it.end.z) } ?: -100f
                val maxZ = spec.segments3D.maxOfOrNull { maxOf(it.start.z, it.end.z) } ?: 100f
                val minY = spec.segments3D.minOfOrNull { minOf(it.start.x, it.end.x, it.start.y, it.end.y) } ?: -100f
                val maxY = spec.segments3D.maxOfOrNull { maxOf(it.start.x, it.end.x, it.start.y, it.end.y) } ?: 100f
                val spanZ = (maxZ - minZ).coerceAtLeast(40f)
                val spanY = (maxY - minY).coerceAtLeast(40f)
                val scale = minOf((w * 0.72f) / spanZ, (h * 0.62f) / spanY)
                val cx = w / 2f
                val cy = h / 2f + 10f
                val midZ = (minZ + maxZ) / 2f

                spec.segments3D.forEach { seg ->
                    val x1 = cx + (seg.start.z - midZ) * scale
                    val x2 = cx + (seg.end.z - midZ) * scale
                    val p1 = if (kotlin.math.abs(seg.start.y - seg.end.y) > kotlin.math.abs(seg.start.x - seg.end.x)) seg.start.y else seg.start.x
                    val p2 = if (kotlin.math.abs(seg.start.y - seg.end.y) > kotlin.math.abs(seg.start.x - seg.end.x)) seg.end.y else seg.end.x
                    val y1 = cy + p1 * scale
                    val y2 = cy + p2 * scale
                    val col = when (seg.role) {
                        ElementRole.FEED_POINT -> Color(0xFF008B80)
                        ElementRole.BOOM -> Color(0xFF546E7A)
                        else -> Color(0xFF102A43)
                    }
                    drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = 4.5f, cap = StrokeCap.Round)
                }

                // Dimension framing lines
                val dimColor = Color(0xFF1565C0)
                drawLine(dimColor, Offset(w * 0.14f, 26f), Offset(w * 0.86f, 26f), strokeWidth = 2f)
                drawLine(dimColor, Offset(w * 0.14f, 20f), Offset(w * 0.14f, 32f), strokeWidth = 2f)
                drawLine(dimColor, Offset(w * 0.86f, 20f), Offset(w * 0.86f, 32f), strokeWidth = 2f)

                drawLine(dimColor, Offset(24f, h * 0.22f), Offset(24f, h * 0.82f), strokeWidth = 2f)
                drawLine(dimColor, Offset(18f, h * 0.22f), Offset(30f, h * 0.22f), strokeWidth = 2f)
                drawLine(dimColor, Offset(18f, h * 0.82f), Offset(30f, h * 0.82f), strokeWidth = 2f)
            }

            Text(
                text = "L: ${round1(spec.totalLengthMm / 10.0)} cm",
                color = Color(0xFF0B2545),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
            )
            Text(
                text = "W: ${round1(spec.totalWidthMm / 10.0)} cm",
                color = Color(0xFF0B2545),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 34.dp, bottom = 6.dp)
            )
        }
    }
}

@Composable
fun RsrpSemicircleGauge(
    rsrpDbm: Int?,
    qualityLabel: String,
    modifier: Modifier = Modifier
) {
    val qualityColor = when {
        rsrpDbm == null -> MetallicSilver
        rsrpDbm >= -85 -> SignalGreen
        rsrpDbm >= -100 -> TechCyan
        rsrpDbm >= -112 -> AmberWarn
        else -> CoralCritical
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(210.dp, 130.dp)) {
            val stroke = 20.dp.toPx()
            val arcSize = Size(size.width - stroke, (size.width - stroke))
            val topLeft = Offset(stroke / 2f, stroke / 2f)

            // Background arc
            drawArc(
                color = Color(0xFF1A2D45),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            // Gradient colored sweep proportional to RSRP (-130 to -60 dBm)
            val norm = if (rsrpDbm != null) ((rsrpDbm + 130f) / 70f).coerceIn(0.05f, 1f) else 0.0f
            if (norm > 0f) {
                drawArc(
                    brush = Brush.horizontalGradient(listOf(SignalGreen, TechCyan, AmberWarn, CoralCritical)),
                    startAngle = 180f,
                    sweepAngle = 180f * norm,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 28.dp)
        ) {
            Text(
                text = rsrpDbm?.toString() ?: "N/D",
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "dBm (RSRP)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = qualityColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, qualityColor.copy(alpha = 0.6f))
            ) {
                Text(
                    text = qualityLabel,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = qualityColor
                )
            }
        }
    }
}

@Composable
fun LiveSignalLineChart(
    values: List<Int>,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        listOf(0.2f, 0.5f, 0.8f).forEach { frac ->
            drawLine(gridColor, Offset(0f, h * frac), Offset(w, h * frac), strokeWidth = 1f)
        }
        if (values.size >= 2) {
            val path = Path()
            val fillPath = Path()
            values.forEachIndexed { idx, dbm ->
                val x = w * idx / (values.size - 1).coerceAtLeast(1)
                val normY = ((dbm + 130f) / 70f).coerceIn(0f, 1f)
                val y = h - normY * (h * 0.85f) - h * 0.08f
                if (idx == 0) {
                    path.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    path.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (idx == values.lastIndex) {
                    fillPath.lineTo(x, h)
                    fillPath.close()
                }
            }
            drawPath(
                fillPath,
                brush = Brush.verticalGradient(listOf(TechCyan.copy(alpha = 0.3f), Color.Transparent))
            )
            drawPath(path, color = TechCyan, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
        }
    }
}

@Composable
fun RadiationPolarChart(
    ePlaneDbi: List<Float>,
    hPlaneDbi: List<Float>,
    maxGainDbi: Double,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = minOf(size.width, size.height) * 0.43f

        // Concentric dB rings (0 dB, -10 dB, -20 dB)
        listOf(1f, 0.66f, 0.33f).forEach { f ->
            drawCircle(gridColor, radius = maxR * f, center = Offset(cx, cy), style = Stroke(width = 1.2f))
        }
        // Spokes every 45 deg
        for (a in 0 until 360 step 45) {
            val rad = Math.toRadians(a.toDouble())
            drawLine(
                gridColor,
                Offset(cx, cy),
                Offset(cx + (maxR * sin(rad)).toFloat(), cy - (maxR * cos(rad)).toFloat()),
                strokeWidth = 1f
            )
        }

        fun buildPolarPath(pattern: List<Float>): Path {
            val p = Path()
            val floorDb = (maxGainDbi - 30.0).toFloat()
            pattern.forEachIndexed { deg, gain ->
                val norm = ((gain - floorDb) / 30f).coerceIn(0.05f, 1f)
                val r = maxR * norm
                val rad = Math.toRadians(deg.toDouble())
                val x = cx + (r * sin(rad)).toFloat()
                val y = cy - (r * cos(rad)).toFloat()
                if (deg == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            return p
        }

        if (hPlaneDbi.size == 360) {
            drawPath(buildPolarPath(hPlaneDbi), color = ElectricBlue, style = Stroke(width = 3f))
        }
        if (ePlaneDbi.size == 360) {
            val ePath = buildPolarPath(ePlaneDbi)
            drawPath(ePath, color = TechCyan.copy(alpha = 0.16f))
            drawPath(ePath, color = TechCyan, style = Stroke(width = 3.5f))
        }
    }
}

@Composable
fun VswrSweepChart(
    sweep: List<RfSweepPoint>,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Reference VSWR = 2.0 line (max plotted VSWR = 5.0)
        val y2 = h - ((2.0f - 1.0f) / 4.0f) * h * 0.86f - h * 0.07f
        drawLine(SignalGreen.copy(alpha = 0.65f), Offset(0f, y2), Offset(w, y2), strokeWidth = 1.8f)
        drawLine(gridColor, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1f)

        if (sweep.size >= 2) {
            val path = Path()
            sweep.forEachIndexed { idx, pt ->
                val x = w * idx / (sweep.size - 1)
                val v = pt.vswr.toFloat().coerceIn(1.0f, 5.0f)
                val norm = (v - 1.0f) / 4.0f
                val y = h - norm * h * 0.86f - h * 0.07f
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = TechCyan, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
        }
    }
}
