package com.vendsar.venos

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.util.Log

/** Kept in a separate process so Android can deliver onUnbind if the navigation process dies. */
internal class NavigationButtonGuard : Service() {
    private val binder = Binder()

    override fun onBind(intent: Intent): IBinder = binder

    override fun onUnbind(intent: Intent): Boolean {
        if (NavigationService.restoreOwnedSystemButtons(this)) {
            Log.i("VenOSNavRecovery", "Tombol sistem dipulihkan setelah koneksi proses navigasi putus")
            NavigationRecoveryJob.scheduleAfterDisconnection(this)
        }
        return false
    }
}
