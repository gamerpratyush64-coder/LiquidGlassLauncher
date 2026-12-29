package com.devpratyush.liquidlauncher.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devpratyush.liquidlauncher.utils.RamStats
import com.devpratyush.liquidlauncher.utils.SystemBridge
import kotlinx.coroutines.delay

data class QuickSettingEntry(
    val title: String,
    val keywords: List<String>,
    val icon: ImageVector,
    val action: String
)

val QUICK_SETTINGS_ITEMS: List<QuickSettingEntry> = listOf(
    QuickSettingEntry("Wi-Fi", listOf("wifi", "internet", "network"), Icons.Rounded.Wifi, Settings.ACTION_WIFI_SETTINGS),
    QuickSettingEntry("Bluetooth", listOf("bt", "buds", "audio", "headset"), Icons.Rounded.Bluetooth, Settings.ACTION_BLUETOOTH_SETTINGS),
    QuickSettingEntry("Display", listOf("brightness", "screen", "dark"), Icons.Rounded.Brightness6, Settings.ACTION_DISPLAY_SETTINGS),
    QuickSettingEntry("Sound", listOf("volume", "ringtone", "audio"), Icons.Rounded.VolumeUp, Settings.ACTION_SOUND_SETTINGS),
    QuickSettingEntry("Battery", listOf("power", "saver", "charge"), Icons.Rounded.BatteryChargingFull, Settings.ACTION_BATTERY_SAVER_SETTINGS),
    QuickSettingEntry("Apps", listOf("manage", "uninstall", "permissions"), Icons.Rounded.Apps, Settings.ACTION_APPLICATION_SETTINGS),
    QuickSettingEntry("Storage", listOf("space", "memory", "files"), Icons.Rounded.Storage, Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
    QuickSettingEntry("About phone", listOf("device", "android", "build"), Icons.Rounded.PhoneAndroid, Settings.ACTION_DEVICE_INFO_SETTINGS)
)

@Composable
fun UniversalSearchBarRow(
    query: String,
    context: Context,
    onDismissDrawer: () -> Unit
) {
    val q = query.trim().lowercase()
    val matchingSettings = remember(q) {
        if (q.length < 2) emptyList()
        else QUICK_SETTINGS_ITEMS.filter {
            it.title.lowercase().contains(q) || it.keywords.any { k -> k.contains(q) }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        matchingSettings.forEach { qs ->
            SearchChip(qs.icon, qs.title) {
                onDismissDrawer()
                SystemBridge.openSystemSetting(context, qs.action)
            }
        }
        SearchChip(Icons.Rounded.Search, "Web: $query") {
            onDismissDrawer()
            SystemBridge.openWebQuery(context, query)
        }
        SearchChip(Icons.Rounded.Shop, "Play Store") {
            onDismissDrawer()
            SystemBridge.openPlayStoreSearch(context, query)
        }
        SearchChip(Icons.Rounded.Contacts, "Contacts") {
            onDismissDrawer()
            SystemBridge.openContactsSearch(context, query)
        }
    }
}

@Composable
private fun SearchChip(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .border(0.6.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color(0xFFB3D1FF), modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun LiveRamPill(
    showZram: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var stats by remember { mutableStateOf(SystemBridge.readRamStats()) }
    LaunchedEffect(Unit) {
        while (true) {
            stats = SystemBridge.readRamStats()
            delay(3000L)
        }
    }
    val ramUsedGb = "%.1f".format(stats.usedRamMb / 1024f)
    val ramTotGb = "%.1f".format(stats.totalRamMb / 1024f)
    val label = if (showZram && stats.totalSwapMb > 0L) {
        val zUsed = "%.1f".format(stats.usedSwapMb / 1024f)
        val zTot = "%.1f".format(stats.totalSwapMb / 1024f)
        "RAM $ramUsedGb/$ramTotGb GB • ZRAM $zUsed/$zTot GB"
    } else {
        "RAM $ramUsedGb / $ramTotGb GB"
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xAA171920))
            .border(0.6.dp, Color.White.copy(alpha = 0.24f), CircleShape)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Memory, null, tint = Color(0xFF8AB4F8), modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White.copy(0.92f), fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
    }
}
