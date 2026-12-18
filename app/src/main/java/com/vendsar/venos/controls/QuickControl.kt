package com.vendsar.venos.controls

import android.Manifest
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import com.vendsar.venos.DebuggingControlActivity
import com.vendsar.venos.NavigationService
import com.vendsar.venos.QuickControlsActivity
import com.vendsar.venos.QuickControlsWidget
import com.vendsar.venos.R

internal fun Context.hasBluetoothControlPermission(): Boolean =
    Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

internal enum class QuickControl(val viewId: Int, val icon: Int, val label: Int) {
    Wifi(R.id.quick_wifi, R.drawable.quick_wifi, R.string.control_wifi),
    Bluetooth(R.id.quick_bluetooth, R.drawable.quick_bluetooth, R.string.control_bluetooth),
    Developer(R.id.quick_developer, R.drawable.quick_developer, R.string.control_developer),
    Usb(R.id.quick_usb, R.drawable.quick_usb, R.string.control_usb),
    Accessibility(R.id.quick_accessibility, R.drawable.quick_accessibility, R.string.control_accessibility);

    val debuggingKey: String?
        get() = when (this) {
            Developer -> Settings.Global.DEVELOPMENT_SETTINGS_ENABLED
            Usb -> Settings.Global.ADB_ENABLED
            else -> null
        }

    fun status(context: Context): Boolean? = runCatching {
        when (this) {
            Wifi -> context.applicationContext.getSystemService(WifiManager::class.java)?.isWifiEnabled
            Bluetooth -> context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled
            Accessibility -> NavigationService.isEnabledInSettings(context)
            Developer, Usb -> {
                if (context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED) {
                    null
                } else {
                    when (Settings.Global.getString(context.contentResolver, requireNotNull(debuggingKey))) {
                        "1" -> true
                        "0" -> false
                        else -> null
                    }
                }
            }
        }
    }.getOrNull()

//    fun open(context: Context): Boolean {
//        if (this == Bluetooth && status(context) == false && context.tryOpen(BluetoothAdapter.ACTION_REQUEST_ENABLE)) {
//            return true
//        }
//        if (this == Accessibility) {
//            return NavigationService.toggleFromQuickControl(context) || openSettings(context)
//        }
//        val key = debuggingKey
//        if (key != null &&
//            context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
//        ) {
//            val current = status(context)
//            if (current != null) {
//                if (writeDebuggingState(context, key, !current)) return true
//                return openSettings(context)
//            }
//            context.startActivity(Intent(context, DebuggingControlActivity::class.java).putExtra("control", name))
//            return true
//        }
//        return openSettings(context)
//    }

    fun open(context: Context): Boolean {
        if (this == Bluetooth) {
            if (toggleBluetoothViaHelper(context)) return true
            if (status(context) == false && context.tryOpen(BluetoothAdapter.ACTION_REQUEST_ENABLE)) {
                return true
            }
            return openSettings(context)
        }
        if (this == Accessibility) {
            return NavigationService.toggleFromQuickControl(context) || openSettings(context)
        }
        val key = debuggingKey
        if (key != null &&
            context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
        ) {
            val current = status(context)
            if (current != null) {
                if (writeDebuggingState(context, key, !current)) return true
                return openSettings(context)
            }
            context.startActivity(Intent(context, DebuggingControlActivity::class.java).putExtra("control", name))
            return true
        }
        return openSettings(context)
    }

    fun openSettings(context: Context): Boolean {
        val developerEnabled = if (debuggingKey != null) Developer.status(context) else null
        val actions = when (this) {
            Wifi -> listOf(Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS)
            Bluetooth -> listOf(Settings.ACTION_BLUETOOTH_SETTINGS)
            Accessibility -> listOf(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            Developer, Usb -> if (developerEnabled == false) {
                listOf(Settings.ACTION_DEVICE_INFO_SETTINGS, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            } else {
                listOf(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, Settings.ACTION_DEVICE_INFO_SETTINGS)
            }
        }
        if (this == Usb && developerEnabled == false) {
            Toast.makeText(context, "Aktifkan Mode Developer melalui Tentang ponsel terlebih dahulu.", Toast.LENGTH_SHORT).show()
        }
        return (actions + Settings.ACTION_SETTINGS).any(context::tryOpen)
    }

//    fun pendingIntent(context: Context): PendingIntent = PendingIntent.getActivity(
//        context, ordinal, Intent(context, QuickControlsActivity::class.java).putExtra("control", name),
//        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
//    )

    fun pendingIntent(context: Context): PendingIntent {
        if (this == Bluetooth && isBtHelperInstalled(context)) {
            val broadcastIntent = Intent("com.vendsar.venos.bt.ACTION_TOGGLE").apply {
                setClassName("com.vendsar.venos.bt", "com.vendsar.venos.bt.BluetoothToggleReceiver")
                addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            }
            return PendingIntent.getBroadcast(
                context,
                ordinal,
                broadcastIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
        return PendingIntent.getActivity(
            context,
            ordinal,
            Intent(context, QuickControlsActivity::class.java).putExtra("control", name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }


    fun isBtHelperInstalled(context: Context): Boolean =
        try {
            context.packageManager.getPackageInfo("com.vendsar.venos.bt", 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    fun toggleBluetoothViaHelper(context: Context): Boolean {
        if (!isBtHelperInstalled(context)) return false
        val intent = Intent("com.vendsar.venos.bt.ACTION_TOGGLE").apply {
            setClassName("com.vendsar.venos.bt", "com.vendsar.venos.bt.BluetoothToggleReceiver")
            addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
        }
        context.sendBroadcast(intent)
        return true
    }

}

private fun Context.tryOpen(action: String): Boolean = try {
    startActivity(Intent(action))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

internal fun writeDebuggingState(context: Context, key: String, enabled: Boolean): Boolean {
    val saved = runCatching {
        Settings.Global.putInt(context.contentResolver, key, if (enabled) 1 else 0)
    }.getOrDefault(false)
    if (saved) QuickControlsWidget.refresh(context)
    return saved
}
