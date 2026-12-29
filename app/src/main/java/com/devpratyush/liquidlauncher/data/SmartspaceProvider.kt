package com.devpratyush.liquidlauncher.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*

data class CalendarEventSummary(
    val title: String,
    val timeLabel: String
)

data class WeatherSummary(
    val tempC: Int,
    val condition: String,
    val isCached: Boolean = false
)

object SmartspaceProvider {
    private const val PREFS_NAME = "smartspace_cache"
    private const val KEY_TEMP = "temp_c"
    private const val KEY_COND = "cond"
    private const val KEY_TS = "ts"

    fun hasCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun queryNextCalendarEvent(context: Context): CalendarEventSummary? {
        if (!hasCalendarPermission(context)) return null
        return runCatching {
            val now = System.currentTimeMillis()
            val endWindow = now + 7L * 24L * 60L * 60L * 1000L
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
                .appendPath(now.toString())
                .appendPath(endWindow.toString())
                .build()
            val projection = arrayOf(
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN
            )
            val cursor = context.contentResolver.query(
                uri,
                projection,
                "${CalendarContract.Instances.BEGIN} >= ?",
                arrayOf(now.toString()),
                "${CalendarContract.Instances.BEGIN} ASC LIMIT 1"
            ) ?: return null

            cursor.use {
                if (!it.moveToFirst()) return null
                val title = it.getString(0)?.takeIf { t -> t.isNotBlank() } ?: "Event"
                val begin = it.getLong(1)
                val fmt = SimpleDateFormat("EEE h:mm a", Locale.getDefault())
                CalendarEventSummary(title = title, timeLabel = fmt.format(Date(begin)))
            }
        }.getOrNull()
    }

    fun getCachedWeather(context: Context): WeatherSummary? {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!sp.contains(KEY_TEMP)) return null
        return WeatherSummary(
            tempC = sp.getInt(KEY_TEMP, 25),
            condition = sp.getString(KEY_COND, "Clear") ?: "Clear",
            isCached = true
        )
    }

    fun fetchWeather(context: Context): WeatherSummary? {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastTs = sp.getLong(KEY_TS, 0L)
        val cached = getCachedWeather(context)
        if (cached != null && System.currentTimeMillis() - lastTs < 20L * 60L * 1000L) {
            return cached
        }

        val loc = getLastKnownLocation(context)
        val lat = loc?.latitude ?: 16.8524
        val lon = loc?.longitude ?: 74.5815

        return runCatching {
            val endpoint = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
            }
            conn.inputStream.bufferedReader().use { reader ->
                val raw = reader.readText()
                val json = JSONObject(raw)
                val current = json.optJSONObject("current") ?: return@runCatching cached
                val temp = kotlin.math.round(current.optDouble("temperature_2m", 25.0)).toInt()
                val code = current.optInt("weather_code", 0)
                val cond = weatherCodeToLabel(code)
                sp.edit()
                    .putInt(KEY_TEMP, temp)
                    .putString(KEY_COND, cond)
                    .putLong(KEY_TS, System.currentTimeMillis())
                    .apply()
                WeatherSummary(tempC = temp, condition = cond, isCached = false)
            }
        }.getOrElse { cached }
    }

    private fun getLastKnownLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = lm.getProviders(true)
            var best: Location? = null
            for (p in providers) {
                val l = lm.getLastKnownLocation(p) ?: continue
                if (best == null || l.time > best.time) best = l
            }
            best
        }.getOrNull()
    }

    private fun weatherCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55, 61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Clear"
    }
}
