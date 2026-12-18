package com.vendsar.venos

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat

class VenOSApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (getProcessName() != packageName) return
        NavigationRecoveryJob.updateSchedule(this)
        NavigationService.recoverIfNeeded(this, "Proses VenOS aktif")
        ContextCompat.registerReceiver(
            this,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.action == Intent.ACTION_USER_PRESENT) {
                        NavigationService.recoverIfNeeded(context, "Layar dibuka")
                    }
                }
            },
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        val debuggingObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                QuickControlsWidget.refresh(this@VenOSApplication)
            }
        }
        listOf(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, Settings.Global.ADB_ENABLED).forEach { key ->
            runCatching { contentResolver.registerContentObserver(Settings.Global.getUriFor(key), false, debuggingObserver) }
        }
    }
}
