package com.devpratyush.liquidlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devpratyush.liquidlauncher.data.GlassStyle
import com.devpratyush.liquidlauncher.data.LauncherSettings
import com.devpratyush.liquidlauncher.glass.realTimeGlassIconTile
import com.devpratyush.liquidlauncher.glass.realTimeLiquidGlass

fun Modifier.liquidGlass(
    style: GlassStyle,
    cornerOverride: Dp? = null,
    alphaOverride: Float? = null,
    frostOverride: Float? = null,
    cardAlpha: Float = 0.98f
): Modifier = this.realTimeLiquidGlass(
    style = style,
    cornerOverride = cornerOverride,
    alphaOverride = alphaOverride,
    frostOverride = frostOverride,
    cardAlpha = cardAlpha
)

/**
 * High-legibility frosted glass card surface specifically for modal popups sitting
 * above live Compose icons/text (App Page options, Sort menu, Icon Context Menu, Blank Space Menu).
 * Prevents underlying Compose UI icons from bleeding through popup text.
 */
fun Modifier.popupGlassSurface(
    cornerRadius: Dp = 26.dp,
    fillAlpha: Float = 0.88f,
    borderAlpha: Float = 0.30f
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF282B34).copy(alpha = fillAlpha),
                    Color(0xFF171920).copy(alpha = (fillAlpha + 0.05f).coerceAtMost(0.96f)),
                    Color(0xFF111318).copy(alpha = (fillAlpha + 0.07f).coerceAtMost(0.97f))
                )
            ),
            shape = shape
        )
        .border(
            width = 0.8.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = borderAlpha + 0.14f),
                    Color.White.copy(alpha = borderAlpha * 0.40f),
                    Color.White.copy(alpha = borderAlpha * 0.65f)
                )
            ),
            shape = shape
        )
}

fun Modifier.glassIconTile(settings: LauncherSettings): Modifier =
    this.realTimeGlassIconTile(settings)
