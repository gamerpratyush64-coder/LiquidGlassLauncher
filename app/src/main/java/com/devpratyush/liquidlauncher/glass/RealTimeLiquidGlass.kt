package com.devpratyush.liquidlauncher.glass

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devpratyush.liquidlauncher.data.GlassStyle
import com.devpratyush.liquidlauncher.data.IconShapePreset
import com.devpratyush.liquidlauncher.data.LauncherSettings
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

@Immutable
data class LiquidGlassBackdrop(
    val sharpBitmap: Bitmap? = null,
    val blurBitmap: Bitmap? = null,
    val sharpShader: BitmapShader? = null,
    val blurShader: BitmapShader? = null,
    val version: Int = 0,
    val sourceLabel: String = "System (live)",
    val isReadable: Boolean = false
)

class GlassLiveState {
    var screenW: Float = 1080f
    var screenH: Float = 2340f
    var parallaxX: Float = 0f
    var parallaxY: Float = 0f
    var zoomScale: Float = 1.0f
    var lightX: Float = -0.58f
    var lightY: Float = -0.81f
    var tick by mutableIntStateOf(0)
}

val LocalGlassBackdrop = compositionLocalOf { LiquidGlassBackdrop() }
val LocalGlassLiveState = compositionLocalOf { GlassLiveState() }
val LocalBatterySaverSolid = compositionLocalOf { false }

private class NodeBoundsHolder {
    var originX: Float = 0f
    var originY: Float = 0f
}

/**
 * True iOS 26 / ColorOS 16 inspired AGSL Liquid Glass Fragment Shader (Android 13+ / API 33+):
 * - Rounded-rectangle SDF with smooth anti-aliased continuous corners
 * - Curved meniscus bezel slope profile for genuine droplet lensing
 * - Snell-style optical UV refraction pulling background edges inward
 * - Real RGB chromatic dispersion (subtle cyan/amber prism fringing along bezel)
 * - Dual-texture sampling: creamy frosted 1/4-res blur interior + razor-sharp refracted rim
 * - Live gyroscope-driven Fresnel specular catchlights + opposite rim bounce
 */
private const val LIQUID_GLASS_AGSL = """
uniform shader uBgSharp;
uniform shader uBgBlur;
uniform float2 uSize;
uniform float2 uOrigin;
uniform float2 uTexOffset;
uniform float uTexScale;
uniform float uBlurRatioX;
uniform float uBlurRatioY;
uniform float2 uBgSize;
uniform float2 uBlurSize;
uniform float2 uLightDir;
uniform float uCornerRadius;
uniform float uBezelWidth;
uniform float uRefraction;
uniform float uDispersion;
uniform float uFrost;
uniform float uTintAlpha;
uniform float3 uTintColor;
uniform float uRimSpecular;
uniform float uDarken;
uniform float uHasBg;
uniform float uPopupAlpha;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 screenToSharp(float2 sp) {
    float2 bp = (sp - uTexOffset) / max(uTexScale, 0.0001);
    return clamp(bp, float2(1.0), max(uBgSize - float2(2.0), float2(2.0)));
}

float2 sharpToBlur(float2 bp) {
    return clamp(bp * float2(uBlurRatioX, uBlurRatioY), float2(1.0), max(uBlurSize - float2(2.0), float2(2.0)));
}

half4 sampleGlass(float2 sp, float frostAmount, float dispersionPx, float2 normal) {
    float2 spR = sp - normal * dispersionPx;
    float2 spG = sp;
    float2 spB = sp + normal * dispersionPx;

    float2 bpR = screenToSharp(spR);
    float2 bpG = screenToSharp(spG);
    float2 bpB = screenToSharp(spB);

    float3 sharpCol = float3(
        float(uBgSharp.eval(bpR).r),
        float(uBgSharp.eval(bpG).g),
        float(uBgSharp.eval(bpB).b)
    );

    float2 blR = sharpToBlur(bpR);
    float2 blG = sharpToBlur(bpG);
    float2 blB = sharpToBlur(bpB);

    float2 maxBlur = max(uBlurSize - float2(2.0), float2(2.0));
    float2 o = float2(1.8, 0.0);
    float2 o2 = float2(0.0, 1.8);
    float3 blurG = (
        float3(uBgBlur.eval(blG).rgb) * 0.44 +
        float3(uBgBlur.eval(clamp(blG + o, float2(1.0), maxBlur)).rgb) * 0.14 +
        float3(uBgBlur.eval(clamp(blG - o, float2(1.0), maxBlur)).rgb) * 0.14 +
        float3(uBgBlur.eval(clamp(blG + o2, float2(1.0), maxBlur)).rgb) * 0.14 +
        float3(uBgBlur.eval(clamp(blG - o2, float2(1.0), maxBlur)).rgb) * 0.14
    );

    float3 blurCol = float3(
        mix(blurG.r, float(uBgBlur.eval(blR).r), 0.55),
        blurG.g,
        mix(blurG.b, float(uBgBlur.eval(blB).b), 0.55)
    );

    return half4(half3(mix(sharpCol, blurCol, frostAmount)), half(1.0));
}

half4 main(float2 fragCoord) {
    float2 halfSize = uSize * 0.5;
    float r = min(uCornerRadius, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - halfSize;

    float d = sdRoundBox(p, halfSize, r);
    float aa = 1.0 - smoothstep(-0.8, 1.1, d);
    if (aa <= 0.002) {
        return half4(0.0);
    }

    float dx = sdRoundBox(p + float2(1.2, 0.0), halfSize, r) - sdRoundBox(p - float2(1.2, 0.0), halfSize, r);
    float dy = sdRoundBox(p + float2(0.0, 1.2), halfSize, r) - sdRoundBox(p - float2(0.0, 1.2), halfSize, r);
    float2 grad = float2(dx, dy);
    float2 n = grad / max(length(grad), 0.0001);

    float edgeDist = max(-d, 0.0);
    float bezel = max(uBezelWidth, 6.0);
    float t = clamp(edgeDist / bezel, 0.0, 1.0);
    float rim = 1.0 - t;
    float lensSlope = rim * rim * sqrt(max(1.0 - t * t * 0.72, 0.0));

    float edgeLine = exp(-edgeDist * 0.72);
    float outerLip = smoothstep(2.4, 0.0, edgeDist);
    float lightAlign = max(dot(n, uLightDir), 0.0);
    float oppAlign = max(dot(n, -uLightDir), 0.0);
    float sheen = pow(lightAlign, 1.8) * 0.90 + pow(oppAlign, 2.2) * 0.52;
    float specular = (edgeLine * (0.20 + sheen * 0.85) + outerLip * 0.30) * uRimSpecular;

    float topGrad = clamp(1.0 - (fragCoord.y / max(uSize.y, 1.0)), 0.0, 1.0);
    float innerGlow = pow(topGrad, 2.8) * 0.075 * uRimSpecular;

    float prismMix = clamp(dot(n, float2(0.65, 0.76)) * 0.5 + 0.5, 0.0, 1.0);
    float3 prismCol = mix(float3(0.58, 0.88, 1.0), float3(1.0, 0.78, 0.62), prismMix);
    float prismEdge = pow(rim, 2.6) * uDispersion * 0.24 * uRimSpecular;

    if (uHasBg > 0.5) {
        float2 normP = p / max(halfSize, float2(1.0));
        float bodyMag = 1.0 - clamp(length(normP), 0.0, 1.0);
        float2 refractShift = (-n * lensSlope * (uRefraction * 44.0)) - (normP * bodyMag * uRefraction * 7.5);
        float dispPx = lensSlope * uDispersion * 13.0;

        float localFrost = clamp(uFrost * (0.22 + 0.78 * smoothstep(0.0, 0.62, t)), 0.0, 1.0);

        float2 screenPos = uOrigin + fragCoord;
        float3 glassCol = sampleGlass(screenPos + refractShift, localFrost, dispPx, n).rgb;

        glassCol = glassCol * (1.0 - uDarken * 0.55);
        glassCol = mix(glassCol, uTintColor, clamp(uTintAlpha * 0.58, 0.0, 0.55));

        glassCol -= float3(pow(rim, 4.0) * 0.06 * (1.0 - lightAlign));
        glassCol += prismCol * prismEdge;
        glassCol += float3(innerGlow);
        glassCol += float3(1.0, 1.0, 1.0) * (specular * 0.62);

        float outAlpha = aa * clamp(uPopupAlpha, 0.0, 1.0);
        return half4(half3(clamp(glassCol, 0.0, 1.0) * outAlpha), half(outAlpha));
    } else {
        float fillAlpha = clamp(uTintAlpha * 0.85 + uDarken * 0.55 + innerGlow, 0.14, 0.62);
        float3 col = mix(uTintColor, float3(0.10, 0.12, 0.16), 0.68);
        col += prismCol * (prismEdge * 1.4);
        col += float3(1.0) * (specular * 0.68 + innerGlow);
        float outAlpha = aa * clamp(fillAlpha + specular * 0.35 + prismEdge * 0.45, 0.0, 0.90);
        return half4(half3(clamp(col, 0.0, 1.0) * outAlpha), half(outAlpha));
    }
}
"""

fun Modifier.realTimeLiquidGlass(
    style: GlassStyle,
    cornerOverride: Dp? = null,
    alphaOverride: Float? = null,
    frostOverride: Float? = null,
    cardAlpha: Float = 0.98f
): Modifier = composed {
    val backdrop = LocalGlassBackdrop.current
    val live = LocalGlassLiveState.current
    val batterySolid = LocalBatterySaverSolid.current
    val bounds = remember { NodeBoundsHolder() }

    val shaderState = remember(backdrop.version) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val rt = RuntimeShader(LIQUID_GLASS_AGSL)
                if (backdrop.sharpShader != null && backdrop.blurShader != null) {
                    rt.setInputShader("uBgSharp", backdrop.sharpShader)
                    rt.setInputShader("uBgBlur", backdrop.blurShader)
                } else {
                    val dummy = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
                    val ds = BitmapShader(dummy, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                    rt.setInputShader("uBgSharp", ds)
                    rt.setInputShader("uBgBlur", ds)
                }
                rt
            }.getOrNull()
        } else null
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }

    this
        .onGloballyPositioned { coords ->
            val p = coords.positionInRoot()
            bounds.originX = p.x
            bounds.originY = p.y
        }
        .drawBehind {
            // Read live.tick so gyro tilt & Spatial 3D parallax redraw the optical shader live at 60fps
            if (live.tick < 0) return@drawBehind
            val w = size.width
            val h = size.height
            if (w <= 2f || h <= 2f) return@drawBehind

            val radiusPx = (cornerOverride?.toPx() ?: (style.cornerRadius * density))
                .coerceAtMost(min(w, h) * 0.5f)
            val bezelPx = (min(w, h) * 0.30f).coerceIn(14f * density, 38f * density)

            val tintC = Color(style.tintColorLong)
            val effectiveAlpha = (alphaOverride ?: style.transparency).coerceIn(0.03f, 0.72f)
            val effectiveFrost = (frostOverride ?: style.blurIntensity).coerceIn(0.0f, 1.0f)

            if (batterySolid) {
                paint.shader = null
                paint.color = android.graphics.Color.argb(215, 24, 26, 32)
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRoundRect(0f, 0f, w, h, radiusPx, radiusPx, paint)
                }
                val bPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    setStyle(Paint.Style.STROKE)
                    strokeWidth = max(1f, style.borderThickness * density)
                    color = android.graphics.Color.argb(56, 255, 255, 255)
                }
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRoundRect(0f, 0f, w, h, radiusPx, radiusPx, bPaint)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shaderState != null) {
                val sharp = backdrop.sharpBitmap
                val blur = backdrop.blurBitmap
                val hasBg = sharp != null && blur != null

                shaderState.setFloatUniform("uSize", w, h)
                shaderState.setFloatUniform("uOrigin", bounds.originX, bounds.originY)
                shaderState.setFloatUniform("uCornerRadius", radiusPx)
                shaderState.setFloatUniform("uBezelWidth", bezelPx)
                shaderState.setFloatUniform("uRefraction", style.refractionStrength.coerceIn(0f, 1f))
                shaderState.setFloatUniform("uDispersion", style.dispersionStrength.coerceIn(0f, 1f))
                shaderState.setFloatUniform("uFrost", effectiveFrost)
                shaderState.setFloatUniform("uTintAlpha", effectiveAlpha)
                shaderState.setFloatUniform("uTintColor", tintC.red, tintC.green, tintC.blue)
                shaderState.setFloatUniform("uRimSpecular", style.highlightStrength.coerceIn(0f, 1f))
                shaderState.setFloatUniform("uDarken", style.backgroundDimming.coerceIn(0f, 0.6f))
                shaderState.setFloatUniform("uLightDir", live.lightX, live.lightY)
                shaderState.setFloatUniform("uPopupAlpha", cardAlpha.coerceIn(0.1f, 1f))

                if (hasBg) {
                    val texW = sharp!!.width.toFloat()
                    val texH = sharp.height.toFloat()
                    val blurW = blur!!.width.toFloat()
                    val blurH = blur.height.toFloat()
                    val screenW = live.screenW.coerceAtLeast(1f)
                    val screenH = live.screenH.coerceAtLeast(1f)

                    val scale = max(screenW / texW, screenH / texH) * live.zoomScale
                    val drawnW = texW * scale
                    val drawnH = texH * scale
                    val offX = (screenW - drawnW) * 0.5f + live.parallaxX
                    val offY = (screenH - drawnH) * 0.5f + live.parallaxY

                    shaderState.setFloatUniform("uTexOffset", offX, offY)
                    shaderState.setFloatUniform("uTexScale", scale)
                    shaderState.setFloatUniform("uBgSize", texW, texH)
                    shaderState.setFloatUniform("uBlurSize", blurW, blurH)
                    shaderState.setFloatUniform("uBlurRatioX", blurW / texW)
                    shaderState.setFloatUniform("uBlurRatioY", blurH / texH)
                    shaderState.setFloatUniform("uHasBg", 1f)
                } else {
                    shaderState.setFloatUniform("uTexOffset", 0f, 0f)
                    shaderState.setFloatUniform("uTexScale", 1f)
                    shaderState.setFloatUniform("uBgSize", 2f, 2f)
                    shaderState.setFloatUniform("uBlurSize", 2f, 2f)
                    shaderState.setFloatUniform("uBlurRatioX", 1f)
                    shaderState.setFloatUniform("uBlurRatioY", 1f)
                    shaderState.setFloatUniform("uHasBg", 0f)
                }

                paint.shader = shaderState
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRoundRect(0f, 0f, w, h, radiusPx, radiusPx, paint)
                }
            } else {
                paint.shader = null
                paint.color = android.graphics.Color.argb(
                    (effectiveAlpha * 255).toInt().coerceIn(32, 165),
                    (tintC.red * 255).toInt(),
                    (tintC.green * 255).toInt(),
                    (tintC.blue * 255).toInt()
                )
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRoundRect(0f, 0f, w, h, radiusPx, radiusPx, paint)
                }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    setStyle(Paint.Style.STROKE)
                    strokeWidth = max(1f, style.borderThickness * density)
                    color = android.graphics.Color.argb((style.borderOpacity * 220).toInt().coerceIn(28, 180), 255, 255, 255)
                }
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRoundRect(0f, 0f, w, h, radiusPx, radiusPx, borderPaint)
                }
            }
        }
}

fun Modifier.realTimeGlassIconTile(settings: LauncherSettings, cornerOverrideDp: Dp? = null): Modifier =
    this.realTimeLiquidGlass(
        style = settings.glassStyle.copy(
            transparency = settings.iconGlassOpacity.coerceIn(0.10f, 0.72f),
            refractionStrength = (settings.glassStyle.refractionStrength * 0.85f).coerceIn(0.25f, 1f),
            dispersionStrength = (settings.glassStyle.dispersionStrength * 0.75f).coerceIn(0.15f, 1f),
            blurIntensity = 0.65f,
            borderThickness = settings.iconBorderThickness,
            backgroundDimming = 0.18f
        ),
        cornerOverride = cornerOverrideDp ?: when (settings.iconShape) {
            IconShapePreset.CIRCLE -> (settings.iconSizeDp * 0.5f).dp
            IconShapePreset.ROUNDED_SQUARE -> 12.dp
            IconShapePreset.TEARDROP -> (settings.iconSizeDp * 0.45f).dp
            IconShapePreset.SQUIRCLE -> settings.iconCornerRadiusDp.dp
        },
        alphaOverride = settings.iconGlassOpacity
    )

object LiquidGlassBackdropLoader {
    fun load(context: Context, customBg: Bitmap?, version: Int): LiquidGlassBackdrop {
        var sourceLabel = "Custom wallpaper"
        val raw: Bitmap? = if (customBg != null) {
            customBg
        } else {
            sourceLabel = "System wallpaper"
            tryReadSystemWallpaper(context)
        }

        if (raw == null) {
            return LiquidGlassBackdrop(
                version = version,
                sourceLabel = "Pick wallpaper image",
                isReadable = false
            )
        }

        val safeRaw = if (raw.config != Bitmap.Config.ARGB_8888 || raw.isRecycled) {
            runCatching { raw.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
        } else raw
        if (safeRaw == null) {
            return LiquidGlassBackdrop(
                version = version,
                sourceLabel = "Pick wallpaper image",
                isReadable = false
            )
        }
        val sharp = scaleDown(safeRaw, 720)
        val small = scaleDown(sharp, 160)
        val blurred = fastStackBlur(small, 9)
        if (small !== sharp && small !== blurred) {
            small.recycle()
        }

        val sharpShader = BitmapShader(sharp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val blurShader = BitmapShader(blurred, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        return LiquidGlassBackdrop(
            sharpBitmap = sharp,
            blurBitmap = blurred,
            sharpShader = sharpShader,
            blurShader = blurShader,
            version = version,
            sourceLabel = sourceLabel,
            isReadable = true
        )
    }

    private fun tryReadSystemWallpaper(context: Context): Bitmap? = runCatching {
        val wm = WallpaperManager.getInstance(context)
        val d: Drawable = wm.drawable ?: wm.peekDrawable() ?: return null
        if (d is BitmapDrawable && d.bitmap != null && !d.bitmap.isRecycled) {
            d.bitmap
        } else {
            val w = d.intrinsicWidth.coerceIn(360, 1080)
            val h = d.intrinsicHeight.coerceIn(640, 2400)
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            d.setBounds(0, 0, w, h)
            d.draw(c)
            b
        }
    }.getOrNull()

    private fun scaleDown(src: Bitmap, maxWidth: Int): Bitmap {
        if (src.width <= maxWidth) return src
        val ratio = maxWidth.toFloat() / src.width.toFloat()
        val targetH = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, maxWidth, targetH, true)
    }

    private fun fastStackBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val r = radius.coerceIn(2, 18)

        repeat(3) {
            for (y in 0 until h) {
                var rSum = 0; var gSum = 0; var bSum = 0
                val rowOff = y * w
                for (dx in -r..r) {
                    val x = dx.coerceIn(0, w - 1)
                    val c = pix[rowOff + x]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                }
                val div = r * 2 + 1
                for (x in 0 until w) {
                    out[rowOff + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                    val addX = (x + r + 1).coerceIn(0, w - 1)
                    val remX = (x - r).coerceIn(0, w - 1)
                    val addC = pix[rowOff + addX]
                    val remC = pix[rowOff + remX]
                    rSum += ((addC shr 16) and 0xFF) - ((remC shr 16) and 0xFF)
                    gSum += ((addC shr 8) and 0xFF) - ((remC shr 8) and 0xFF)
                    bSum += (addC and 0xFF) - (remC and 0xFF)
                }
            }
            for (x in 0 until w) {
                var rSum = 0; var gSum = 0; var bSum = 0
                for (dy in -r..r) {
                    val y = dy.coerceIn(0, h - 1)
                    val c = out[y * w + x]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                }
                val div = r * 2 + 1
                for (y in 0 until h) {
                    pix[y * w + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                    val addY = (y + r + 1).coerceIn(0, h - 1)
                    val remY = (y - r).coerceIn(0, h - 1)
                    val addC = out[addY * w + x]
                    val remC = out[remY * w + x]
                    rSum += ((addC shr 16) and 0xFF) - ((remC shr 16) and 0xFF)
                    gSum += ((addC shr 8) and 0xFF) - ((remC shr 8) and 0xFF)
                    bSum += (addC and 0xFF) - (remC and 0xFF)
                }
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }
}

object PresetWallpaperGenerator {
    enum class Preset(val title: String, val c1: Int, val c2: Int, val c3: Int, val glow: Int) {
        DEEP_DUNE("Sunset Dune", 0xFF1A2232.toInt(), 0xFF7D4A3A.toInt(), 0xFF151214.toInt(), 0xFFE58C5A.toInt()),
        OBSIDIAN_TEAL("Ocean Ridge", 0xFF0E1B1E.toInt(), 0xFF1F3C40.toInt(), 0xFF0A0E10.toInt(), 0xFF4C8E8A.toInt()),
        SILVER_WAVE("Liquid Silk", 0xFF48556F.toInt(), 0xFF8C9AB5.toInt(), 0xFF283042.toInt(), 0xFFD9E3F5.toInt()),
        STARRY_NIGHT("Stellar Night", 0xFF0C0A16.toInt(), 0xFF241A2C.toInt(), 0xFF07070A.toInt(), 0xFF9E7B64.toInt())
    }

    fun renderThumbnail(preset: Preset, w: Int = 180, h: Int = 360): ImageBitmap {
        return renderBitmap(preset, w, h).asImageBitmap()
    }

    fun savePresetToSpatialBg(context: Context, preset: Preset): Boolean = runCatching {
        val bmp = renderBitmap(preset, 720, 1600)
        val out = File(context.filesDir, "spatial_bg.jpg")
        FileOutputStream(out).use { fos ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        bmp.recycle()
        true
    }.getOrDefault(false)

    private fun renderBitmap(preset: Preset, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(preset.c1, preset.c2, preset.c3),
            floatArrayOf(0f, 0.56f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

        paint.shader = RadialGradient(
            w * 0.52f, h * 0.54f, w * 0.65f,
            intArrayOf(preset.glow, 0x00000000),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(w * 0.52f, h * 0.54f, w * 0.65f, paint)

        paint.shader = LinearGradient(
            0f, h * 0.36f, w.toFloat(), h * 0.72f,
            intArrayOf(0x00FFFFFF, 0x38FFFFFF, 0x00FFFFFF),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.save()
        canvas.rotate(-14f, w * 0.5f, h * 0.5f)
        canvas.drawRoundRect(-w * 0.2f, h * 0.44f, w * 1.2f, h * 0.53f, h * 0.04f, h * 0.04f, paint)
        canvas.restore()
        return bmp
    }
}
