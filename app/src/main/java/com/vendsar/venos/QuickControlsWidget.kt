package com.vendsar.venos

import android.Manifest
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.bluetooth.BluetoothAdapter
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Bundle
import android.provider.Settings
import android.widget.RemoteViews
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.vendsar.venos.controls.QuickControl
import com.vendsar.venos.controls.writeDebuggingState
import com.vendsar.venos.controls.hasBluetoothControlPermission

class DebuggingControlActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val control = QuickControl.entries.firstOrNull { it.name == intent.getStringExtra("control") }
        val key = control?.debuggingKey
        if (control == null || key == null) {
            finish()
            return
        }
        if (checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED) {
            control.openSettings(this)
            finish()
            return
        }

        val title = getString(if (control == QuickControl.Developer) R.string.control_developer else R.string.control_usb)
        val note = if (control == QuickControl.Usb) {
            getString(R.string.widget_debug_usb_note)
        } else {
            getString(R.string.widget_debug_developer_note)
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(note)
            .setPositiveButton(R.string.widget_debug_turn_on) { _, _ -> setDebuggingValue(key, true) }
            .setNegativeButton(R.string.widget_debug_turn_off) { _, _ -> setDebuggingValue(key, false) }
            .setNeutralButton(R.string.search_settings) { _, _ -> control.openSettings(this) }
            .setOnDismissListener { finish() }
            .show()
    }

    private fun setDebuggingValue(key: String, enabled: Boolean) {
        if (!writeDebuggingState(this, key, enabled)) {
            Toast.makeText(this, R.string.widget_debug_rejected, Toast.LENGTH_SHORT).show()
        }
    }
}

class QuickControlsActivity : ComponentActivity() {
    private val bluetoothPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val opened = if (granted) QuickControl.Bluetooth.open(this) else QuickControl.Bluetooth.openSettings(this)
        finishControl(opened)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        val action = QuickControl.entries.firstOrNull { it.name == intent.getStringExtra("control") }
        if (action == QuickControl.Bluetooth && !hasBluetoothControlPermission()) {
            bluetoothPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            finishControl(action?.open(this) == true)
        }
    }

    private fun finishControl(opened: Boolean) {
        if (!opened) {
            Toast.makeText(this, R.string.widget_control_unavailable, Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}

class QuickControlsWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
            refresh(context)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, render(context))
    }

    companion object {
        fun requestPin(context: Context): Boolean =
            context.getSystemService(AppWidgetManager::class.java).requestPinAppWidget(
                ComponentName(context, QuickControlsWidget::class.java), null, null,
            )

        fun refresh(context: Context) {
            val manager = context.getSystemService(AppWidgetManager::class.java)
            val provider = ComponentName(context, QuickControlsWidget::class.java)
            if (manager.getAppWidgetIds(provider).isNotEmpty()) manager.updateAppWidget(provider, render(context))
        }

        internal fun readStates(context: Context): List<Boolean?> = QuickControl.entries.map { it.status(context) }

        internal fun render(context: Context, states: List<Boolean?> = readStates(context)): RemoteViews =
            RemoteViews(context.packageName, R.layout.quick_controls_widget).apply {
                QuickControl.entries.forEachIndexed { index, control ->
                    val state = states[index]
                    val tint = when (state) {
                        true -> 0xFF8DF7E0.toInt()
                        false -> 0xFF78898B.toInt()
                        null -> 0xFFB9C5C8.toInt()
                    }
                    val description = when (state) {
                        true -> context.getString(R.string.widget_control_on)
                        false -> context.getString(R.string.widget_control_off)
                        null -> context.getString(R.string.widget_control_unknown)
                    }
                    setImageViewIcon(control.viewId, Icon.createWithResource(context, control.icon).setTint(tint))
                    setContentDescription(control.viewId, context.getString(control.label) + " · " + description)
                    setInt(control.viewId, "setBackgroundResource", if (state == true) R.drawable.quick_control_active else R.drawable.widget_card)
                    setOnClickPendingIntent(control.viewId, control.pendingIntent(context))
                }
            }
    }
}
