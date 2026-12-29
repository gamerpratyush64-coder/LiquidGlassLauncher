package com.devpratyush.liquidlauncher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.xmlpull.v1.XmlPullParser

class IconPackManager(private val context: Context) {
    private val pm: PackageManager = context.packageManager
    private var packResources: Resources? = null
    private var packPackage: String? = null
    private val componentMap = HashMap<String, String>()

    private val cache = object : LruCache<String, ImageBitmap>(18 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = (value.width * value.height * 4) / 1024
    }

    fun getAvailableIconPacks(): List<IconPackInfo> {
        val intent = Intent("org.adw.launcher.THEMES").addCategory(Intent.CATEGORY_DEFAULT)
        return pm.queryIntentActivities(intent, 0)
            .map {
                IconPackInfo(
                    label = it.loadLabel(pm).toString(),
                    packageName = it.activityInfo.packageName
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun loadIconPack(packageName: String?) {
        cache.evictAll()
        componentMap.clear()
        packPackage = packageName
        packResources = null
        if (packageName.isNullOrBlank()) return

        runCatching {
            val res = pm.getResourcesForApplication(packageName)
            packResources = res
            val xmlId = res.getIdentifier("appfilter", "xml", packageName)
            if (xmlId != 0) parseAppFilter(res.getXml(xmlId))
        }
    }

    private fun parseAppFilter(parser: XmlPullParser) {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    val key = component.removePrefix("ComponentInfo{").removeSuffix("}")
                    componentMap[key] = drawable
                }
            }
            event = parser.next()
        }
    }

    fun getIcon(pkg: String, cls: String, fallback: Drawable, monochromeGlass: Boolean): ImageBitmap {
        val key = "$pkg/$cls/$monochromeGlass"
        cache.get(key)?.let { return it }

        val drawableName = componentMap["$pkg/$cls"]
        val themedDrawable = if (drawableName != null && packResources != null && packPackage != null) {
            val resId = packResources!!.getIdentifier(drawableName, "drawable", packPackage)
            if (resId != 0) runCatching { packResources!!.getDrawable(resId, null) }.getOrNull() else null
        } else null

        val rawBitmap: Bitmap = if (themedDrawable != null) {
            drawableToBitmap(themedDrawable, 144)
        } else if (monochromeGlass) {
            extractCleanWhiteGlyph(fallback, 144)
        } else {
            drawableToBitmap(fallback, 144)
        }
        val bmp = rawBitmap.asImageBitmap()

        cache.put(key, bmp)
        return bmp
    }

    private fun extractCleanWhiteGlyph(drawable: Drawable, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        if (drawable is AdaptiveIconDrawable) {
            // Prefer Android 13+ monochrome vector layer when provided by the app (true Pixel look)
            val monoLayer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                drawable.monochrome
            } else null

            val target = (monoLayer ?: drawable.foreground)?.mutate()
            if (target != null) {
                val inset = -(size * 0.16f).toInt()
                target.setBounds(inset, inset, size - inset, size - inset)
                if (monoLayer != null) {
                    target.colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
                    target.draw(canvas)
                    return out
                } else {
                    val temp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                    val tempCanvas = Canvas(temp)
                    target.draw(tempCanvas)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        colorFilter = ColorMatrixColorFilter(createSoftWhiteMatrix())
                    }
                    canvas.drawBitmap(temp, 0f, 0f, paint)
                    temp.recycle()
                    return out
                }
            }
        }

        // Fallback: crisp high-key monochrome icon
        val temp = drawableToBitmap(drawable, size)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(createSoftWhiteMatrix())
        }
        canvas.drawBitmap(temp, 0f, 0f, paint)
        temp.recycle()
        return out
    }

    private fun createSoftWhiteMatrix(): ColorMatrix {
        val sat = ColorMatrix().apply { setSaturation(0f) }
        val lift = ColorMatrix(
            floatArrayOf(
                1.15f, 0f, 0f, 0f, 65f,
                0f, 1.15f, 0f, 0f, 65f,
                0f, 0f, 1.15f, 0f, 65f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        sat.postConcat(lift)
        return sat
    }

    private fun drawableToBitmap(drawable: Drawable, size: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bitmap
    }
}
