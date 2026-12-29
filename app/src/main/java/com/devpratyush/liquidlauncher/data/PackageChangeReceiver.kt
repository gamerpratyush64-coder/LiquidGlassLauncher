package com.devpratyush.liquidlauncher.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PackageChangeEvent(
    val action: String,
    val packageName: String,
    val tick: Long
)

class PackageChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val action = intent?.action ?: return
        val pkg = intent.data?.schemeSpecificPart ?: return
        _events.value = PackageChangeEvent(
            action = action,
            packageName = pkg,
            tick = System.currentTimeMillis()
        )
    }

    companion object {
        private val _events = MutableStateFlow<PackageChangeEvent?>(null)
        val events: StateFlow<PackageChangeEvent?> = _events.asStateFlow()
    }
}
