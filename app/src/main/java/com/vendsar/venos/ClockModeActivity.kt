package com.vendsar.venos

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.launch
import com.vendsar.venos.clock.ClockMode
import com.vendsar.venos.clock.ClockTimer
import com.vendsar.venos.clock.CountdownTimer
import com.vendsar.venos.clock.FocusTimer

class ClockModeActivity : ComponentActivity() {
    private var resumed by mutableStateOf(false)
    private var windowFocused by mutableStateOf(false)
    private var timerPageRequested by mutableStateOf(false)
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            FocusTimer.showCountdown(this)
            ClockTimer.showCountdown(this)
        }
    }

    private fun startCountdown(timer: CountdownTimer, duration: Long): Boolean {
        if (!timer.start(this, duration)) return false
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        return true
    }

    private fun requestExactAlarm() {
        if (Build.VERSION.SDK_INT >= 31) {
            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", packageName, null)))
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(VenosLanguage.activityContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        timerPageRequested = savedInstanceState == null && intent.getBooleanExtra(CountdownTimer.OpenTimerPage, false)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply { screenBrightness = 0.08f }
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFC7DBAA),
                    onPrimary = Color(0xFF253415),
                    surface = Color(0xFF161918),
                    onSurface = Color(0xFFF3F0E8),
                ),
            ) {
                ClockMode(
                    resumed, windowFocused, ::finish, ::startCountdown, ::requestExactAlarm,
                    timerPageRequested, { timerPageRequested = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(CountdownTimer.OpenTimerPage, false)) timerPageRequested = true
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        for (timer in CountdownTimer.entries) {
            if (!timer.canSchedule(this) && timer.session(this)?.paused == false) timer.stop(this)
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        windowFocused = hasFocus
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }
}
