package com.devpratyush.liquidlauncher.media

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MediaNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        recomputeBadges()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        recomputeBadges()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        recomputeBadges()
    }

    private fun recomputeBadges() {
        runCatching {
            val active = activeNotifications ?: emptyArray()
            val counts = HashMap<String, Int>()
            for (sbn in active) {
                val flags = sbn.notification.flags
                // Skip silent ongoing foreground services and group summaries
                if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) continue
                if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue
                val pkg = sbn.packageName ?: continue
                if (pkg == "android" || pkg == "com.android.systemui") continue
                val num = sbn.notification.number.coerceAtLeast(1)
                counts[pkg] = (counts[pkg] ?: 0) + num
            }
            _badgeCounts.value = counts
        }
    }

    companion object {
        private val _badgeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
        val badgeCounts: StateFlow<Map<String, Int>> = _badgeCounts.asStateFlow()

        fun isPermissionGranted(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val component = ComponentName(context, MediaNotificationListener::class.java).flattenToString()
            return enabled.contains(component) || enabled.contains(context.packageName)
        }

        fun openPermissionSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
