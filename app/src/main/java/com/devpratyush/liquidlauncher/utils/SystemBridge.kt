package com.devpratyush.liquidlauncher.utils

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import com.devpratyush.liquidlauncher.data.LauncherSettings
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.*

data class RamStats(
    val usedRamMb: Long,
    val totalRamMb: Long,
    val usedSwapMb: Long,
    val totalSwapMb: Long
)

object SystemBridge {
    fun readRamStats(): RamStats {
        var memTotalKb = 0L
        var memAvailKb = 0L
        var swapTotalKb = 0L
        var swapFreeKb = 0L
        runCatching {
            File("/proc/meminfo").forEachLine { line ->
                when {
                    line.startsWith("MemTotal:") -> memTotalKb = parseKb(line)
                    line.startsWith("MemAvailable:") -> memAvailKb = parseKb(line)
                    line.startsWith("SwapTotal:") -> swapTotalKb = parseKb(line)
                    line.startsWith("SwapFree:") -> swapFreeKb = parseKb(line)
                }
            }
        }
        val totalRam = (memTotalKb / 1024L).coerceAtLeast(1L)
        val usedRam = ((memTotalKb - memAvailKb).coerceAtLeast(0L) / 1024L)
        val totalSwap = (swapTotalKb / 1024L).coerceAtLeast(0L)
        val usedSwap = ((swapTotalKb - swapFreeKb).coerceAtLeast(0L) / 1024L)
        return RamStats(usedRam, totalRam, usedSwap, totalSwap)
    }

    private fun parseKb(line: String): Long {
        val parts = line.trim().split(Regex("\\s+"))
        return parts.getOrNull(1)?.toLongOrNull() ?: 0L
    }

    fun isBatterySaverOn(context: Context): Boolean = runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isPowerSaveMode
    }.getOrDefault(false)

    fun readBatteryStatus(context: Context): Pair<Int, Boolean> = runCatching {
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val intent = context.registerReceiver(null, filter) ?: return -1 to false
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        ((level * 100) / scale) to charging
    }.getOrDefault(-1 to false)

    fun readNextAlarmText(context: Context): String? = runCatching {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val next = am.nextAlarmClock ?: return null
        val fmt = SimpleDateFormat("EEE h:mm a", Locale.getDefault())
        fmt.format(Date(next.triggerTime))
    }.getOrNull()

    fun tryRootCommand(command: String): Boolean = runCatching {
        val proc = ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true)
            .start()
        val exitCode = proc.waitFor()
        exitCode == 0
    }.getOrDefault(false)

    fun forceStopAppViaRoot(packageName: String): Boolean {
        if (!Regex("^[a-zA-Z0-9_.]+$").matches(packageName)) return false
        return tryRootCommand("am force-stop $packageName")
    }

    fun lockScreenViaRoot(): Boolean {
        return tryRootCommand("input keyevent 26")
    }

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun openSystemSetting(context: Context, action: String) {
        val intent = Intent(action).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        runCatching { context.startActivity(intent) }
    }

    fun openCalendar(context: Context) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_CALENDAR)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val started = runCatching { context.startActivity(intent) }.isSuccess
        if (!started) {
            val viewIntent = Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(viewIntent) }
        }
    }

    fun openClockApp(context: Context) {
        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        runCatching { context.startActivity(intent) }
    }

    fun openPlayStoreSearch(context: Context, query: String) {
        val encoded = Uri.encode(query)
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$encoded&c=apps")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val ok = runCatching { context.startActivity(market) }.isSuccess
        if (!ok) {
            val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=$encoded&c=apps")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(web) }
        }
    }

    fun openContactsSearch(context: Context, query: String) {
        val intent = Intent(Intent.ACTION_SEARCH).apply {
            setDataAndType(ContactsContract.Contacts.CONTENT_URI, ContactsContract.Contacts.CONTENT_TYPE)
            putExtra("query", query)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val ok = runCatching { context.startActivity(intent) }.isSuccess
        if (!ok) {
            val view = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(view) }
        }
    }

    fun openWebQuery(context: Context, query: String) {
        val encoded = Uri.encode(query)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(intent) }
    }

    fun buildDebugReport(
        context: Context,
        settings: LauncherSettings,
        appCount: Int,
        folderCount: Int,
        customCategoryCount: Int,
        widgetCount: Int,
        backdropLabel: String,
        notifGranted: Boolean
    ): String {
        val ram = readRamStats()
        return buildString {
            appendLine("LiquidLauncher v6.0 Debug Report")
            appendLine("Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android SDK: ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
            appendLine("RAM: ${ram.usedRamMb} / ${ram.totalRamMb} MB | ZRAM: ${ram.usedSwapMb} / ${ram.totalSwapMb} MB")
            appendLine("Battery Saver: ${isBatterySaverOn(context)}")
            appendLine("AGSL Supported: ${Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU}")
            appendLine("Backdrop: $backdropLabel")
            appendLine("NotificationListener: $notifGranted")
            appendLine("Apps: $appCount | Hidden: ${settings.hiddenApps.size} | Folders: $folderCount | CustomCats: $customCategoryCount | Widgets: $widgetCount")
            appendLine("Grid: ${settings.gridColumns} cols | Drawer: ${settings.drawerColumns} cols | Pages: ${settings.homePageCount}")
            appendLine("DockStyle: ${settings.dockStyle} | IconShape: ${settings.iconShape} | Badges: ${settings.badgeStyle}")
            appendLine("GlassPreset: ${settings.activePreset} | ClockFace: ${settings.spatialClockFace}")
            appendLine("IconicPixelApplied: ${settings.iconicPixelApplied} | LayoutLock: ${settings.layoutLock}")
        }
    }
}
