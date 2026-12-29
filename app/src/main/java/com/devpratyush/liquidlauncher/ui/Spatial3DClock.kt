package com.devpratyush.liquidlauncher.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devpratyush.liquidlauncher.data.GlassStyle
import com.devpratyush.liquidlauncher.data.SpatialClockFace
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.cos
import kotlin.math.sin

private data class ClockSnapshot(
    val hourStr: String,
    val minStr: String,
    val dayName: String,
    val dayNum: String,
    val monthStr: String,
    val yearStr: String,
    val hour12: Int,
    val minute: Int,
    val second: Int
)

@Composable
private fun rememberClockSnapshot(): ClockSnapshot {
    val context = LocalContext.current
    val is24h = remember(context) { DateFormat.is24HourFormat(context) }

    fun capture(): ClockSnapshot {
        val cal = Calendar.getInstance()
        val rawH = cal.get(Calendar.HOUR_OF_DAY)
        val dispH = if (is24h) rawH else {
            val h12 = rawH % 12
            if (h12 == 0) 12 else h12
        }
        val d = cal.time
        return ClockSnapshot(
            hourStr = "%02d".format(dispH),
            minStr = "%02d".format(cal.get(Calendar.MINUTE)),
            dayName = SimpleDateFormat("EEE", Locale.getDefault()).format(d).uppercase(Locale.getDefault()),
            dayNum = "%02d".format(cal.get(Calendar.DAY_OF_MONTH)),
            monthStr = SimpleDateFormat("MMM", Locale.getDefault()).format(d).uppercase(Locale.getDefault()),
            yearStr = SimpleDateFormat("yyyy", Locale.getDefault()).format(d),
            hour12 = cal.get(Calendar.HOUR),
            minute = cal.get(Calendar.MINUTE),
            second = cal.get(Calendar.SECOND)
        )
    }

    var snap by remember { mutableStateOf(capture()) }
    LaunchedEffect(is24h) {
        while (true) {
            snap = capture()
            delay(1000L)
        }
    }
    return snap
}

@Composable
fun Spatial3DClockHero(
    face: SpatialClockFace,
    sizeDp: Float,
    glassStyle: GlassStyle,
    clockOpacity: Float,
    dualTone: Boolean,
    enable3DTilt: Boolean,
    gyroTilt: Offset
) {
    val snap = rememberClockSnapshot()
    val density = LocalDensity.current.density

    val primaryColor = Color(0xFFECEEF3)
    val secondaryColor = if (dualTone) Color(0xFFC5CDD8) else primaryColor

    val tiltModifier = Modifier.graphicsLayer {
        if (enable3DTilt) {
            rotationY = gyroTilt.x * 11f
            rotationX = -gyroTilt.y * 9f
            cameraDistance = 14f * density
        }
    }

    Box(modifier = tiltModifier, contentAlignment = Alignment.Center) {
        when (face) {
            SpatialClockFace.FLUX_TALL -> FluxTallClock(snap, sizeDp, primaryColor, secondaryColor, gyroTilt)
            SpatialClockFace.SPLIT_OUTLINE -> SplitOutlineClock(snap, sizeDp, primaryColor, secondaryColor)
            SpatialClockFace.EXTRUDE_3D -> Extrude3DClock(snap, sizeDp, primaryColor, secondaryColor, gyroTilt)
            SpatialClockFace.CHROMATIC_3D -> Chromatic3DClock(snap, sizeDp, primaryColor, gyroTilt)
            SpatialClockFace.LIQUID_PILL -> LiquidGlassPillClock(snap, sizeDp, glassStyle, clockOpacity, primaryColor, secondaryColor)
            SpatialClockFace.DOT_MATRIX -> DotMatrixClock(snap, sizeDp, primaryColor, secondaryColor)
            SpatialClockFace.RETRO_FLIP -> RetroFlipClock(snap, sizeDp, glassStyle, primaryColor, secondaryColor)
            SpatialClockFace.FROSTED_ROUND -> FrostedAnalogRoundClock(snap, sizeDp, glassStyle, clockOpacity)
        }
    }
}

@Composable
fun Spatial3DClockWidgetCard(
    face: SpatialClockFace,
    glassStyle: GlassStyle,
    dualTone: Boolean,
    enable3DTilt: Boolean,
    useGlassContainer: Boolean,
    gyroTilt: Offset
) {
    val snap = rememberClockSnapshot()
    val density = LocalDensity.current.density
    val primaryColor = Color(0xFFF0F2F6)
    val secondaryColor = if (dualTone) Color(0xFFBEC8D6) else primaryColor

    val containerModifier = if (useGlassContainer) {
        Modifier
            .fillMaxWidth()
            .liquidGlass(glassStyle, cornerOverride = 26.dp)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 8.dp)
    }

    Row(
        modifier = containerModifier.graphicsLayer {
            if (enable3DTilt) {
                rotationY = gyroTilt.x * 7f
                rotationX = -gyroTilt.y * 5f
                cameraDistance = 12f * density
            }
        },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Crisp Condensed Wide Time Display (HH:MM)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "${snap.hourStr}:${snap.minStr}",
                color = primaryColor,
                fontSize = 46.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.5).sp,
                modifier = Modifier.graphicsLayer { scaleX = 0.84f }
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "%02d".format(snap.second),
                color = secondaryColor.copy(alpha = 0.72f),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        // Right: Side Metadata (Day, Date, Year + Face Tag)
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${snap.dayName}  ${snap.dayNum}  ${snap.monthStr}",
                color = primaryColor.copy(alpha = 0.92f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${snap.yearStr} • ${face.label}",
                color = secondaryColor.copy(alpha = 0.70f),
                fontSize = 11.sp
            )
        }
    }
}

/**
 * Matches the user's exact Spatial3D lockscreen clock shown in 3964.mp4 @ 00:15.500:
 * Huge tall condensed stacked HH / MM with rotated vertical "MON 28 DEC" on the left and "2026" on the right.
 */
@Composable
private fun FluxTallClock(
    snap: ClockSnapshot,
    sizeDp: Float,
    primaryColor: Color,
    secondaryColor: Color,
    gyroTilt: Offset
) {
    val scale = (sizeDp / 216f).coerceIn(0.68f, 1.35f)
    val boxW = (240f * scale).dp
    val boxH = (268f * scale).dp

    val condensedBold = remember {
        Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }
    val paintHour = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = condensedBold
            textAlign = Paint.Align.CENTER
            textScaleX = 0.80f
        }
    }
    val paintMin = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = condensedBold
            textAlign = Paint.Align.CENTER
            textScaleX = 0.80f
        }
    }
    val paintSide = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.20f
        }
    }

    Box(modifier = Modifier.size(boxW, boxH)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val digitSize = h * 0.56f
            val depthShiftX = gyroTilt.x * 5f
            val depthShiftY = gyroTilt.y * 5f

            paintHour.textSize = digitSize
            paintMin.textSize = digitSize
            paintSide.textSize = h * 0.056f

            val fm = paintHour.fontMetrics
            val capH = -fm.ascent * 0.86f
            val hourBaseline = (h * 0.49f) + (capH * 0.10f) - (h * 0.02f)
            val minBaseline = h * 0.96f

            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas

                // Subtle 3D shadow depth behind stacked digits
                paintHour.color = Color.Black.copy(alpha = 0.18f).toArgb()
                nc.drawText(snap.hourStr, cx + depthShiftX, hourBaseline + depthShiftY, paintHour)
                paintMin.color = Color.Black.copy(alpha = 0.18f).toArgb()
                nc.drawText(snap.minStr, cx + depthShiftX, minBaseline + depthShiftY, paintMin)

                // Crisp Hours (top) & Minutes (bottom)
                paintHour.color = primaryColor.toArgb()
                nc.drawText(snap.hourStr, cx, hourBaseline, paintHour)

                paintMin.color = secondaryColor.toArgb()
                nc.drawText(snap.minStr, cx, minBaseline, paintMin)

                // Left vertical rotated date ("MON  28  DEC") reading upward
                paintSide.color = primaryColor.copy(alpha = 0.90f).toArgb()
                nc.save()
                nc.translate(w * 0.145f, h * 0.72f)
                nc.rotate(-90f)
                nc.drawText("${snap.dayName}  ${snap.dayNum}  ${snap.monthStr}", 0f, 0f, paintSide)
                nc.restore()

                // Right vertical rotated year ("2026") along top-right of hour digits
                paintSide.color = primaryColor.copy(alpha = 0.88f).toArgb()
                nc.save()
                nc.translate(w * 0.855f, h * 0.25f)
                nc.rotate(90f)
                nc.drawText(snap.yearStr, 0f, 0f, paintSide)
                nc.restore()
            }
        }
    }
}

@Composable
private fun SplitOutlineClock(
    snap: ClockSnapshot,
    sizeDp: Float,
    primaryColor: Color,
    secondaryColor: Color
) {
    val scale = (sizeDp / 216f).coerceIn(0.68f, 1.35f)
    val condensedBold = remember { Typeface.create("sans-serif-condensed", Typeface.BOLD) }
    val fillPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = condensedBold
            textAlign = Paint.Align.CENTER
            textScaleX = 0.86f
            style = Paint.Style.FILL
        }
    }
    val strokePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = condensedBold
            textAlign = Paint.Align.CENTER
            textScaleX = 0.86f
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
    }

    Box(modifier = Modifier.size((230f * scale).dp, (256f * scale).dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fillPaint.textSize = h * 0.54f
            strokePaint.textSize = h * 0.54f
            strokePaint.strokeWidth = (h * 0.014f).coerceAtLeast(3f)
            fillPaint.color = primaryColor.toArgb()
            strokePaint.color = secondaryColor.toArgb()

            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                nc.drawText(snap.hourStr, w / 2f, h * 0.46f, fillPaint)
                nc.drawText(snap.minStr, w / 2f, h * 0.94f, strokePaint)
            }
        }
    }
}

@Composable
private fun Extrude3DClock(
    snap: ClockSnapshot,
    sizeDp: Float,
    primaryColor: Color,
    secondaryColor: Color,
    gyroTilt: Offset
) {
    val scale = (sizeDp / 216f).coerceIn(0.68f, 1.35f)
    val condensedBold = remember { Typeface.create("sans-serif-condensed", Typeface.BOLD) }
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = condensedBold
            textAlign = Paint.Align.CENTER
            textScaleX = 0.84f
        }
    }

    Box(modifier = Modifier.size((236f * scale).dp, (260f * scale).dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            paint.textSize = h * 0.54f
            val stepX = (gyroTilt.x * 2.4f).coerceIn(-3f, 3f) + 1.2f
            val stepY = (gyroTilt.y * 2.0f).coerceIn(-3f, 3f) + 1.8f

            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                for (layer in 7 downTo 1) {
                    val alpha = (0.08f + (7 - layer) * 0.045f).coerceAtMost(0.45f)
                    paint.color = Color(0xFF424A58).copy(alpha = alpha).toArgb()
                    nc.drawText(snap.hourStr, w / 2f + stepX * layer, h * 0.46f + stepY * layer, paint)
                    nc.drawText(snap.minStr, w / 2f + stepX * layer, h * 0.94f + stepY * layer, paint)
                }
                paint.color = primaryColor.toArgb()
                nc.drawText(snap.hourStr, w / 2f, h * 0.46f, paint)
                paint.color = secondaryColor.toArgb()
                nc.drawText(snap.minStr, w / 2f, h * 0.94f, paint)
            }
        }
    }
}

@Composable
private fun Chromatic3DClock(
    snap: ClockSnapshot,
    sizeDp: Float,
    primaryColor: Color,
    gyroTilt: Offset
) {
    val scale = (sizeDp / 216f).coerceIn(0.68f, 1.35f)
    val condensedBold = remember { Typeface.create("sans-serif-condensed", Typeface.BOLD) }
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = condensedBold
            textAlign = Paint.Align.CENTER
            textScaleX = 0.84f
        }
    }

    Box(modifier = Modifier.size((236f * scale).dp, (260f * scale).dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            paint.textSize = h * 0.54f
            val shift = 7f + gyroTilt.x * 6f
            val shiftY = gyroTilt.y * 4f

            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                paint.color = Color(0xFF48D1FF).copy(alpha = 0.58f).toArgb()
                nc.drawText(snap.hourStr, w / 2f - shift, h * 0.46f - shiftY, paint)
                nc.drawText(snap.minStr, w / 2f - shift, h * 0.94f - shiftY, paint)

                paint.color = Color(0xFFFF6B9E).copy(alpha = 0.52f).toArgb()
                nc.drawText(snap.hourStr, w / 2f + shift, h * 0.46f + shiftY, paint)
                nc.drawText(snap.minStr, w / 2f + shift, h * 0.94f + shiftY, paint)

                paint.color = primaryColor.toArgb()
                nc.drawText(snap.hourStr, w / 2f, h * 0.46f, paint)
                nc.drawText(snap.minStr, w / 2f, h * 0.94f, paint)
            }
        }
    }
}

@Composable
private fun LiquidGlassPillClock(
    snap: ClockSnapshot,
    sizeDp: Float,
    glassStyle: GlassStyle,
    clockOpacity: Float,
    primaryColor: Color,
    secondaryColor: Color
) {
    val scale = (sizeDp / 216f).coerceIn(0.75f, 1.3f)
    Column(
        modifier = Modifier
            .width((244f * scale).dp)
            .liquidGlass(glassStyle, cornerOverride = (44f * scale).dp, alphaOverride = clockOpacity)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "${snap.hourStr}:${snap.minStr}",
            color = primaryColor,
            fontSize = (58f * scale).sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-2).sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${snap.dayName}, ${snap.dayNum} ${snap.monthStr} ${snap.yearStr}",
            color = secondaryColor.copy(alpha = 0.85f),
            fontSize = (13f * scale).sp,
            letterSpacing = 1.6.sp
        )
    }
}

private val DOT_FONT = mapOf(
    '0' to listOf("111", "101", "101", "101", "111"),
    '1' to listOf("010", "110", "010", "010", "111"),
    '2' to listOf("111", "001", "111", "100", "111"),
    '3' to listOf("111", "001", "111", "001", "111"),
    '4' to listOf("101", "101", "111", "001", "001"),
    '5' to listOf("111", "100", "111", "001", "111"),
    '6' to listOf("111", "100", "111", "101", "111"),
    '7' to listOf("111", "001", "010", "010", "010"),
    '8' to listOf("111", "101", "111", "101", "111"),
    '9' to listOf("111", "101", "111", "001", "111"),
    ':' to listOf("0", "1", "0", "1", "0")
)

@Composable
private fun DotMatrixClock(
    snap: ClockSnapshot,
    sizeDp: Float,
    primaryColor: Color,
    secondaryColor: Color
) {
    val scale = (sizeDp / 216f).coerceIn(0.70f, 1.30f)
    val timeStr = "${snap.hourStr}:${snap.minStr}"
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(modifier = Modifier.size((248f * scale).dp, (76f * scale).dp)) {
            val cols = timeStr.sumOf { (DOT_FONT[it]?.first()?.length ?: 1) + 1 } - 1
            val cell = minOf(size.width / cols.toFloat(), size.height / 5f)
            val totalW = cols * cell
            val startX = (size.width - totalW) / 2f
            val radius = cell * 0.36f
            var curCol = 0
            timeStr.forEachIndexed { idx, ch ->
                val grid = DOT_FONT[ch] ?: return@forEachIndexed
                val color = if (idx >= 3) secondaryColor else primaryColor
                grid.forEachIndexed { r, row ->
                    row.forEachIndexed { c, bit ->
                        if (bit == '1') {
                            drawCircle(
                                color = color,
                                radius = radius,
                                center = Offset(startX + (curCol + c + 0.5f) * cell, (r + 0.5f) * cell)
                            )
                        }
                    }
                }
                curCol += grid.first().length + 1
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "${snap.dayName} • ${snap.dayNum} ${snap.monthStr} • ${snap.yearStr}",
            color = primaryColor.copy(alpha = 0.85f),
            fontSize = (12f * scale).sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.6.sp
        )
    }
}

@Composable
private fun RetroFlipClock(
    snap: ClockSnapshot,
    sizeDp: Float,
    glassStyle: GlassStyle,
    primaryColor: Color,
    secondaryColor: Color
) {
    val scale = (sizeDp / 216f).coerceIn(0.70f, 1.25f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy((12f * scale).dp)) {
            FlipCard(snap.hourStr, scale, glassStyle, primaryColor)
            FlipCard(snap.minStr, scale, glassStyle, secondaryColor)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "${snap.dayName}, ${snap.dayNum} ${snap.monthStr} ${snap.yearStr}",
            color = primaryColor.copy(alpha = 0.85f),
            fontSize = (12f * scale).sp,
            letterSpacing = 1.4.sp
        )
    }
}

@Composable
private fun FlipCard(digits: String, scale: Float, glassStyle: GlassStyle, textColor: Color) {
    Box(
        modifier = Modifier
            .size((108f * scale).dp, (120f * scale).dp)
            .liquidGlass(glassStyle, cornerOverride = (22f * scale).dp, alphaOverride = 0.34f),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = digits,
            color = textColor,
            fontSize = (64f * scale).sp,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(Color.Black.copy(alpha = 0.45f))
        )
    }
}

@Composable
private fun FrostedAnalogRoundClock(
    snap: ClockSnapshot,
    sizeDp: Float,
    glassStyle: GlassStyle,
    clockOpacity: Float
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .liquidGlass(glassStyle, cornerOverride = (sizeDp / 2f).dp, alphaOverride = clockOpacity),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(22.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f

            val hourAngle = Math.toRadians(((snap.hour12 + snap.minute / 60f) * 30f - 90f).toDouble())
            drawLine(
                color = Color.White.copy(alpha = 0.78f),
                start = center,
                end = Offset(
                    center.x + (radius * 0.50f * cos(hourAngle)).toFloat(),
                    center.y + (radius * 0.50f * sin(hourAngle)).toFloat()
                ),
                strokeWidth = 12f,
                cap = StrokeCap.Round
            )

            val minAngle = Math.toRadians((snap.minute * 6f - 90f).toDouble())
            drawLine(
                color = Color.White,
                start = center,
                end = Offset(
                    center.x + (radius * 0.78f * cos(minAngle)).toFloat(),
                    center.y + (radius * 0.78f * sin(minAngle)).toFloat()
                ),
                strokeWidth = 5.5f,
                cap = StrokeCap.Round
            )

            val secAngle = Math.toRadians((snap.second * 6f - 90f).toDouble())
            drawLine(
                color = Color.White.copy(alpha = 0.65f),
                start = center,
                end = Offset(
                    center.x + (radius * 0.86f * cos(secAngle)).toFloat(),
                    center.y + (radius * 0.86f * sin(secAngle)).toFloat()
                ),
                strokeWidth = 2.2f,
                cap = StrokeCap.Round
            )

            drawCircle(color = Color.White, radius = 5.5f, center = center, style = Stroke(2f))
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 18.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.78f))
                .padding(horizontal = 9.dp, vertical = 3.dp)
        ) {
            Text(snap.dayNum, color = Color(0xFF222226), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}
