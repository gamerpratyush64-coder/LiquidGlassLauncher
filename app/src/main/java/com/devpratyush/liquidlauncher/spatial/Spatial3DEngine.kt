package com.devpratyush.liquidlauncher.spatial

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

class Spatial3DController(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _tilt = MutableStateFlow(Offset.Zero)
    val tilt: StateFlow<Offset> = _tilt.asStateFlow()

    private val rotationMatrix = FloatArray(9)
    private val orientation = FloatArray(3)
    private var basePitch: Float? = null
    private var baseRoll: Float? = null
    private var smoothX = 0f
    private var smoothY = 0f
    private var registered = false

    fun start() {
        if (registered || rotationSensor == null) return
        basePitch = null
        baseRoll = null
        sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        registered = true
    }

    fun stop() {
        if (!registered) return
        sensorManager.unregisterListener(this)
        registered = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val rawX: Float
        val rawY: Float
        if (event.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            SensorManager.getOrientation(rotationMatrix, orientation)
            val pitch = orientation[1]
            val roll = orientation[2]
            if (basePitch == null) basePitch = pitch
            if (baseRoll == null) baseRoll = roll
            rawX = ((roll - (baseRoll ?: 0f)) * 2.4f).coerceIn(-1f, 1f)
            rawY = ((pitch - (basePitch ?: 0f)) * 2.4f).coerceIn(-1f, 1f)
        } else {
            rawX = (-event.values[0] / 5.5f).coerceIn(-1f, 1f)
            rawY = ((event.values[1] - 4.5f) / 5.5f).coerceIn(-1f, 1f)
        }
        smoothX += (rawX - smoothX) * 0.14f
        smoothY += (rawY - smoothY) * 0.14f
        _tilt.value = Offset(smoothX, smoothY)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

class Spatial3DStorage(private val context: Context) {
    private val bgFile get() = File(context.filesDir, "spatial_bg.jpg")
    private val fgFile get() = File(context.filesDir, "spatial_fg.png")

    fun hasBackground(): Boolean = bgFile.exists() && bgFile.length() > 0L
    fun hasForeground(): Boolean = fgFile.exists() && fgFile.length() > 0L

    fun saveBackgroundResult(uri: Uri): Result<Unit> =
        saveDownscaled(uri, bgFile, Bitmap.CompressFormat.JPEG, 90, forceSoftware = true)

    fun saveForegroundResult(uri: Uri): Result<Unit> =
        saveDownscaled(uri, fgFile, Bitmap.CompressFormat.PNG, 100, forceSoftware = true)

    fun clearAll() {
        if (bgFile.exists()) bgFile.delete()
        if (fgFile.exists()) fgFile.delete()
    }

    fun loadBackgroundBitmap(): Bitmap? = loadSoftwareBitmap(bgFile)
    fun loadBackground(): ImageBitmap? = loadSoftwareBitmap(bgFile)?.asImageBitmap()
    fun loadForeground(): ImageBitmap? = loadSoftwareBitmap(fgFile)?.asImageBitmap()

    private fun loadSoftwareBitmap(file: File): Bitmap? {
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    private fun saveDownscaled(
        uri: Uri,
        dest: File,
        format: Bitmap.CompressFormat,
        quality: Int,
        forceSoftware: Boolean
    ): Result<Unit> {
        val tempFile = File(context.filesDir, "${dest.name}.tmp")
        return runCatching {
            var decoded: Bitmap? = null

            // Primary path: ImageDecoder (API 29+ minSdk) handles EXIF rotation, HEIF, AVIF, WebP, PNG alpha, and forces software ARGB
            runCatching {
                val src = ImageDecoder.createSource(context.contentResolver, uri)
                decoded = ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    if (forceSoftware) {
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                    val srcW = info.size.width.coerceAtLeast(1)
                    val srcH = info.size.height.coerceAtLeast(1)
                    val scaleW = 1200f / srcW.toFloat()
                    val scaleH = 2400f / srcH.toFloat()
                    val scale = minOf(1f, max(scaleW, scaleH)).let {
                        if (srcW * it > 1440f || srcH * it > 2560f) {
                            minOf(1440f / srcW.toFloat(), 2560f / srcH.toFloat())
                        } else it
                    }
                    val targetW = (srcW * scale).toInt().coerceAtLeast(1)
                    val targetH = (srcH * scale).toInt().coerceAtLeast(1)
                    decoder.setTargetSize(targetW, targetH)
                }
            }

            // Fallback path: Read bytes once (handles picky custom ROM document providers) and decode via BitmapFactory
            if (decoded == null) {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Unable to read image stream from picker")
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 1440 || bounds.outHeight / sample > 2560) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    ?: error("Unsupported image format")
            }

            val bmp = decoded!!
            val safeBmp = if (bmp.config != Bitmap.Config.ARGB_8888) {
                val copied = bmp.copy(Bitmap.Config.ARGB_8888, false)
                bmp.recycle()
                copied ?: error("Failed to convert image to ARGB_8888")
            } else bmp

            FileOutputStream(tempFile).use { out ->
                if (!safeBmp.compress(format, quality, out)) {
                    error("Failed to compress wallpaper image")
                }
                out.flush()
            }
            safeBmp.recycle()

            if (dest.exists()) dest.delete()
            if (!tempFile.renameTo(dest)) {
                tempFile.copyTo(dest, overwrite = true)
                tempFile.delete()
            }
        }.onFailure {
            if (tempFile.exists()) tempFile.delete()
        }
    }
}
