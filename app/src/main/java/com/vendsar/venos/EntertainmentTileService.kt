package com.vendsar.venos

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.edit
import com.vendsar.venos.entertainment.ToggleEntertainmentAction
import com.vendsar.venos.entertainment.entertainmentPreferences

class EntertainmentTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = if (entertainmentPreferences().getBoolean("active", false)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("StartActivityAndCollapseDeprecated") // The Intent overload is used only below API 34.
    override fun onClick() {
        super.onClick()
        unlockAndRun {
            val prefs = entertainmentPreferences()
            val token = prefs.getString("tile_token", null) ?: java.util.UUID.randomUUID().toString().also {
                prefs.edit { putString("tile_token", it) }
            }
            val intent = Intent(this, MainActivity::class.java)
                .putExtra("tile_token", token)
                .setAction(ToggleEntertainmentAction)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(
                    this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ))
            } else {
                startActivityAndCollapse(intent)
            }
        }
    }
}
