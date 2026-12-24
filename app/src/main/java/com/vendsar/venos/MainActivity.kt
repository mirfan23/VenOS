package com.vendsar.venos

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.ContentUris
import android.content.Context
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.provider.CalendarContract
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.content.pm.LauncherApps
import android.os.UserHandle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import android.view.Display
import kotlin.math.roundToInt
import com.vendsar.venos.appearance.AdaptiveMode
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.WallpaperThemeSource
import com.vendsar.venos.appearance.WeatherEffect
import com.vendsar.venos.appearance.animateLauncherPalette
import com.vendsar.venos.appearance.styled
import com.vendsar.venos.appearance.GlassStyle
import com.vendsar.venos.controls.QuickControl
import com.vendsar.venos.drawer.DrawerSettings
import com.vendsar.venos.drawer.PreferencesDrawerSettingsStorage
import com.vendsar.venos.entertainment.EntertainmentActions
import com.vendsar.venos.entertainment.ContextEntertainmentUsage
import com.vendsar.venos.entertainment.EntertainmentExtras
import com.vendsar.venos.entertainment.EntertainmentHost
import com.vendsar.venos.entertainment.EntertainmentMusic
import com.vendsar.venos.entertainment.PreferencesEntertainmentStorage
import com.vendsar.venos.home.DefaultHomeGestures
import com.vendsar.venos.home.EmptyHomeSlot
import com.vendsar.venos.home.HomeAction
import com.vendsar.venos.home.HomeHost
import com.vendsar.venos.home.HomeLayoutStore
import com.vendsar.venos.home.HomeWidgetSettings
import com.vendsar.venos.home.PreferencesHomeWidgetStorage
import com.vendsar.venos.home.PreferencesHomeLayoutStorage
import com.vendsar.venos.home.FolderSpan
import com.vendsar.venos.home.HomeWidgetKind
import com.vendsar.venos.home.SwipeDirection
import com.vendsar.venos.home.encodeHomeFolders
import com.vendsar.venos.home.encodeHomePages
import com.vendsar.venos.home.primaryPageId
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIconSize
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.launcher.LocalNotificationBadges
import com.vendsar.venos.launcher.ShellHost
import com.vendsar.venos.search.AppLaunchHistory
import com.vendsar.venos.search.PreferencesAppLaunchStorage
import com.vendsar.venos.launcher.LauncherShell
import com.vendsar.venos.launcher.LauncherScreen
import com.vendsar.venos.launcher.LauncherWindow
import com.vendsar.venos.launcher.needsBankingPause
import com.vendsar.venos.launcher.needsAttendancePause
import com.vendsar.venos.launcher.SettingsDeveloperMode
import com.vendsar.venos.launcher.LauncherAppOpener
import com.vendsar.venos.launcher.BankingNavigation
import com.vendsar.venos.launcher.BankingLaunchState
import com.vendsar.venos.launcher.AppLauncher
import com.vendsar.venos.launcher.loadLauncherApps
import com.vendsar.venos.media.SmartMediaHost
import com.vendsar.venos.navigation.NavigationLog
import com.vendsar.venos.smartspace.AgendaEntry
import com.vendsar.venos.smartspace.canReadAgenda
import com.vendsar.venos.smartspace.PreferencesSmartSpaceStorage
import com.vendsar.venos.smartspace.SmartSpaceHost
import com.vendsar.venos.studio.BackupController
import com.vendsar.venos.studio.ContentBackupDocuments
import com.vendsar.venos.appearance.ThemeController
import com.vendsar.venos.appearance.PreferencesThemePreferences
import com.vendsar.venos.studio.StudioSettingsHost
import com.vendsar.venos.weather.ContextWeatherSource
import com.vendsar.venos.weather.PreferencesWeatherStorage
import com.vendsar.venos.weather.WeatherPlace
import com.vendsar.venos.weather.WeatherController
import com.vendsar.venos.weather.hasCoarseLocation
import com.vendsar.venos.weather.hasFineLocation
import com.vendsar.venos.weather.weatherLocationPermissions
import com.vendsar.venos.widgets.HomeWidgetHosting
import java.util.Calendar

class MainActivity : ComponentActivity() {
    private val appLauncher by lazy {
        AppLauncher(
            opener = LauncherAppOpener(launcherApps, ::open, ::showToast) { app ->
                launchHistory.record(app.key, Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
            },
            navigation = bankingNavigation,
            window = launcherWindow,
            state = ViewModelProvider(this)[BankingLaunchState::class.java],
            scope = lifecycleScope,
            needsBankingPause = { it.needsBankingPause() },
            needsAttendancePause = { it.needsAttendancePause() },
            developerMode = SettingsDeveloperMode(
                this,
                notifyHideFailed = { Toast.makeText(this, R.string.developer_mode_hide_failed, Toast.LENGTH_LONG).show() },
                notifyRestoreFailed = { Toast.makeText(this, R.string.developer_mode_restore_failed, Toast.LENGTH_LONG).show() },
            ),
        )
    }
    private val bankingNavigation = object : BankingNavigation {
        private val a = this@MainActivity
        override suspend fun pause() = NavigationService.pauseForBanking(a).also { a.updateNavigationBar() }
        override suspend fun resume() = NavigationService.resumeAfterBanking(a).also { a.updateNavigationBar() }
        override fun isPaused() = NavigationService.isBankingPaused(a)
        override fun pauseFailed() = Toast.makeText(a, R.string.banking_pause_failed, Toast.LENGTH_LONG).show()
        override fun resumeFailed() = Toast.makeText(a, R.string.banking_resume_failed, Toast.LENGTH_LONG).show()
    }
    private val launcherWindow = object : LauncherWindow {
        override val resumed get() = this@MainActivity.resumed
        override val focused get() = this@MainActivity.focused
        override val multiWindow get() = isInMultiWindowMode
    }
    private var apps by mutableStateOf(emptyList<LauncherApp>())
    private var appsLoaded by mutableStateOf(false)
    private var appRefresh: Job? = null
    private val launcherApps by lazy { getSystemService(LauncherApps::class.java) }
    private val icons by lazy { LauncherIcons(packageManager, launcherApps) }
    private val launcherPackages = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle) = refreshCatalog()
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refreshCatalog()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refreshCatalog()
        override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = refreshCatalog()
        override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = refreshCatalog()
    }
    private var home by mutableStateOf("Belum diperiksa")
    private var consent by mutableStateOf(false)
    private var message by mutableStateOf("")
    private var screen by mutableStateOf(LauncherScreen.Home)
    private var entertainmentExitRequested by mutableStateOf(false)
    private val entertainmentExtras by lazy { EntertainmentExtras(this) }
    private var homeRequests by mutableIntStateOf(0)
    private lateinit var homeLayout: HomeLayoutStore
    private var calendarAllowed by mutableStateOf(false)
    private val homeWidgetSettings by lazy { PreferencesHomeWidgetStorage(preferences).let { HomeWidgetSettings(it, it.load()) } }
    private var developerMode by mutableStateOf<Boolean?>(null)
    private var resumed by mutableStateOf(false)
    private var focused by mutableStateOf(false)
    private val wallpapers by lazy { WallpaperManager.getInstance(this) }
    private val themeSource by lazy { WallpaperThemeSource(this) }
    private val theme by lazy { ThemeController(themeSource, PreferencesThemePreferences(preferences), lifecycleScope) }
    private val wallpaperListener = WallpaperManager.OnColorsChangedListener { _, which ->
        if (which and WallpaperManager.FLAG_SYSTEM != 0) theme.refresh()
    }
    private val themeImagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@registerForActivityResult
        val aspect = wallpaperAspect()
        theme.importReference({ themeSource.analyzeReference(uri, aspect)?.also(themeSource::saveReference) != null }) {
            Toast.makeText(this, "Foto referensi tidak dapat digunakan.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun wallpaperAspect(): Double {
        // Use the full display, including system bars where the wallpaper remains visible.
        val (width, height) = if (Build.VERSION.SDK_INT >= 30) {
            windowManager.currentWindowMetrics.bounds.let { it.width() to it.height() }
        } else {
            resources.displayMetrics.let { it.widthPixels to it.heightPixels }
        }
        return width.coerceAtLeast(1).toDouble() / height.coerceAtLeast(1)
    }

    private var fullscreen by mutableStateOf(true)
    private var gestures by mutableStateOf(DefaultHomeGestures)
    private val preferences by lazy { getSharedPreferences("launcher", MODE_PRIVATE) }
    private val launchHistory by lazy {
        AppLaunchHistory(PreferencesAppLaunchStorage(getSharedPreferences("app_launches", MODE_PRIVATE)))
    }
    private val backup by lazy {
        BackupController(
            ContentBackupDocuments(contentResolver, preferences),
            snapshot = {
                preferences.all + mapOf(
                    "home_pages" to homeLayout.pages.encodeHomePages(),
                    "home_folders" to homeLayout.folders.encodeHomeFolders(),
                    "primary_home_page" to homeLayout.primaryPageId,
                )
            },
            scope = lifecycleScope,
            notify = { Toast.makeText(this, it, Toast.LENGTH_LONG).show() },
            restored = ::recreate,
        )
    }
    private val exportBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) backup.export(uri)
    }
    private val importBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) backup.import(uri)
    }
    private val homeWidgets by lazy { HomeWidgetHosting(this, preferences) }
    private val drawerSettings by lazy { PreferencesDrawerSettingsStorage(preferences).let { DrawerSettings(it, it.load()) } }
    private val smartSettings by lazy { PreferencesSmartSpaceStorage(preferences).load() }
    private val weather by lazy {
        PreferencesWeatherStorage(preferences).let { WeatherController(ContextWeatherSource(this), it, it.load()) }
    }
    private val entertainmentWidgets by lazy {
        HomeWidgetHosting(this, preferences, hostId = 1042, preferenceKey = "entertainment_widget",
            bindRequest = 6105, configureRequest = 6106)
    }
    private val media by lazy { SmartMediaHost(this, ::open, ::showToast) }
    private val entertainment by lazy {
        PreferencesEntertainmentStorage(preferences).let {
            EntertainmentHost(ContextEntertainmentUsage(applicationContext), it, it.load())
        }
    }
    private val entertainmentMusic by lazy { EntertainmentMusic(this, ::open, ::showToast) }
    private var beatPermission by mutableStateOf(false)
    private var beatEnabled by mutableStateOf(true)
    private val connectBeatPlayback =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK && result.data != null && screen == LauncherScreen.Smart && beatEnabled) {
                startForegroundService(
                    Intent(this, PlaybackBeatService::class.java)
                        .putExtra(PlaybackBeatService.ProjectionData, result.data),
                )
            }
        }
    private val requestBeatPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        beatPermission = granted
        if (granted) updateBeatEnabled(true)
    }
    private fun updateBeatEnabled(enabled: Boolean) {
        beatEnabled = enabled
        preferences.edit { putBoolean("beat_enabled", enabled) }
        if (!enabled) stopBeatPlayback()
    }

    private fun stopBeatPlayback() {
        stopService(Intent(this, PlaybackBeatService::class.java))
    }

    private fun requestPlaybackCapture() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        val intent = if (Build.VERSION.SDK_INT >= 34) {
            manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else manager.createScreenCaptureIntent()
        connectBeatPlayback.launch(intent)
    }

    private val audioPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            media.local.pick(uri)
        }
    }
    private val homeRequest =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }

    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        weather.locationAllowed = hasCoarseLocation() || hasFineLocation()
        if (weather.locationAllowed) weather.enableAutomatic()
        else Toast.makeText(this, "Izin lokasi belum diberikan. Kota manual tetap tersedia.", Toast.LENGTH_SHORT).show()
    }
    private val calendarPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        calendarAllowed = it
    }

    private fun requestAutomaticWeather() {
        if (hasFineLocation()) weather.enableAutomatic()
        else locationPermission.launch(weatherLocationPermissions())
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(VenosLanguage.activityContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        homeLayout = PreferencesHomeLayoutStorage(preferences) { id, columns ->
            homeWidgets.spanOf(id, columns)?.let { (width, height) -> FolderSpan(width, height) }
        }.let { HomeLayoutStore(it, it.load()) }
        if (savedInstanceState?.getBoolean("entertainment_active") ?: entertainmentExtras.active) {
            screen = LauncherScreen.Entertainment
        }
        if (savedInstanceState == null) handleEntertainmentIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        beatEnabled = preferences.getBoolean("beat_enabled", true)
        fullscreen = preferences.getBoolean("fullscreen_home", true)
        gestures = DefaultHomeGestures.mapValues { (direction, default) ->
            val storedAction = preferences.getString("swipe_${direction.name}", null)
            when (storedAction) {
                "QuickPanel" -> HomeAction.ControlCenter
                "Settings" -> HomeAction.None
                else -> HomeAction.entries.firstOrNull { it.name == storedAction } ?: default
            }
        }
        setContent {
            val badges by MediaAccessService.badges.collectAsState()
            val palette = animateLauncherPalette(theme.palette.styled(theme.glassStyle))
            CompositionLocalProvider(LocalLauncherPalette provides palette, LocalNotificationBadges provides badges) {
                MaterialTheme(
                    colorScheme = darkColorScheme(
                        primary = palette.primary,
                        onPrimary = palette.scrim,
                        secondaryContainer = palette.glass.copy(alpha = 1f),
                        onSecondaryContainer = palette.accent,
                    ),
                ) { shellHost.LauncherShell() }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val entertainment = screen == LauncherScreen.Entertainment || screen == LauncherScreen.EntertainmentSearch
        outState.putBoolean("entertainment_active", entertainment && !entertainmentExitRequested)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleEntertainmentIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            appLauncher.leftLauncher()
            returnToPrimaryHome()
        }
    }

    private fun returnToPrimaryHome() {
        // Home closes a search opened from Entertainment Mode, which stays.
        if (screen == LauncherScreen.EntertainmentSearch) screen = LauncherScreen.Entertainment
        if (screen == LauncherScreen.Entertainment) return
        screen = LauncherScreen.Home
        homeRequests++
    }

    private fun handleEntertainmentIntent(intent: Intent) {
        if (entertainmentExtras.isTileToggle(intent)) {
            if (screen == LauncherScreen.Entertainment || screen == LauncherScreen.EntertainmentSearch) {
                screen = LauncherScreen.Entertainment
                entertainmentExitRequested = true
            } else {
                screen = LauncherScreen.Entertainment
            }
            intent.action = null
        }
    }

    private fun launch(app: LauncherApp) {
        launchApp(app, returnToHome = true)
    }

    private fun launchApp(app: LauncherApp, returnToHome: Boolean) {
        if (appLauncher.launch(app) && returnToHome) screen = LauncherScreen.Home
    }

    private fun saveDock(apps: List<LauncherApp>) = homeLayout.saveDock(apps.map(LauncherApp::key))

    private fun missingHomeApps(): List<String> = homeLayout.missingApps(apps.mapTo(hashSetOf(), LauncherApp::key))

    override fun onStart() {
        super.onStart()
        homeWidgets.start()
        entertainmentWidgets.start()
        launcherApps.registerCallback(launcherPackages, Handler(Looper.getMainLooper()))
        wallpapers.addOnColorsChangedListener(wallpaperListener, Handler(Looper.getMainLooper()))
        theme.start()
    }

    override fun onStop() {
        launcherApps.unregisterCallback(launcherPackages)
        entertainmentWidgets.stop()
        homeWidgets.stop()
        wallpapers.removeOnColorsChangedListener(wallpaperListener)
        theme.stop()
        super.onStop()
    }

    override fun onPause() {
        resumed = false
        appLauncher.leftLauncher()
        PlaybackBeatService.setSmartSpaceVisible(false)
        NavigationService.setLauncherVisibility(foreground = false, homeVisible = false)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        focused = hasFocus
        if (hasFocus) updateNavigationBar()
    }

    override fun onResume() {
        NavigationLog.detectUnexpectedStop(this)
        super.onResume()
        weather.locationAllowed = hasCoarseLocation() || hasFineLocation()
        calendarAllowed = canReadAgenda()
        media.checkAccess()
        beatPermission = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        resumed = true
        developerMode = QuickControl.Developer.status(this)
        QuickControlsWidget.refresh(this)
        updateNavigationBar()
        refresh()
    }

    @Deprecated("Widget configuration uses the platform request code.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (!homeWidgets.handleResult(requestCode, resultCode)) entertainmentWidgets.handleResult(requestCode, resultCode)
    }

    override fun onDestroy() {
        if (isFinishing) entertainmentExtras.setActive(false)
        media.release()
        super.onDestroy()
    }

    private fun updateNavigationBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val navigation = WindowInsetsCompat.Type.navigationBars()
        val needsSystemButtons = NavigationService.needsSystemButtons(this)
        if (fullscreen && screen != LauncherScreen.Settings && !needsSystemButtons) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(navigation)
        } else {
            controller.show(navigation)
        }
    }

    private fun refresh() {
        refreshHome()
        refreshCatalog()
    }

    private fun refreshCatalog() {
        appRefresh?.cancel()
        appRefresh = lifecycleScope.launch {
            apps = withContext(Dispatchers.IO) { loadLauncherApps() }
            appsLoaded = true
            delay(250)
            val pixels = (LauncherIconSize.value * resources.displayMetrics.density).roundToInt()
            icons.warm(apps.take(36), pixels)
        }
    }

    private fun refreshHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = packageManager.resolveActivity(homeIntent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        val role = getSystemService(RoleManager::class.java)
        home = when {
            role.isRoleHeld(RoleManager.ROLE_HOME) -> "VenOS"
            resolved == null || resolved.activityInfo.packageName == "android" -> "Belum dipilih"
            else -> "${resolved.loadLabel(packageManager)} (${resolved.activityInfo.packageName})"
        }
        consent = NavigationService.hasConsent(this)
    }

    private fun requestHome() {
        val role = getSystemService(RoleManager::class.java)
        if (role.isRoleAvailable(RoleManager.ROLE_HOME) && !role.isRoleHeld(RoleManager.ROLE_HOME)) {
            try {
                homeRequest.launch(role.createRequestRoleIntent(RoleManager.ROLE_HOME))
                return
            } catch (_: ActivityNotFoundException) {
                // Some devices expose only the Home settings picker.
            } catch (_: SecurityException) {
                // The Home settings picker remains available when the role request is blocked.
            }
        }
        openSettings(Settings.ACTION_HOME_SETTINGS)
    }

    private fun openDeveloperControl() {
        if (!QuickControl.Developer.openSettings(this)) {
            message = "Pengaturan Mode Developer belum tersedia."
        }
    }

    private fun openDigitalWellbeing() {
        val wellbeing = Intent("com.google.android.apps.wellbeing.action.HOME")
            .setPackage("com.google.android.apps.wellbeing")
        if (!open(wellbeing)) openSettings(Settings.ACTION_SETTINGS)
    }

    private fun openSettings(action: String) {
        if (!open(Intent(action))) {
            if (open(Intent(Settings.ACTION_SETTINGS))) {
                message = "Gunakan menu Pengaturan untuk melanjutkan."
            }
        }
    }

    private fun open(intent: Intent): Boolean {
        message = ""
        return try {
            startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            message = "Tujuan tidak tersedia. Perbarui daftar aplikasi atau buka Pengaturan."
            false
        } catch (_: SecurityException) {
            message = "Android memblokir tujuan ini."
            false
        }
    }

    private fun showToast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    private fun runNavigation(action: Int) {
        if (!hasWindowFocus()) return
        val service = NavigationService.connected.takeIf { NavigationService.hasConsent(this) }
        val label = SystemNavigationAction.entries.firstOrNull { it.action == action }?.let { getString(it.label) } ?: "Aksi navigasi"
        if (service?.performLoggedAction(action, "VenOS · $label") == true) return
        if (service == null) NavigationLog.record(this, "VenOS · $label · layanan belum terhubung", failure = true)
        message = if (service == null) "Aktifkan navigasi VenOS di Smart Space → Pengaturan."
            else "Aksi ini belum tersedia di HyperOS."
        Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
    }

    private val shellHost = object : ShellHost {
        private val a = this@MainActivity
        override val context: Context get() = a
        override val packageManager: PackageManager get() = a.packageManager
        override var screen
            get() = a.screen
            set(value) { a.screen = value }
        override val homeRequests get() = a.homeRequests
        override val resumed get() = a.resumed
        override val focused get() = a.focused
        override val fullscreen get() = a.fullscreen
        override val gestures get() = a.gestures
        override var entertainmentExitRequested
            get() = a.entertainmentExitRequested
            set(value) { a.entertainmentExitRequested = value }
        override val apps get() = a.apps
        override val appsLoaded get() = a.appsLoaded
        override val icons get() = a.icons
        override val appLauncher get() = a.appLauncher
        override val backup get() = a.backup
        override val homeLayout get() = a.homeLayout
        override val homeWidgetSettings get() = a.homeWidgetSettings
        override val homeWidgets get() = a.homeWidgets
        override val entertainmentWidgets get() = a.entertainmentWidgets
        override val drawerSettings get() = a.drawerSettings
        override val smartSettings get() = a.smartSettings
        override val theme get() = a.theme
        override val weather get() = a.weather
        override val media get() = a.media
        override val entertainment get() = a.entertainment
        override val entertainmentMusic get() = a.entertainmentMusic
        override val entertainmentExtras get() = a.entertainmentExtras
        override val studioHost: StudioSettingsHost get() = a.studioHost
        override val smartHost: SmartSpaceHost get() = a.smartHost
        override val homeHost: HomeHost get() = a.homeHost
        override val entertainmentActions: EntertainmentActions get() = a.entertainmentActions
        override val launchHistory get() = a.launchHistory
        override fun launch(app: LauncherApp) = a.launch(app)
        override fun saveDock(apps: List<LauncherApp>) = a.saveDock(apps)
        override fun returnToPrimaryHome() = a.returnToPrimaryHome()
        override fun runNavigation(action: Int) = a.runNavigation(action)
        override fun requestAutomaticWeather() = a.requestAutomaticWeather()
        override fun requestDrawerRefreshRate(preferHigh: Boolean) = a.requestDrawerRefreshRate(preferHigh)
        override fun updateNavigationBar() = a.updateNavigationBar()
    }

    private val entertainmentActions = object : EntertainmentActions {
        private val a = this@MainActivity
        override fun openUsageAccess() = a.openSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        override fun openDigitalWellbeing() = a.openDigitalWellbeing()
        override fun requestMediaAccess() = a.openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        override fun launch(app: LauncherApp) = a.launchApp(app, returnToHome = false)
    }

    private val homeHost = object : HomeHost {
        private val a = this@MainActivity
        override val lockOnDoubleTap get() = NavigationService.connected != null
        override fun launch(app: LauncherApp) = a.launch(app)
        override fun toast(text: String) = a.showToast(text)
        override fun openCalendar() = a.openCalendar()
        override fun openClockMode() = a.startActivity(Intent(a, ClockModeActivity::class.java))
        override fun openClock() {
            if (!a.open(Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS))) {
                a.apps.firstOrNull { it.component.packageName in setOf("com.android.deskclock", "com.google.android.deskclock") }
                    ?.let(a::launch)
            }
        }
        override fun openWeatherApp(): Boolean {
            val weatherApp = a.apps.firstOrNull { it.component.packageName == "com.miui.weather2" }
                ?: a.apps.firstOrNull { it.label.equals("Weather", true) || it.label.equals("Cuaca", true) }
                ?: return false
            a.launch(weatherApp)
            return true
        }
        override fun requestAutomaticWeather() = a.requestAutomaticWeather()
        override fun saveDock(apps: List<LauncherApp>) = a.saveDock(apps)
    }

    private val smartHost = object : SmartSpaceHost {
        private val a = this@MainActivity
        override val calendarAllowed get() = a.calendarAllowed
        override fun requestCalendar() = a.calendarPermission.launch(Manifest.permission.READ_CALENDAR)
        override fun openEvent(entry: AgendaEntry) {
            if (!a.open(Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, entry.id)))) {
                Toast.makeText(a, a.message, Toast.LENGTH_SHORT).show()
            }
        }
        override fun openCalendar() = a.openCalendar()
        override fun openBattery() = a.openSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS)
        override fun openStorage() = a.openSettings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
        override fun openUsageAccess() = a.openSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        override fun openDigitalWellbeing() = a.openDigitalWellbeing()
        override val developerMode get() = a.developerMode
        override fun openDeveloper() = a.openDeveloperControl()
        override val navigationAvailable get() = NavigationService.connected != null
        override fun openRecents() = a.runNavigation(AccessibilityService.GLOBAL_ACTION_RECENTS)
        override val beatPermission get() = a.beatPermission
        override val beatEnabled get() = a.beatEnabled
        override fun connectPlayback() = a.requestPlaybackCapture()
        override fun stopPlayback() = a.stopBeatPlayback()
        override fun toggleBeat() {
            if (a.beatPermission) a.updateBeatEnabled(!a.beatEnabled)
            else a.requestBeatPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
        override fun requestMediaAccess() = a.openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        override fun pickAudio() = a.audioPicker.launch(arrayOf("audio/*"))
        override fun openApp(app: LauncherApp) = a.launch(app)
    }

    // Interim adapter for Studio. Each slice moves to its state holder (docs/MAINACTIVITY_SPLIT.md, units 3–6).
    private val studioHost = object : StudioSettingsHost {
        private val a = this@MainActivity
        override val palette get() = a.theme.palette
        override val occupiedHomeSlots get() = a.homeLayout.currentSlots.count { it != EmptyHomeSlot }

        override val backupBusy get() = a.backup.busy
        override fun startBackupExport() = a.exportBackup.launch("VenOS-${java.time.LocalDate.now()}.json")
        override fun startBackupImport() =
            a.importBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))

        override val closeDrawerOnShortUp get() = a.drawerSettings.shortUpCloses
        override fun setCloseDrawerOnShortUp(enabled: Boolean) = a.drawerSettings.changeShortUpCloses(enabled)
        override val drawerOpacity get() = a.drawerSettings.opacity
        override fun updateDrawerOpacity(value: Float) = a.drawerSettings.previewOpacity(value)
        override fun saveDrawerOpacity() = a.drawerSettings.saveOpacity()
        override val smartOpacity get() = a.smartSettings.opacity
        override fun updateSmartOpacity(value: Float) = a.smartSettings.previewOpacity(value)
        override fun saveSmartOpacity() = a.smartSettings.saveOpacity()
        override val themeMode get() = a.theme.mode
        override val customTheme get() = a.theme.custom
        override val wallpaperReference get() = a.theme.hasReference
        override fun selectThemeMode(mode: AdaptiveMode) = a.theme.selectMode(mode)
        override fun setCustomTheme(color: Int) = a.theme.selectCustom(color)
        override fun importThemeImage() = a.themeImagePicker.launch("image/*")
        override fun clearThemeImage() = a.theme.clearReference()
        override val glassStyle get() = a.theme.glassStyle
        override fun selectGlassStyle(style: GlassStyle) = a.theme.selectGlassStyle(style)

        override val compactHomeClock get() = a.homeWidgetSettings.compactClock
        override fun setCompactHomeClock(enabled: Boolean) = a.homeWidgetSettings.changeCompactClock(enabled)
        override val homeSearchPill get() = a.homeWidgetSettings.searchPill
        override fun setHomeSearchPill(show: Boolean) = a.homeWidgetSettings.showSearchPill(show)
        override val autoHideDock get() = a.homeLayout.autoHideDock
        override fun updateDockAutoHide(enabled: Boolean) = a.homeLayout.changeAutoHideDock(enabled)
        override val gridColumns get() = a.homeLayout.columns
        override fun changeGridColumns(columns: Int) {
            if (!a.homeLayout.changeColumns(columns)) {
                Toast.makeText(a, "Kisi ini tidak cukup untuk folder 2×2.", Toast.LENGTH_SHORT).show()
            }
        }
        override val gridRows get() = a.homeLayout.rows
        override val homeHasSummary get() = a.homeLayout.widgets.values.any { it.kind == HomeWidgetKind.Summary }
        override fun changeGridRows(rows: Int) {
            if (!a.homeLayout.changeRows(rows)) {
                Toast.makeText(a, "Kosongkan baris bawah dulu sebelum mengurangi baris.", Toast.LENGTH_SHORT).show()
            }
        }
        override val canCleanUpShortcuts get() = a.appsLoaded && a.missingHomeApps().isNotEmpty()
        override fun cleanUpShortcuts() = a.homeLayout.removeApps(a.missingHomeApps())

        override val automaticWeather get() = a.weather.automatic
        override val locationAllowed get() = a.weather.locationAllowed
        override val weatherPlace get() = a.weather.place
        override val effectiveWeatherPlace get() = a.weather.effectivePlace
        override val weatherUnavailable get() = a.weather.unavailable
        override val weather get() = a.weather.current
        override val atmospherePreview get() = a.weather.atmospherePreview
        override fun requestAutomaticWeather() = a.requestAutomaticWeather()
        override fun disableAutomaticWeather() = a.weather.disableAutomatic()
        override fun updateWeatherPlace(place: WeatherPlace?) = a.weather.selectPlace(place)
        override fun updateAtmospherePreview(effect: WeatherEffect?) = a.weather.selectAtmospherePreview(effect)

        override val gestures get() = a.gestures
        override fun setGesture(direction: SwipeDirection, action: HomeAction) {
            a.gestures = a.gestures + (direction to action)
            a.preferences.edit { putString("swipe_${direction.name}", action.name) }
        }

        override fun applyLanguage(language: VenosLanguage) = VenosLanguage.apply(a, language)
        override val defaultLauncher get() = a.home
        override fun requestHome() = a.requestHome()
        override val fullscreen get() = a.fullscreen
        override fun setFullscreen(enabled: Boolean) {
            a.fullscreen = enabled
            a.preferences.edit { putBoolean("fullscreen_home", enabled) }
        }

        override val navigationConsent get() = a.consent
        override fun setNavigationConsent(granted: Boolean) {
            NavigationService.setConsent(a, granted)
            a.consent = granted
        }
        override var navigationMessage
            get() = a.message
            set(value) { a.message = value }
        override val detectedApps get() = a.apps.size
        override fun reconnectNavigation(onDone: () -> Unit) {
            a.lifecycleScope.launch {
                try {
                    a.message = if (NavigationService.reconnect(a)) {
                        "Layanan navigasi tersambung kembali."
                    } else {
                        "Layanan belum tersambung. Coba Pengaturan aksesibilitas."
                    }
                } finally {
                    onDone()
                }
            }
        }
        override fun runNavigation(action: Int) = a.runNavigation(action)
        override fun openSettings(action: String) = a.openSettings(action)
    }

    private fun openCalendar() {
        val calendarIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
        val handler = packageManager.resolveActivity(calendarIntent, 0)?.activityInfo
        if (handler != null && open(Intent.makeMainActivity(ComponentName(handler.packageName, handler.name)))) return
        openAppCategory(Intent.CATEGORY_APP_CALENDAR)
    }

    private fun openAppCategory(category: String) {
        if (!open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category))) {
            Toast.makeText(this, "Aplikasi tidak tersedia.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestDrawerRefreshRate(preferHigh: Boolean) {
        val panel = window.decorView.display
        val current = panel?.mode
        val rate = if (preferHigh && current != null) {
            panel.supportedModes
                .filter { it.sameResolutionAs(current) }
                .maxOfOrNull { it.refreshRate } ?: 0f
        } else {
            0f
        }
        val attributes = window.attributes
        if (attributes.preferredRefreshRate != rate) {
            attributes.preferredRefreshRate = rate
            window.attributes = attributes
        }
    }

    private fun Display.Mode.sameResolutionAs(other: Display.Mode): Boolean =
        physicalWidth == other.physicalWidth && physicalHeight == other.physicalHeight

}
