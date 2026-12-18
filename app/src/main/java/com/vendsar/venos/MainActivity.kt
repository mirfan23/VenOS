package com.vendsar.venos

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.ContentUris
import android.content.Context
import android.media.AudioManager
import android.media.session.MediaController
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.provider.CalendarContract
import android.view.KeyEvent
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.res.Configuration
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.content.pm.LauncherApps
import android.os.UserHandle
import android.os.Handler
import android.os.SystemClock
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.clickable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.only
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import android.view.Display
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import com.vendsar.venos.appearance.AdaptiveMode
import com.vendsar.venos.appearance.AtmosphereState
import com.vendsar.venos.appearance.LauncherPalette
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.WallpaperThemeSource
import com.vendsar.venos.appearance.WeatherEffect
import com.vendsar.venos.appearance.animateLauncherPalette
import com.vendsar.venos.controls.ControlCenterSheet
import com.vendsar.venos.controls.QuickControl
import com.vendsar.venos.drawer.AppDrawer
import com.vendsar.venos.drawer.DrawerFolders
import com.vendsar.venos.drawer.DrawerMotion
import com.vendsar.venos.drawer.drawerShouldOpen
import com.vendsar.venos.entertainment.EntertainmentExtras
import com.vendsar.venos.entertainment.EntertainmentMode
import com.vendsar.venos.entertainment.EntertainmentProfile
import com.vendsar.venos.entertainment.GameUsage
import com.vendsar.venos.entertainment.GameUsageHistory
import com.vendsar.venos.entertainment.EntertainmentCategory
import com.vendsar.venos.entertainment.entertainmentCategories
import com.vendsar.venos.entertainment.primaryApps
import com.vendsar.venos.media.MusicBackgroundHistory
import com.vendsar.venos.media.MusicBackgroundUsage
import com.vendsar.venos.media.MusicListeningHistory
import com.vendsar.venos.media.MusicListeningSlice
import com.vendsar.venos.entertainment.entertainmentChromePalette
import com.vendsar.venos.entertainment.entertainmentPalette
import com.vendsar.venos.entertainment.isEntertainmentGame
import com.vendsar.venos.home.DefaultHomeGestures
import com.vendsar.venos.home.EmptyHomeSlot
import com.vendsar.venos.home.HomeAction
import com.vendsar.venos.home.HomeArrangement
import com.vendsar.venos.home.HomeBlock
import com.vendsar.venos.home.HomeEditBoard
import com.vendsar.venos.home.HomeEditGhost
import com.vendsar.venos.home.HomeEditRemoveTarget
import com.vendsar.venos.home.HomeEditTarget
import com.vendsar.venos.home.HomeEditTools
import com.vendsar.venos.home.HomeFolder
import com.vendsar.venos.home.HomeFooter
import com.vendsar.venos.home.HomePage
import com.vendsar.venos.home.HomeScreen
import com.vendsar.venos.home.MaxHomePages
import com.vendsar.venos.home.MaxHomeSlots
import com.vendsar.venos.home.SwipeDirection
import com.vendsar.venos.home.arrangeWideFolders
import com.vendsar.venos.home.decodeHomePages
import com.vendsar.venos.home.defaultDock
import com.vendsar.venos.home.encodeHomeFolders
import com.vendsar.venos.home.encodeHomePages
import com.vendsar.venos.home.gridPlacement
import com.vendsar.venos.home.homeBlocks
import com.vendsar.venos.home.homeEditPinch
import com.vendsar.venos.home.homeSlotCount
import com.vendsar.venos.home.homeSwipes
import com.vendsar.venos.home.isWide
import com.vendsar.venos.home.moveAcrossPages
import com.vendsar.venos.home.parseHomeFolders
import com.vendsar.venos.home.placeBlock
import com.vendsar.venos.home.primaryPageId
import com.vendsar.venos.home.relocateWideFolder
import com.vendsar.venos.home.removePage
import com.vendsar.venos.home.setHomeSlot
import com.vendsar.venos.home.swapWithWideFolders
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIconSize
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.launcher.LauncherMenuAction
import com.vendsar.venos.launcher.LocalNotificationBadges
import com.vendsar.venos.launcher.ShortcutDrag
import com.vendsar.venos.launcher.ShortcutDragIcon
import com.vendsar.venos.launcher.loadLauncherApps
import com.vendsar.venos.launcher.previewSlot
import com.vendsar.venos.media.EntertainmentPlayback
import com.vendsar.venos.media.LocalSmartPlayer
import com.vendsar.venos.media.SmartTrack
import com.vendsar.venos.media.YouTubeMusicPackage
import com.vendsar.venos.media.activeMediaController
import com.vendsar.venos.media.entertainmentPlayback
import com.vendsar.venos.media.mediaAccessAllowed
import com.vendsar.venos.media.musicLaunchIntent
import com.vendsar.venos.media.playInactiveMedia
import com.vendsar.venos.media.preferredMediaPackage
import com.vendsar.venos.media.removeEntertainmentQueueItem
import com.vendsar.venos.media.sendTransportKey
import com.vendsar.venos.media.track
import com.vendsar.venos.media.youtubeMusicController
import com.vendsar.venos.navigation.NavigationLog
import com.vendsar.venos.smartspace.SmartSpace
import com.vendsar.venos.smartspace.canReadAgenda
import com.vendsar.venos.smartspace.readSmartOrder
import com.vendsar.venos.studio.StudioSettings
import com.vendsar.venos.studio.StudioSettingsHost
import com.vendsar.venos.studio.StudioHomePages
import com.vendsar.venos.studio.StudioHomePanel
import com.vendsar.venos.studio.StudioPreset
import com.vendsar.venos.studio.StudioPreviewOverlay
import com.vendsar.venos.studio.StudioPreviewTarget
import com.vendsar.venos.studio.StudioSection
import com.vendsar.venos.studio.LauncherBackup
import com.vendsar.venos.studio.keepStudioSurfaceTouches
import com.vendsar.venos.weather.CurrentWeather
import com.vendsar.venos.weather.PreviewWeatherEffects
import com.vendsar.venos.weather.WeatherCityDialog
import com.vendsar.venos.weather.WeatherPlace
import com.vendsar.venos.weather.WeatherSnapshot
import com.vendsar.venos.weather.deviceWeatherPlace
import com.vendsar.venos.weather.forecastWeather
import com.vendsar.venos.weather.hasCoarseLocation
import com.vendsar.venos.weather.hasFineLocation
import com.vendsar.venos.weather.hasRain
import com.vendsar.venos.weather.readWeatherSnapshot
import com.vendsar.venos.weather.saveWeatherSnapshot
import com.vendsar.venos.weather.weatherLocationPermissions
import com.vendsar.venos.widgets.AndroidWidgetPicker
import com.vendsar.venos.widgets.HomeWidgetHosting

class MainActivity : ComponentActivity() {
    internal class BankingLaunchState : ViewModel() {
        var pendingApp by mutableStateOf<LauncherApp?>(null)
    }

    private val bankingLaunchState by lazy { ViewModelProvider(this)[BankingLaunchState::class.java] }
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
    private var bankingStarting by mutableStateOf(false)
    private var waitingForBankingDeparture by mutableStateOf(false)
    private var entertainmentExitRequested by mutableStateOf(false)
    private val entertainmentExtras by lazy { EntertainmentExtras(this) }
    private var favorites by mutableStateOf<List<String>?>(null)
    private var drawerOpacity by mutableStateOf(.65f)
    private var smartOpacity by mutableStateOf(.65f)
    private var smartOrder by mutableStateOf(readSmartOrder(null))
    private var gridColumns by mutableStateOf(4)
    private var homePages by mutableStateOf(listOf(HomePage("home", blocks = HomeBlock.entries.toList())))
    private var homePageIndex by mutableIntStateOf(0)
    private var primaryHomePageId by mutableStateOf("home")
    private var homeRequests by mutableIntStateOf(0)
    private var autoHideDock by mutableStateOf(false)
    private val homeShortcuts get() = homePages[homePageIndex].slots
    private var homeFolders by mutableStateOf(emptyMap<String, HomeFolder>())
    private var palette by mutableStateOf(LauncherPalette.Default)
    private var automaticWeather by mutableStateOf(false)
    private var locationAllowed by mutableStateOf(false)
    private var calendarAllowed by mutableStateOf(false)
    private var effectiveWeatherPlace by mutableStateOf<WeatherPlace?>(null)
    private var weatherPlace by mutableStateOf<WeatherPlace?>(null)
    private var weather by mutableStateOf<CurrentWeather?>(null)
    private var weatherUpdatedAt by mutableStateOf<Long?>(null)
    private var refreshWeather by mutableIntStateOf(0)
    private var showQuickControls by mutableStateOf(true)
    private var compactHomeClock by mutableStateOf(false)
    private var weatherRefreshing by mutableStateOf(false)
    private var showHomeSummary by mutableStateOf(true)
    private var closeDrawerOnShortUp by mutableStateOf(true)
    private var groupAllDrawerApps by mutableStateOf(false)
    private var drawerFolders by mutableStateOf(DrawerFolders())
    private var weatherUnavailable by mutableStateOf(false)
    private var lastWeatherFetch: Long? = null
    private var lastWeatherPlace: WeatherPlace? = null
    private var developerMode by mutableStateOf<Boolean?>(null)
    private var atmospherePreview by mutableStateOf<WeatherEffect?>(null)
    private var resumed by mutableStateOf(false)
    private var focused by mutableStateOf(false)
    private val wallpapers by lazy { WallpaperManager.getInstance(this) }
    private val themeSource by lazy { WallpaperThemeSource(this) }
    private var themeMode by mutableStateOf(AdaptiveMode.Intelligent)
    private var customTheme by mutableStateOf<Int?>(null)
    private var wallpaperReference by mutableStateOf(false)
    private var themeRefresh: Job? = null
    private var themeImport: Job? = null
    private val wallpaperListener = WallpaperManager.OnColorsChangedListener { _, which ->
        if (which and WallpaperManager.FLAG_SYSTEM != 0) refreshTheme()
    }
    private val themeImagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            themeImport?.cancel()
            themeImport = lifecycleScope.launch {
                val aspect = wallpaperAspect()
                val reference = withContext(Dispatchers.IO) { themeSource.analyzeReference(uri, aspect) }
                if (reference == null) {
                    Toast.makeText(this@MainActivity, "Foto referensi tidak dapat digunakan.", Toast.LENGTH_SHORT).show()
                } else {
                    themeSource.saveReference(reference)
                    refreshTheme()
                }
            }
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

    private fun refreshTheme() {
        themeRefresh?.cancel()
        val mode = themeMode
        val custom = customTheme
        themeRefresh = lifecycleScope.launch {
            for (debounce in listOf(0L, 150L, 350L, 750L)) {
                delay(debounce)
                val (next, hasReference) = withContext(Dispatchers.IO) {
                    themeSource.load(mode, custom) to themeSource.hasImport()
                }
                if (next != null) {
                    palette = next
                    wallpaperReference = hasReference
                    return@launch
                }
            }
            palette = LauncherPalette.Default
            wallpaperReference = false
        }
    }

    private fun selectThemeMode(mode: AdaptiveMode) {
        themeMode = mode
        preferences.edit { putString("adaptive_mode", mode.name) }
        refreshTheme()
    }
    private var fullscreen by mutableStateOf(true)
    private var gestures by mutableStateOf(DefaultHomeGestures)
    private val preferences by lazy { getSharedPreferences("launcher", MODE_PRIVATE) }
    private var pendingBackup by mutableStateOf<Map<String, Any>?>(null)
    private var backupBusy by mutableStateOf(false)
    private val exportBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val snapshot = preferences.all + mapOf(
                "home_pages" to homePages.encodeHomePages(),
                "home_folders" to homeFolders.encodeHomeFolders(),
                "primary_home_page" to primaryHomePageId,
            )
            backupBusy = true
            lifecycleScope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = LauncherBackup.encode(snapshot)
                        requireNotNull(contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(json) }
                    }
                }
                backupBusy = false
                Toast.makeText(this@MainActivity, if (result.isSuccess) R.string.backup_saved else R.string.backup_export_failed, Toast.LENGTH_LONG).show()
            }
        }
    }
    private val importBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            backupBusy = true
            lifecycleScope.launch {
                pendingBackup = withContext(Dispatchers.IO) {
                    runCatching { requireNotNull(contentResolver.openInputStream(uri)).use(LauncherBackup::read) }.getOrNull()
                }
                backupBusy = false
                if (pendingBackup == null) Toast.makeText(this@MainActivity, R.string.backup_invalid, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun restoreBackup(values: Map<String, Any>) {
        backupBusy = true
        lifecycleScope.launch {
            val restored = withContext(Dispatchers.IO) { runCatching { LauncherBackup.restore(preferences, values) }.getOrDefault(false) }
            backupBusy = false
            pendingBackup = null
            Toast.makeText(this@MainActivity, if (restored) R.string.backup_restored else R.string.backup_restore_failed, Toast.LENGTH_LONG).show()
            if (restored) recreate()
        }
    }
    private val homeWidgets by lazy { HomeWidgetHosting(this, preferences) }
    private val entertainmentWidgets by lazy {
        HomeWidgetHosting(this, preferences, hostId = 1042, preferenceKey = "entertainment_widget",
            bindRequest = 6105, configureRequest = 6106)
    }
    private enum class LauncherScreen { Home, Drawer, Settings, Smart, Entertainment }
    private val localPlayer by lazy { LocalSmartPlayer(this) }
    private var preferredMusicApp by mutableStateOf<String?>(null)
    private var selectedMediaSession by mutableStateOf<MediaController?>(null)
    private var remoteTrack by mutableStateOf<SmartTrack?>(null)
    private var entertainmentAppKeys by mutableStateOf<List<String>?>(null)
    private var lastEntertainmentGameKey by mutableStateOf<String?>(null)
    private var mediaAccess by mutableStateOf(false)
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
            localPlayer.pick(uri)
        }
    }
    private val homeRequest =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }

    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        locationAllowed = hasCoarseLocation() || hasFineLocation()
        if (locationAllowed) enableAutomaticWeather()
        else Toast.makeText(this, "Izin lokasi belum diberikan. Kota manual tetap tersedia.", Toast.LENGTH_SHORT).show()
    }
    private val calendarPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        calendarAllowed = it
    }

    private fun requestAutomaticWeather() {
        if (hasFineLocation()) enableAutomaticWeather()
        else locationPermission.launch(weatherLocationPermissions())
    }

    private fun enableAutomaticWeather() {
        locationAllowed = true
        automaticWeather = true
        preferences.edit { putBoolean("weather_auto_location", true) }
        lastWeatherFetch = null
        refreshWeather++
        updateAtmospherePreview(null)
    }

    private fun disableAutomaticWeather() {
        automaticWeather = false
        preferences.edit { putBoolean("weather_auto_location", false) }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(VenosLanguage.activityContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState?.getBoolean("entertainment_active") ?: entertainmentExtras.active) {
            screen = LauncherScreen.Entertainment
        }
        if (savedInstanceState == null) handleEntertainmentIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        showHomeSummary = preferences.getBoolean("home_summary", true)
        showQuickControls = preferences.getBoolean("home_quick_controls", true)
        compactHomeClock = preferences.getBoolean("home_compact_clock", false)
        val legacyBlocks = homeBlocks(
            preferences.getString("home_block_order", null),
            preferences.getBoolean("home_android_widget_first", false),
        )
        closeDrawerOnShortUp = preferences.getBoolean("drawer_short_up", false)
        groupAllDrawerApps = preferences.getBoolean("drawer_group_all", false)
        drawerFolders = DrawerFolders.read(preferences.getString("drawer_folders", null))
        val stored = preferences.getString("favorites", null)
        favorites = stored?.split('|')?.filter(String::isNotEmpty)
        entertainmentAppKeys = preferences.getString("entertainment_apps", null)
            ?.split('|')?.filter(String::isNotEmpty)?.distinct()
        lastEntertainmentGameKey = preferences.getString("entertainment_last_game", null)
        homeFolders = parseHomeFolders(preferences.getString("home_folders", null))
        val legacySlots = preferences.getString("home_grid", null).orEmpty()
            .split('|').filter(String::isNotEmpty).take(MaxHomeSlots)
        homePages = decodeHomePages(preferences.getString("home_pages", null), HomePage("home", legacySlots, legacyBlocks))
        primaryHomePageId = homePages.primaryPageId(preferences.getString("primary_home_page", null))
        homePageIndex = homePages.indexOfFirst { it.id == primaryHomePageId }
        autoHideDock = preferences.getBoolean("auto_hide_dock", false)
        beatEnabled = preferences.getBoolean("beat_enabled", true)
        drawerOpacity = preferences.getFloat("drawer_opacity", .65f).coerceIn(.35f, .95f)
        smartOpacity = preferences.getFloat("smart_opacity", .65f).coerceIn(.35f, .95f)
        smartOrder = readSmartOrder(preferences.getString("smart_order", null))
        gridColumns = preferences.getInt("home_grid_columns", 4).coerceIn(3, 5)
        val migrated = homePages.map { page -> page.copy(slots = page.slots.arrangeWideFolders(gridColumns, homeFolders)) }
        if (migrated != homePages) saveHomePages(migrated)
        weatherPlace = WeatherPlace.decode(preferences.getString("weather_place", null))
        automaticWeather = preferences.getBoolean("weather_auto_location", weatherPlace == null)
        val savedAtmosphere = preferences.getString("atmosphere_preview_effect", null)
        atmospherePreview = PreviewWeatherEffects.firstOrNull { it.name == savedAtmosphere }
            ?: WeatherEffect.Rain.takeIf { savedAtmosphere == null && preferences.getBoolean("atmosphere_preview", false) }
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
            val palette = animateLauncherPalette(this@MainActivity.palette)
            CompositionLocalProvider(LocalLauncherPalette provides palette, LocalNotificationBadges provides badges) {
                MaterialTheme(
                    colorScheme = darkColorScheme(
                        primary = palette.primary,
                        onPrimary = palette.scrim,
                        secondaryContainer = palette.glass.copy(alpha = 1f),
                        onSecondaryContainer = palette.accent,
                    ),
                ) { VenOS() }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("entertainment_active", screen == LauncherScreen.Entertainment && !entertainmentExitRequested)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleEntertainmentIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            waitingForBankingDeparture = false
            returnToPrimaryHome()
        }
    }

    private fun returnToPrimaryHome() {
        if (screen == LauncherScreen.Entertainment) return
        screen = LauncherScreen.Home
        homeRequests++
    }

    private fun setPrimaryHomePage(id: String) {
        primaryHomePageId = homePages.primaryPageId(id)
        preferences.edit { putString("primary_home_page", primaryHomePageId) }
    }

    private fun handleEntertainmentIntent(intent: Intent) {
        if (entertainmentExtras.isTileToggle(intent)) {
            if (screen == LauncherScreen.Entertainment) {
                entertainmentExitRequested = true
            } else {
                screen = LauncherScreen.Entertainment
            }
            intent.action = null
        }
    }

    private fun updateDockAutoHide(enabled: Boolean) {
        autoHideDock = enabled
        preferences.edit { putBoolean("auto_hide_dock", enabled) }
    }

    private fun launch(app: LauncherApp) {
        launchApp(app, returnToHome = true)
    }

    private fun launchApp(app: LauncherApp, returnToHome: Boolean) {
        if (bankingStarting || waitingForBankingDeparture || bankingLaunchState.pendingApp != null) return
        if (app.component.packageName in setOf("com.bca.mybca.omni.android", "com.bca")) {
            // Let the originating dialog finish closing before changing system navigation.
            bankingLaunchState.pendingApp = app
            return
        }
        if (openLauncherApp(app) && returnToHome) screen = LauncherScreen.Home
    }

    private fun launchBankingApp(app: LauncherApp) {
        bankingStarting = true
        lifecycleScope.launch {
            var opened = false
            var completed = false
            try {
                val paused = NavigationService.pauseForBanking(this@MainActivity)
                updateNavigationBar()
                if (!paused) {
                    completed = true
                    Toast.makeText(this@MainActivity, R.string.banking_pause_failed, Toast.LENGTH_LONG).show()
                    return@launch
                }
                // Changing system navigation can briefly recreate or defocus the launcher.
                repeat(20) {
                    if (!resumed || !focused) delay(100)
                }
                completed = true
                if (!resumed || !focused) return@launch
                waitingForBankingDeparture = true
                opened = openLauncherApp(app)
                if (opened) {
                    screen = LauncherScreen.Home
                } else {
                    waitingForBankingDeparture = false
                }
            } finally {
                if (completed) bankingLaunchState.pendingApp = null
                if (completed && !opened && resumed && focused && !isInMultiWindowMode) {
                    NavigationService.resumeAfterBanking(this@MainActivity)
                    updateNavigationBar()
                }
                bankingStarting = false
            }
        }
    }

    private fun openLauncherApp(app: LauncherApp): Boolean {
        val opened = if (app.user != null) {
            runCatching {
                launcherApps.startMainActivity(app.component, app.user, null, null)
            }.isSuccess
        } else open(Intent.makeMainActivity(app.component))
        if (!opened) {
            Toast.makeText(this, "Aplikasi atau profilnya belum bisa dibuka.", Toast.LENGTH_SHORT).show()
        }
        return opened
    }

    private fun saveFavorites(apps: List<LauncherApp>) {
        favorites = apps.map { it.key }
        preferences.edit {
            putString("favorites", favorites.orEmpty().joinToString("|"))
        }
    }

    private fun missingHomeApps(): List<String> {
        val available = apps.mapTo(hashSetOf(), LauncherApp::key)
        val standalone = homePages.flatMap(HomePage::slots).filter { it != EmptyHomeSlot && it !in homeFolders }
        return (standalone + homeFolders.values.flatMap(HomeFolder::apps)).distinct().filterNot { it in available }
    }

    private fun saveHomePages(pages: List<HomePage>, folders: Map<String, HomeFolder> = homeFolders) {
        homePages = pages
        homeFolders = folders
        primaryHomePageId = pages.primaryPageId(primaryHomePageId)
        preferences.edit {
            putString("primary_home_page", primaryHomePageId)
            putString("home_pages", pages.encodeHomePages())
            putString("home_folders", folders.encodeHomeFolders())
        }
    }

    private fun arrangement(page: HomePage): HomeArrangement =
        HomeArrangement(page.slots, homeFolders.filterKeys { it in page.slots })

    private fun saveHomeArrangement(updated: HomeArrangement, index: Int = homePageIndex) {
        val previous = homePages[index]
        val pages = homePages.mapIndexed { i, page -> if (i == index) page.copy(slots = updated.slots) else page }
        saveHomePages(pages, (homeFolders - previous.slots.toSet()) + updated.folders)
    }

    private fun removeHomeApps(keys: List<String>) {
        val updated = homePages.map { page -> keys.fold(arrangement(page)) { state, key -> state.withoutApp(key) } }
        saveHomePages(homePages.zip(updated) { page, result -> page.copy(slots = result.slots) },
            updated.flatMap { it.folders.entries }.associate { it.toPair() })
    }

    private fun toggleHomeApp(app: LauncherApp) {
        if (homePages.any { app.key in it.slots } || homeFolders.values.any { app.key in it.apps }) {
            removeHomeApps(listOf(app.key))
        } else {
            val current = arrangement(homePages[homePageIndex])
            val free = current.slots.gridPlacement(gridColumns, current.folders).firstFree(wide = false)
            if (free != null) saveHomeArrangement(current.copy(slots = current.slots.setHomeSlot(free, app.key)))
        }
    }

    private fun updateFolderLayout(pageIndex: Int, slot: Int, folder: HomeFolder) {
        val page = homePages.getOrNull(pageIndex) ?: return
        val id = page.slots.getOrNull(slot) ?: return
        if (id !in homeFolders) return
        val updatedFolders = homeFolders + (id to folder)
        val slots = if (!folder.isWide || slot in page.slots.gridPlacement(gridColumns, updatedFolders).anchors) {
            page.slots
        } else page.slots.relocateWideFolder(slot, gridColumns, updatedFolders)
        if (slots == null) {
            Toast.makeText(this, "Sediakan blok kosong 2×2 untuk folder ini.", Toast.LENGTH_SHORT).show()
            return
        }
        saveHomePages(homePages.mapIndexed { index, item ->
            if (index == pageIndex) item.copy(slots = slots) else item
        }, updatedFolders)
    }

    override fun onStart() {
        super.onStart()
        homeWidgets.start()
        entertainmentWidgets.start()
        launcherApps.registerCallback(launcherPackages, Handler(Looper.getMainLooper()))
        wallpapers.addOnColorsChangedListener(wallpaperListener, Handler(Looper.getMainLooper()))
        customTheme = if (preferences.contains("adaptive_custom")) preferences.getInt("adaptive_custom", 0) else null
        themeMode = AdaptiveMode.entries.firstOrNull { it.name == preferences.getString("adaptive_mode", null) }
            ?: AdaptiveMode.Intelligent
        refreshTheme()
    }

    override fun onStop() {
        launcherApps.unregisterCallback(launcherPackages)
        entertainmentWidgets.stop()
        homeWidgets.stop()
        wallpapers.removeOnColorsChangedListener(wallpaperListener)
        themeRefresh?.cancel()
        super.onStop()
    }

    override fun onPause() {
        resumed = false
        waitingForBankingDeparture = false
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
        locationAllowed = hasCoarseLocation() || hasFineLocation()
        calendarAllowed = canReadAgenda()
        mediaAccess = mediaAccessAllowed()
        preferredMusicApp = preferredMediaPackage
        if (mediaAccess) runCatching {
            android.service.notification.NotificationListenerService.requestRebind(
                android.content.ComponentName(this, MediaAccessService::class.java),
            )
        }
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
        localPlayer.release()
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

    private fun updateWeatherPlace(place: WeatherPlace?) {
        disableAutomaticWeather()
        if (weatherPlace == place) return
        weather = null
        weatherUnavailable = false
        lastWeatherFetch = null
        weatherPlace = place
        preferences.edit { putString("weather_place", place?.encode()) }
        if (atmospherePreview != null) updateAtmospherePreview(null)
    }

    private fun updateAtmospherePreview(effect: WeatherEffect?) {
        atmospherePreview = effect
        preferences.edit {
            putString("atmosphere_preview_effect", effect?.name)
            remove("atmosphere_preview")
        }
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

    private fun runNavigation(action: Int) {
        if (!hasWindowFocus()) return
        val service = NavigationService.connected.takeIf { NavigationService.hasConsent(this) }
        val label = SystemNavigationAction.entries.firstOrNull { it.action == action }?.label ?: "Aksi navigasi"
        if (service?.performLoggedAction(action, "VenOS · $label") == true) return
        if (service == null) NavigationLog.record(this, "VenOS · $label · layanan belum terhubung", failure = true)
        message = if (service == null) "Aktifkan navigasi VenOS di Smart Space → Pengaturan."
            else "Aksi ini belum tersedia di HyperOS."
        Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
    }

    // Interim adapter for Studio. Each slice moves to its state holder (docs/MAINACTIVITY_SPLIT.md, units 3–6).
    private val studioHost = object : StudioSettingsHost {
        private val a = this@MainActivity
        override val palette get() = a.palette
        override val occupiedHomeSlots get() = a.homeShortcuts.count { it != EmptyHomeSlot }

        override val androidWidgetAdded get() = a.homeWidgets.added
        override fun removeAndroidWidget() = a.homeWidgets.remove()
        override val showQuickControls get() = a.showQuickControls
        override fun setShowQuickControls(show: Boolean) {
            a.showQuickControls = show
            a.preferences.edit { putBoolean("home_quick_controls", show) }
        }

        override val backupBusy get() = a.backupBusy
        override fun startBackupExport() = a.exportBackup.launch("VenOS-${java.time.LocalDate.now()}.json")
        override fun startBackupImport() =
            a.importBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))

        override val closeDrawerOnShortUp get() = a.closeDrawerOnShortUp
        override fun setCloseDrawerOnShortUp(enabled: Boolean) {
            a.closeDrawerOnShortUp = enabled
            a.preferences.edit { putBoolean("drawer_short_up", enabled) }
        }
        override val drawerOpacity get() = a.drawerOpacity
        override fun updateDrawerOpacity(value: Float) { a.drawerOpacity = value }
        override fun saveDrawerOpacity() = a.preferences.edit { putFloat("drawer_opacity", a.drawerOpacity) }
        override val smartOpacity get() = a.smartOpacity
        override fun updateSmartOpacity(value: Float) { a.smartOpacity = value }
        override fun saveSmartOpacity() = a.preferences.edit { putFloat("smart_opacity", a.smartOpacity) }
        override val themeMode get() = a.themeMode
        override val customTheme get() = a.customTheme
        override val wallpaperReference get() = a.wallpaperReference
        override fun selectThemeMode(mode: AdaptiveMode) = a.selectThemeMode(mode)
        override fun setCustomTheme(color: Int) {
            a.customTheme = color
            a.preferences.edit { putInt("adaptive_custom", color) }
            a.selectThemeMode(AdaptiveMode.Custom)
        }
        override fun importThemeImage() = a.themeImagePicker.launch("image/*")
        override fun clearThemeImage() {
            a.themeImport?.cancel()
            a.themeSource.clearImport()
            a.refreshTheme()
        }

        override val compactHomeClock get() = a.compactHomeClock
        override fun setCompactHomeClock(enabled: Boolean) {
            a.compactHomeClock = enabled
            a.preferences.edit { putBoolean("home_compact_clock", enabled) }
        }
        override val showHomeSummary get() = a.showHomeSummary
        override fun setShowHomeSummary(show: Boolean) {
            a.showHomeSummary = show
            a.preferences.edit { putBoolean("home_summary", show) }
        }
        override val autoHideDock get() = a.autoHideDock
        override fun updateDockAutoHide(enabled: Boolean) = a.updateDockAutoHide(enabled)
        override val gridColumns get() = a.gridColumns
        override fun changeGridColumns(columns: Int) {
            val updated = a.homePages.map { page -> page.copy(slots = page.slots.arrangeWideFolders(columns, a.homeFolders)) }
            val fits = a.homePages.indices.all { index ->
                val old = a.homePages[index].slots.gridPlacement(a.gridColumns, a.homeFolders).anchors.size
                updated[index].slots.gridPlacement(columns, a.homeFolders).anchors.size >= old
            }
            if (fits) {
                a.gridColumns = columns
                a.saveHomePages(updated)
                a.preferences.edit { putInt("home_grid_columns", columns) }
            } else Toast.makeText(a, "Kisi ini tidak cukup untuk folder 2×2.", Toast.LENGTH_SHORT).show()
        }
        override val canCleanUpShortcuts get() = a.appsLoaded && a.missingHomeApps().isNotEmpty()
        override fun cleanUpShortcuts() = a.removeHomeApps(a.missingHomeApps())

        override val automaticWeather get() = a.automaticWeather
        override val locationAllowed get() = a.locationAllowed
        override val weatherPlace get() = a.weatherPlace
        override val effectiveWeatherPlace get() = a.effectiveWeatherPlace
        override val weatherUnavailable get() = a.weatherUnavailable
        override val weather get() = a.weather
        override val atmospherePreview get() = a.atmospherePreview
        override fun requestAutomaticWeather() = a.requestAutomaticWeather()
        override fun disableAutomaticWeather() = a.disableAutomaticWeather()
        override fun updateWeatherPlace(place: WeatherPlace?) = a.updateWeatherPlace(place)
        override fun updateAtmospherePreview(effect: WeatherEffect?) = a.updateAtmospherePreview(effect)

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

    @Composable
    private fun VenOS() {
        pendingBackup?.let { backup ->
            AlertDialog(
                onDismissRequest = { if (!backupBusy) pendingBackup = null },
                title = { Text(stringResource(R.string.backup_import)) },
                text = { Text(stringResource(R.string.backup_confirm)) },
                confirmButton = {
                    TextButton(onClick = { restoreBackup(backup) }, enabled = !backupBusy) {
                        Text(stringResource(R.string.backup_restore_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingBackup = null }, enabled = !backupBusy) {
                        Text(stringResource(R.string.backup_cancel))
                    }
                },
            )
        }
        var drag by remember { mutableStateOf<ShortcutDrag?>(null) }
        val pageGridBounds = remember { mutableStateMapOf<String, Rect>() }
        var cityPicker by rememberSaveable { mutableStateOf(false) }
        var controlCenterOpen by rememberSaveable { mutableStateOf(false) }
        var widgetPicker by remember { mutableStateOf(false) }
        var widgetPickerApp by remember { mutableStateOf<LauncherApp?>(null) }
        val appWidgetProviders = remember(apps, resumed) { homeWidgets.providers() }
        val musicWidgetProviders = appWidgetProviders.filter {
            it.provider.packageName == YouTubeMusicPackage && it.profile == android.os.Process.myUserHandle()
        }
        var musicWidgetPicker by rememberSaveable { mutableStateOf(false) }
        var entertainmentPlayback by remember { mutableStateOf<EntertainmentPlayback?>(null) }
        var entertainmentController by remember { mutableStateOf<MediaController?>(null) }
        val entertainmentActive = screen == LauncherScreen.Entertainment
        var gameUsage by remember { mutableStateOf<GameUsage>(GameUsage.Loading) }
        val usagePackages = remember(apps) {
            apps.asSequence().filter { it.profileSerial == null && it.isEntertainmentGame() }
                .map { it.component.packageName }.toSet()
        }
        LaunchedEffect(resumed, entertainmentActive, usagePackages) {
            if (!resumed) return@LaunchedEffect
            do {
                gameUsage = withContext(Dispatchers.IO) {
                    GameUsageHistory.refresh(applicationContext, usagePackages)
                }
                if (!entertainmentActive) break
                delay(60_000)
            } while (true)
        }
        val primaryEntertainmentApps = remember(apps) { apps.primaryApps() }
        var statsExtraPackages by remember {
            mutableStateOf(preferences.getStringSet("entertainment_stats_extra_apps", emptySet()).orEmpty().toSet())
        }
        val statsCategories = remember(primaryEntertainmentApps, statsExtraPackages) {
            primaryEntertainmentApps.entertainmentCategories(statsExtraPackages)
        }
        val musicUsagePackages = remember(statsCategories) {
            statsCategories.filterValues { it == EntertainmentCategory.Music }.keys
        }
        var musicBackground by remember { mutableStateOf<MusicBackgroundUsage>(MusicBackgroundUsage.Loading) }
        LaunchedEffect(resumed, entertainmentActive, musicUsagePackages) {
            if (!resumed) return@LaunchedEffect
            do {
                musicBackground = withContext(Dispatchers.IO) {
                    MusicBackgroundHistory.refresh(applicationContext, musicUsagePackages)
                }
                if (!entertainmentActive) break
                delay(60_000)
            } while (true)
        }
        var entertainmentUsage by remember { mutableStateOf<GameUsage>(GameUsage.Loading) }
        var listening by remember { mutableStateOf<List<MusicListeningSlice>?>(null) }
        LaunchedEffect(resumed, entertainmentActive, statsCategories) {
            if (!resumed || !entertainmentActive) return@LaunchedEffect
            while (true) {
                entertainmentUsage = withContext(Dispatchers.IO) {
                    GameUsageHistory.refresh(applicationContext, statsCategories.keys, entertainment = true)
                }
                delay(60_000)
            }
        }
        LaunchedEffect(resumed, entertainmentActive) {
            if (!resumed || !entertainmentActive) return@LaunchedEffect
            while (true) {
                listening = withContext(Dispatchers.IO) {
                    runCatching { MusicListeningHistory.read(applicationContext) }.getOrNull()
                }
                delay(10_000)
            }
        }
        LaunchedEffect(entertainmentActive) { entertainmentExtras.setActive(entertainmentActive) }
        LaunchedEffect(resumed) {
            if (resumed) entertainmentExtras.restoreLegacyDeviceSettings()
        }
        fun openEntertainmentMode() {
            if (screen == LauncherScreen.Home || screen == LauncherScreen.Drawer) {
                screen = LauncherScreen.Entertainment
            }
        }
        fun refreshEntertainmentPlayback(controller: MediaController?) {
            entertainmentPlayback = controller?.entertainmentPlayback(entertainmentPlayback)
        }
        LaunchedEffect(entertainmentActive, resumed, mediaAccess) {
            if (!entertainmentActive || !resumed) return@LaunchedEffect
            while (true) {
                val controller = youtubeMusicController()
                if (controller?.sessionToken != entertainmentController?.sessionToken) entertainmentController = controller
                refreshEntertainmentPlayback(controller)
                delay(1_000)
            }
        }
        DisposableEffect(entertainmentActive, resumed, entertainmentController) {
            val controller = entertainmentController
            if (!entertainmentActive || !resumed || controller == null) return@DisposableEffect onDispose { }
            val callback = object : MediaController.Callback() {
                private fun refresh() {
                    if (entertainmentController?.sessionToken == controller.sessionToken) refreshEntertainmentPlayback(controller)
                }
                override fun onMetadataChanged(metadata: android.media.MediaMetadata?) = refresh()
                override fun onPlaybackStateChanged(state: android.media.session.PlaybackState?) = refresh()
                override fun onQueueChanged(queue: MutableList<android.media.session.MediaSession.QueueItem>?) = refresh()
                override fun onSessionDestroyed() {
                    if (entertainmentController?.sessionToken == controller.sessionToken) {
                        entertainmentController = null
                        refreshEntertainmentPlayback(null)
                    }
                }
            }
            controller.registerCallback(callback)
            onDispose { controller.unregisterCallback(callback) }
        }
        fun withEntertainmentMusic(action: (MediaController, EntertainmentPlayback) -> Boolean) {
            val controller = youtubeMusicController()
            val completed = controller != null && controller.sessionToken == entertainmentPlayback?.token &&
                runCatching { action(controller, controller.entertainmentPlayback(entertainmentPlayback)) }.getOrDefault(false)
            if (!completed) Toast.makeText(this, "Kontrol YouTube Music saat ini tidak tersedia.", Toast.LENGTH_SHORT).show()
            refreshEntertainmentPlayback(youtubeMusicController())
        }
        fun widgetsForApp(app: LauncherApp) = appWidgetProviders.filter {
            it.provider.packageName == app.component.packageName &&
                it.profile == (app.user ?: android.os.Process.myUserHandle())
        }
        val canPickAppWidget: (LauncherApp) -> Boolean = { widgetsForApp(it).isNotEmpty() }
        val pickAppWidget: (LauncherApp) -> Unit = { app ->
            widgetPickerApp = app
            widgetPicker = true
        }

        var weatherDetailsRequested by remember { mutableStateOf(false) }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(resumed, automaticWeather, locationAllowed, weatherPlace, refreshWeather) {
            if (!resumed) return@LaunchedEffect
            val refreshInterval = 15 * 60 * 1000L
            var snapshot = preferences.readWeatherSnapshot()
            while (true) {
                val allowAutomatic = automaticWeather && locationAllowed
                val cachedPlace = snapshot?.place?.takeIf {
                    allowAutomatic && it.automatic
                }
                val fallback = cachedPlace ?: weatherPlace
                if (fallback != null && effectiveWeatherPlace == null) {
                    effectiveWeatherPlace = fallback
                    weather = snapshot?.takeIf { it.matches(fallback) }?.current
                    weatherUpdatedAt = snapshot?.takeIf { it.matches(fallback) }?.updatedAt
                }
                val automaticPlace = if (allowAutomatic) deviceWeatherPlace(cachedPlace) else null
                val place = automaticPlace ?: fallback
                effectiveWeatherPlace = place
                if (place == null) {
                    weather = null
                    weatherUpdatedAt = null
                    weatherUnavailable = allowAutomatic
                    if (!allowAutomatic) break
                    delay(60_000)
                    continue
                }
                if (lastWeatherPlace != place) {
                    lastWeatherPlace = place
                    lastWeatherFetch = null
                    weather = snapshot?.takeIf { it.matches(place) }?.current
                    weatherUpdatedAt = snapshot?.takeIf { it.matches(place) }?.updatedAt
                }
                val elapsed = lastWeatherFetch?.let { SystemClock.elapsedRealtime() - it } ?: refreshInterval
                val slotExpired = weather?.bmkgForecast?.let {
                    it.expiresAt.toEpochMilli() <= System.currentTimeMillis()
                } == true
                if (elapsed >= refreshInterval || slotExpired) {
                    weatherRefreshing = true
                    val result = try {
                        withContext(Dispatchers.IO) { runCatching { forecastWeather(place) } }
                    } finally {
                        weatherRefreshing = false
                    }
                    weatherUnavailable = result.isFailure
                    result.exceptionOrNull()?.let {
                        android.util.Log.d("VenOSWeather", "Prakiraan gagal: " + it.javaClass.simpleName)
                    }
                    result.getOrNull()?.let { current ->
                        val resolvedPlace = current.bmkgCode?.let { place.copy(countryCode = "ID", bmkgCode = it) } ?: place
                        val updated = WeatherSnapshot(resolvedPlace, current, System.currentTimeMillis())
                        preferences.saveWeatherSnapshot(updated)
                        snapshot = updated
                        weather = current
                        weatherUpdatedAt = updated.updatedAt
                        lastWeatherFetch = SystemClock.elapsedRealtime()
                    }
                }
                val retry = weatherUnavailable || (allowAutomatic && automaticPlace == null)
                val untilExpiry = weather?.bmkgForecast?.expiresAt?.toEpochMilli()?.minus(System.currentTimeMillis())
                val untilRefresh = lastWeatherFetch?.let { refreshInterval - (SystemClock.elapsedRealtime() - it) }
                    ?: refreshInterval
                delay(if (retry) 60_000 else minOf(untilRefresh, untilExpiry ?: refreshInterval).coerceAtLeast(1_000))
            }
        }
        LaunchedEffect(resumed, mediaAccess, preferredMusicApp) {
            if (!resumed || !mediaAccess) {
                selectedMediaSession = null
                remoteTrack = null
                return@LaunchedEffect
            }
            while (true) {
                selectedMediaSession = activeMediaController()
                remoteTrack = selectedMediaSession?.track()
                delay(2_000)
            }
        }
        val homePager = rememberPagerState(initialPage = homePageIndex) { homePages.size }
        var dockRevealed by remember { mutableStateOf(false) }
        var handledHomeRequest by remember { mutableIntStateOf(0) }
        val homeScope = rememberCoroutineScope()
        val homeWidthPx = remember { mutableIntStateOf(1) }
        var pagerDrag by remember { mutableStateOf(0f) }
        var pagerDragRequest by remember { mutableIntStateOf(0) }
        var pageSwipeInProgress by remember { mutableStateOf(false) }
        var pagerRelease by remember { mutableStateOf(false) }
        fun goToPage(index: Int) {
            homeScope.launch {
                homePager.animateScrollToPage(index.coerceIn(homePages.indices))
            }
        }
        LaunchedEffect(homeRequests) {
            if (handledHomeRequest != homeRequests) {
                handledHomeRequest = homeRequests
                dockRevealed = false
                drag = null
                controlCenterOpen = false
                goToPage(homePages.indexOfFirst { it.id == primaryHomePageId })
            }
        }
        LaunchedEffect(resumed, screen, autoHideDock) {
            if (!resumed || screen != LauncherScreen.Home || !autoHideDock) dockRevealed = false
        }
        LaunchedEffect(homePager.settledPage, pageSwipeInProgress, homePager.isScrollInProgress) {
            if (!pageSwipeInProgress && !homePager.isScrollInProgress) {
                homePageIndex = homePager.settledPage.coerceIn(homePages.indices)
            }
        }
        val localSelected = preferredMusicApp == null && localPlayer.track != null &&
            (localPlayer.track?.playing == true || selectedMediaSession == null)
        fun updateShortcutDrag(update: ShortcutDrag?) {
            if (drag == null && update != null) keyboard?.hide()
            drag = update
        }
        fun finishShortcutDrag(drop: ShortcutDrag) {
            if (homePager.isScrollInProgress) return
            val key = drop.app.key
            val target = previewSlot(drop, pageGridBounds[homePages[homePageIndex].id] ?: Rect.Zero, gridColumns, homeShortcuts, homeFolders)
            if (target == null) {
                Toast.makeText(this@MainActivity, "Kisi Home penuh", Toast.LENGTH_SHORT).show()
                return
            }
            val current = arrangement(homePages[homePageIndex])
            if (current.slots.getOrNull(target) == key || current.folders[current.slots.getOrNull(target)]?.apps?.contains(key) == true) return
            val updated = homePages.mapIndexed { index, page ->
                val data = arrangement(page)
                if (index == homePageIndex) data.drop(key, target) { "folder:" + java.util.UUID.randomUUID() }
                else data.withoutApp(key)
            }
            saveHomePages(homePages.zip(updated) { page, result -> page.copy(slots = result.slots) },
                updated.flatMap { it.folders.entries }.associate { it.toPair() })
            screen = LauncherScreen.Home
        }
        val dock = favorites?.let { keys -> keys.mapNotNull { key -> apps.find { it.key == key } } }
            ?: defaultDock(apps)
        val indexed = remember(apps) { apps.associateBy(LauncherApp::key) }
        val grid = homePages.flatMap(HomePage::slots).mapNotNull(indexed::get) + homeFolders.values.flatMap { folder -> folder.apps.mapNotNull(indexed::get) }
        val navigationConnected = NavigationService.connected != null
        val pendingBank = bankingLaunchState.pendingApp
        LaunchedEffect(resumed, focused, screen, bankingStarting, waitingForBankingDeparture, pendingBank) {
            if (resumed && focused && !bankingStarting && pendingBank != null) {
                launchBankingApp(pendingBank)
                return@LaunchedEffect
            }
            if (resumed && focused && screen == LauncherScreen.Home && !bankingStarting &&
                !waitingForBankingDeparture && !isInMultiWindowMode && NavigationService.isBankingPaused(this@MainActivity)
            ) {
                val restored = NavigationService.resumeAfterBanking(this@MainActivity)
                updateNavigationBar()
                if (!restored) Toast.makeText(this@MainActivity, R.string.banking_resume_failed, Toast.LENGTH_LONG).show()
            }
        }
        LaunchedEffect(resumed, navigationConnected) {
            if (resumed) {
                updateNavigationBar()
                NavigationRecoveryJob.updateSchedule(this@MainActivity)
                if (!navigationConnected) NavigationService.recoverIfNeeded(this@MainActivity, "Home")
            }
        }
        LaunchedEffect(screen, resumed, focused, cityPicker) {
            NavigationService.setLauncherVisibility(
                foreground = resumed,
                homeVisible = resumed && focused && (screen == LauncherScreen.Home || screen == LauncherScreen.Entertainment) && !cityPicker,
                onHome = ::returnToPrimaryHome,
            )
        }
        LaunchedEffect(screen, resumed) {
            PlaybackBeatService.setSmartSpaceVisible(resumed && screen == LauncherScreen.Smart)
        }
        LaunchedEffect(fullscreen, screen) { updateNavigationBar() }
        LaunchedEffect(screen) {
            if (screen != LauncherScreen.Drawer) drag = null
        }
        val drawerScope = rememberCoroutineScope()
        val drawerMotion = remember(drawerScope) { DrawerMotion(drawerScope) }
        var drawerHeight by remember { mutableIntStateOf(1) }
        var drawerSide by remember { mutableIntStateOf(0) }
        val drawerOpen = screen == LauncherScreen.Drawer
        val dropPageEdge = with(LocalDensity.current) { 32.dp.toPx() }
        val dragPageOffset = if (drawerOpen) when {
            drag?.position?.x?.let { it <= dropPageEdge } == true -> -1
            drag?.position?.x?.let { it >= homeWidthPx.intValue - dropPageEdge } == true -> 1
            else -> 0
        } else 0
        LaunchedEffect(dragPageOffset, homePageIndex) {
            if (dragPageOffset == 0) return@LaunchedEffect
            val target = homePageIndex + dragPageOffset
            if (target in homePages.indices) {
                delay(450)
                goToPage(target)
            }
        }
        val drawerShowing by remember(drawerMotion) { derivedStateOf { drawerMotion.position > 0f } }
        val drawerAtRestOpen by remember(drawerMotion) { derivedStateOf { drawerMotion.position == 1f } }
        val drawerVisible = drawerOpen || drawerShowing

        fun settleDrawer(position: Float, velocity: Float) {
            val open = drawerShouldOpen(position, velocity)
            screen = if (open) LauncherScreen.Drawer else LauncherScreen.Home
            drawerMotion.settle(open, velocity, drawerHeight)
        }

        LaunchedEffect(drawerOpen) {
            requestDrawerRefreshRate(drawerOpen)
            drawerMotion.settle(drawerOpen)
            if (!drawerOpen) keyboard?.hide()
        }
        LaunchedEffect(drawerVisible, drawerOpen, drawerAtRestOpen) {
            if (!drawerVisible || (drawerOpen && drawerAtRestOpen && !drawerMotion.dragging)) drawerSide = 0
        }

        var studioDrag by remember { mutableStateOf<Float?>(null) }
        var studioFromSmart by remember { mutableStateOf(false) }
        var studioOverHome by remember { mutableStateOf(false) }
        var homeSettingsExpanded by remember { mutableStateOf(false) }
        var homePagesExpanded by remember { mutableStateOf(false) }
        var studioSection by rememberSaveable { mutableStateOf<StudioSection?>(null) }
        var studioPreview by rememberSaveable { mutableStateOf<StudioPreviewTarget?>(null) }
        val studioOpen = screen == LauncherScreen.Settings
        val studioHaptic = LocalHapticFeedback.current
        fun openStudio(fromSmart: Boolean, overHome: Boolean = false) {
            if (screen != LauncherScreen.Settings) {
                studioHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            studioFromSmart = fromSmart
            studioOverHome = overHome
            homeSettingsExpanded = false
            homePagesExpanded = false
            studioSection = null
            studioPreview = null
            screen = LauncherScreen.Settings
        }
        fun closeStudio() {
            screen = if (studioFromSmart) LauncherScreen.Smart else LauncherScreen.Home
        }
        BackHandler(enabled = screen != LauncherScreen.Home && !entertainmentActive) {
            drag = null
            if (studioOpen && studioPreview != null) studioPreview = null
            else if (studioOpen && studioOverHome && homeSettingsExpanded) homeSettingsExpanded = false
            else if (studioOpen && studioOverHome && homePagesExpanded) homePagesExpanded = false
            else if (studioOpen) closeStudio()
            else screen = LauncherScreen.Home
        }
        var entertainmentBackProgress by remember { mutableStateOf<Float?>(null) }
        val closingEntertainment = entertainmentActive && entertainmentExitRequested
        val entertainmentOffset = remember { Animatable(if (entertainmentActive) 0f else 1f) }
        val entertainmentCoversHome by remember(entertainmentActive) {
            derivedStateOf { entertainmentActive && entertainmentOffset.value <= 0f }
        }
        val gestureProgress = entertainmentBackProgress.takeUnless { closingEntertainment }
        LaunchedEffect(entertainmentActive, closingEntertainment, gestureProgress) {
            when {
                closingEntertainment -> {
                    entertainmentOffset.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
                    // Keep Home and device restoration out of the exit animation.
                    entertainmentBackProgress = null
                    entertainmentExitRequested = false
                    screen = LauncherScreen.Home
                }
                !entertainmentActive -> entertainmentOffset.snapTo(1f)
                gestureProgress != null -> entertainmentOffset.snapTo(gestureProgress)
                else -> entertainmentOffset.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
            }
        }
        val preview = studioPreview.takeIf { studioOpen }
        val studioPosition = animateFloatAsState(
            targetValue = studioDrag ?: if (studioOpen && preview == null) 1f else 0f,
            animationSpec = if (studioDrag != null) snap()
                else tween(if (studioOpen) 310 else 240, easing = FastOutSlowInEasing),
            label = "Posisi Studio",
        )
        val studioAnimatingOrVisible by remember(studioPosition) { derivedStateOf { studioPosition.value > 0f } }
        val studioAtRestOpen by remember(studioPosition) { derivedStateOf { studioPosition.value == 1f } }
        val studioVisible = studioOpen || studioDrag != null || studioAnimatingOrVisible
        val previewDrawerPosition by animateFloatAsState(
            if (preview == StudioPreviewTarget.Drawer) 1f else 0f,
            animationSpec = tween(240, easing = FastOutSlowInEasing),
            label = "Posisi pratinjau laci",
        )
        val showStudioControls = studioVisible && (preview == null || studioAnimatingOrVisible)
        val showHomeStudio = showStudioControls && studioOverHome
        val editingHome = studioOpen && preview == null && showHomeStudio && studioAtRestOpen
        val editBoard = remember(editingHome) { HomeEditBoard() }
        val expandedHomeScale by animateFloatAsState(
            if (homeSettingsExpanded) 1f else if (homePagesExpanded) .36f else 0f,
            tween(240, easing = FastOutSlowInEasing), label = "Ruang alat Edit Home",
        )
        fun removeHomeWidget(block: HomeBlock) {
            when (block) {
                HomeBlock.Summary -> {
                    showHomeSummary = false
                    preferences.edit { putBoolean("home_summary", false) }
                }
                HomeBlock.Controls -> {
                    showQuickControls = false
                    preferences.edit { putBoolean("home_quick_controls", false) }
                }
                HomeBlock.Android -> homeWidgets.remove()
                HomeBlock.Apps -> Unit
            }
        }
        val directWidgetBoard = remember { HomeEditBoard() }
        var widgetDragOrigin by remember { mutableStateOf<Int?>(null) }
        var widgetEdgePage by remember { mutableStateOf<Int?>(null) }
        val widgetMoving = directWidgetBoard.drag?.source is HomeEditTarget.Block
        LaunchedEffect(widgetMoving) {
            if (widgetMoving) widgetDragOrigin = homePageIndex
            else {
                val origin = widgetDragOrigin
                if (widgetEdgePage != null && origin != null) goToPage(origin)
                widgetDragOrigin = null
                widgetEdgePage = null
                directWidgetBoard.edgeDropPage = null
            }
        }
        val widgetEdgeDirection = if (widgetMoving) when {
            (directWidgetBoard.drag?.position?.x ?: Float.MAX_VALUE) < dropPageEdge -> -1
            (directWidgetBoard.drag?.position?.x ?: 0f) > homeWidthPx.intValue - dropPageEdge -> 1
            else -> 0
        } else 0
        LaunchedEffect(widgetEdgeDirection, widgetDragOrigin, homePageIndex) {
            val origin = widgetDragOrigin ?: return@LaunchedEffect
            val target = homePageIndex + widgetEdgeDirection
            if (widgetEdgeDirection != 0 && target in homePages.indices && abs(target - origin) <= 1) {
                delay(450)
                widgetEdgePage = target.takeIf { it != origin }
                directWidgetBoard.edgeDropPage = widgetEdgePage
                goToPage(target)
            }
        }
        var homeFooterHeight by remember { mutableIntStateOf(0) }
        val footerHeight = with(LocalDensity.current) { homeFooterHeight.toDp() }
        val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        var smartDrag by remember { mutableStateOf<Float?>(null) }
        val smartOpen = screen == LauncherScreen.Smart
        val smartPosition by animateFloatAsState(
            targetValue = smartDrag ?: if (smartOpen || preview == StudioPreviewTarget.Smart ||
                (studioFromSmart && showStudioControls)
            ) 1f else 0f,
            animationSpec = if (smartDrag != null) snap() else tween(285, easing = FastOutSlowInEasing),
            label = "Posisi Smart Space",
        )
        val smartVisible = smartOpen || smartDrag != null || smartPosition > 0f

        Box(Modifier.fillMaxSize().onSizeChanged { drawerHeight = it.height }.clipToBounds()
            .homeEditPinch(
                enabled = screen == LauncherScreen.Home && resumed && focused && !drawerVisible &&
                    !cityPicker && !widgetPicker && !smartVisible && !studioVisible && drag == null,
                onProgress = { progress ->
                    if (progress != null) {
                        if (studioDrag == null) {
                            studioOverHome = true
                            homeSettingsExpanded = false
                            homePagesExpanded = false
                        }
                    }
                    studioDrag = progress
                },
                onCommit = { openStudio(false, overHome = true) },
            ),
        ) {
            if (showHomeStudio) {
                Box(
                    Modifier.matchParentSize().drawBehind {
                        drawRect(Color.Black.copy(alpha = .34f * studioPosition.value))
                    }.then(
                        if (editingHome) Modifier.clickable(
                            interactionSource = null, indication = null, onClick = ::closeStudio,
                        ).semantics { hideFromAccessibility() }
                        else Modifier,
                    ),
                )
            }
            val homeModifier = if (drawerOpen || smartOpen || screen == LauncherScreen.Entertainment || ((studioOpen || showHomeStudio) && !editingHome)) {
                Modifier.semantics { hideFromAccessibility() }
            } else {
                Modifier
            }
            Box(homeModifier.then(
                if (showHomeStudio) Modifier.graphicsLayer {
                    val progress = studioPosition.value
                    val compactScale = if (landscape) .81f else .84f
                    val panelScale = if (landscape) .47f else .44f
                    val targetScale = compactScale + (panelScale - compactScale) * expandedHomeScale
                    val scale = 1f - (1f - targetScale) * progress
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = if (landscape) TransformOrigin(.5f * (1f - expandedHomeScale), 0f)
                        else TransformOrigin(.5f, 0f)
                    translationX = if (landscape) 10.dp.toPx() * progress * expandedHomeScale else 0f
                    translationY = 16.dp.toPx() * progress
                    shape = RoundedCornerShape(28.dp * progress)
                    clip = progress > 0f
                }.keepStudioSurfaceTouches().drawWithContent {
                    drawContent()
                    val progress = studioPosition.value
                    if (progress > 0f) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = .14f * progress),
                            cornerRadius = CornerRadius(28.dp.toPx() * progress),
                            style = Stroke(2.dp.toPx()),
                        )
                    }
                } else Modifier,
            ).drawWithContent {
                if (drawerOpen && drag != null) {
                    // The drawer hides its own contents while dragging a shortcut over Home.
                    drawContent()
                } else if (!drawerOpen && !smartOpen && (!studioOpen || studioOverHome || preview != null || previewDrawerPosition > 0f)
                ) {
                    // Only the exposed part of Home should show during a gesture.
                    val left = size.width * maxOf(smartPosition, if (drawerSide < 0) drawerMotion.position else 0f)
                    val right = size.width * if (drawerSide > 0) 1f - drawerMotion.position else 1f
                    val bottom = size.height * if (drawerSide == 0) 1f - maxOf(drawerMotion.position, previewDrawerPosition) else 1f
                    if (right > left && bottom > 0f) clipRect(left = left, right = right, bottom = bottom) {
                        this@drawWithContent.drawContent()
                    }
                }
            }) {
                val homeSwipeModifier = if (!editingHome) Modifier.homeSwipes(
                    resetKey = homeRequests,
                    onVerticalProgress = { distance ->
                        if (distance == null || screen == LauncherScreen.Home) {
                            val direction = if ((distance ?: 0f) > 0f) SwipeDirection.Down else SwipeDirection.Up
                            if (distance != null && distance != 0f && gestures[direction] == HomeAction.Drawer) {
                                drawerSide = 0
                                drawerMotion.dragTo(abs(distance))
                            } else if (drawerSide == 0 && drawerMotion.dragging) {
                                drawerMotion.settle(drawerOpen)
                            }
                        }
                    },
                    onHorizontalProgress = { distance ->
                        if (distance == null) {
                            if (pagerDrag != 0f && !pagerRelease && pagerDragRequest == homeRequests) {
                                goToPage(homePageIndex)
                            }
                            pagerDrag = 0f
                            pageSwipeInProgress = false
                            pagerRelease = false
                            smartDrag = null
                        } else if (screen == LauncherScreen.Home && distance != 0f) {
                            val direction = if (distance < 0f) SwipeDirection.Left else SwipeDirection.Right
                            val adjacent = homePageIndex + if (direction == SwipeDirection.Left) 1 else -1
                            val pageDistance = if (adjacent in homePages.indices) -distance * homeWidthPx.intValue else 0f
                            if (pageDistance != pagerDrag) {
                                if (!pageSwipeInProgress) pagerDragRequest = homeRequests
                                pageSwipeInProgress = true
                                homePager.dispatchRawDelta(pageDistance - pagerDrag)
                                pagerDrag = pageDistance
                            }
                            smartDrag = abs(distance).coerceIn(0f, 1f).takeIf {
                                adjacent !in homePages.indices && gestures[direction] == HomeAction.SmartSpace
                            }
                        }
                    },
                    smartSpaceDirections = gestures.filterValues { it == HomeAction.SmartSpace }.keys,
                    drawerDirections = gestures.filterValues { it == HomeAction.Drawer }.keys,
                    onDrawerRelease = { velocity -> settleDrawer(drawerMotion.position, velocity) },
                    onSwipe = { direction ->
                        val adjacent = when (direction) {
                            SwipeDirection.Left -> homePageIndex + 1
                            SwipeDirection.Right -> homePageIndex - 1
                            else -> -1
                        }
                        if (adjacent in homePages.indices) {
                            pagerRelease = true
                            goToPage(adjacent)
                        } else when (gestures.getValue(direction)) {
                            HomeAction.Drawer -> screen = LauncherScreen.Drawer
                            HomeAction.Recents -> runNavigation(AccessibilityService.GLOBAL_ACTION_RECENTS)
                            HomeAction.ControlCenter -> runNavigation(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
                            HomeAction.SmartSpace -> screen = LauncherScreen.Smart
                            HomeAction.FirstShortcut -> dock.firstOrNull()?.let(::launch)
                            HomeAction.None -> Unit
                        }
                    },
                ) else Modifier
                val homeAtmosphere = AtmosphereState(
                    atmospherePreview ?: weather?.effect ?: WeatherEffect.None,
                    daylight = weather?.daylight ?: true,
                )
                val homeAtmosphereVisible = resumed && focused && !drawerVisible && !cityPicker &&
                    !smartVisible && !studioVisible && !widgetPicker && !entertainmentCoversHome
                HorizontalPager(
                    state = homePager,
                    userScrollEnabled = false,
                    beyondViewportPageCount = if (widgetMoving) 1 else 0,
                    key = { homePages[it].id },
                    modifier = Modifier.fillMaxSize().onSizeChanged { homeWidthPx.intValue = it.width.coerceAtLeast(1) }
                        .then(homeSwipeModifier),
                ) { pageIndex ->
                    val page = homePages[pageIndex]
                    val currentPage = pageIndex == homePageIndex
                    HomeScreen(
                        footerHeight = footerHeight,
                        slots = page.slots.map(indexed::get),
                        folderSlots = page.slots.map(homeFolders::get),
                        appsByKey = indexed,
                        renameFolder = { slot, name ->
                            val id = page.slots.getOrNull(slot)
                            val folder = homeFolders[id]
                            if (id != null && folder != null) {
                                saveHomePages(homePages, homeFolders + (id to folder.copy(title = name)))
                            }
                        },
                        saveFolder = { slot, folder ->
                            updateFolderLayout(pageIndex, slot, folder)
                        },
                        incomingWidget = (directWidgetBoard.drag?.source as? HomeEditTarget.Block)?.block
                            .takeIf { widgetEdgePage == pageIndex },
                        reorderFolder = { slot, ordered ->
                            val id = page.slots.getOrNull(slot)
                            val folder = homeFolders[id]
                            if (id != null && folder != null) {
                                val reordered = folder.reordered(ordered)
                                if (reordered != folder) {
                                    saveHomePages(homePages, homeFolders + (id to reordered))
                                }
                            }
                        },
                        moveFromFolder = { app ->
                            val arrangement = arrangement(page)
                            val moved = arrangement.moveOut(app.key, homeSlotCount(gridColumns, page.slots), gridColumns)
                            if (moved == arrangement) {
                                Toast.makeText(this@MainActivity, "Kosongkan satu slot di Home dulu.", Toast.LENGTH_SHORT).show()
                            } else saveHomeArrangement(moved, pageIndex)
                        },
                        highlightedSlot = drag?.takeIf { currentPage }?.let { previewSlot(it, pageGridBounds[page.id] ?: Rect.Zero, gridColumns, page.slots, homeFolders) },
                        isDragging = drag != null,
                        reportGridBounds = { pageGridBounds[page.id] = it },
                        gridColumns = gridColumns,
                        slotCount = homeSlotCount(gridColumns, page.slots),
                        placement = remember(page.slots, gridColumns, homeFolders) {
                            page.slots.gridPlacement(gridColumns, homeFolders)
                        },
                        atmosphere = homeAtmosphere,
                        atmosphereVisible = currentPage && homeAtmosphereVisible,
                        onBackgroundLongPress = if (currentPage && resumed && focused && !drawerVisible && !cityPicker &&
                            !widgetPicker && !smartVisible && !studioVisible
                        ) {
                            { openStudio(false, overHome = true) }
                        } else null,
                        onBackgroundTap = { if (currentPage) dockRevealed = false },
                        lockOnDoubleTap = NavigationService.connected != null,
                        weather = weather,
                        weatherCity = effectiveWeatherPlace?.name,
                        weatherOffline = weatherUnavailable,
                        compactHomeClock = compactHomeClock,
                        blockOrder = page.blocks,
                        hostedWidgetAdded = homeWidgets.added,
                        editBoard = editBoard.takeIf { editingHome && currentPage },
                        directWidgetBoard = directWidgetBoard.takeIf {
                            (widgetDragOrigin?.let { it == pageIndex } ?: currentPage) &&
                                screen == LauncherScreen.Home && !drawerVisible && !smartVisible && !studioVisible
                        },
                        moveEditItem = { source, target ->
                            when {
                                target == HomeEditTarget.Remove -> when (source) {
                                    is HomeEditTarget.Grid -> {
                                        val key = page.slots.getOrNull(source.slot)
                                        if (key != null && key != EmptyHomeSlot) {
                                            val layout = arrangement(page)
                                            saveHomeArrangement(layout.copy(
                                                slots = layout.slots.setHomeSlot(source.slot, EmptyHomeSlot),
                                                folders = layout.folders - key,
                                            ), pageIndex)
                                        }
                                    }
                                    is HomeEditTarget.Block -> removeHomeWidget(source.block)
                                    else -> Unit
                                }
                                target is HomeEditTarget.Page -> {
                                    val moved = homePages.moveAcrossPages(pageIndex, target.index, source, gridColumns, homeFolders)
                                    if (moved != homePages) {
                                        if (widgetMoving) widgetEdgePage = null
                                        saveHomePages(moved)
                                        goToPage(target.index)
                                    } else Toast.makeText(this@MainActivity, "Halaman tujuan tidak punya slot kosong.", Toast.LENGTH_SHORT).show()
                                }
                                source is HomeEditTarget.Block && target is HomeEditTarget.Block ->
                                    saveHomePages(homePages.map { item ->
                                        if (item.id == page.id) item.copy(blocks = item.blocks.placeBlock(source.block, target.block)) else item
                                    })
                                source is HomeEditTarget.Grid && target is HomeEditTarget.Grid -> {
                                    val moved = page.slots.swapWithWideFolders(source.slot, target.slot, gridColumns, homeFolders)
                                    saveHomeArrangement(arrangement(page).copy(slots = moved), pageIndex)
                                }
                                else -> Unit
                            }
                        },
                        openCalendar = ::openCalendar,
                        openEntertainment = ::openEntertainmentMode,
                        openControlCenter = {
                            if (currentPage && screen == LauncherScreen.Home && !studioVisible) controlCenterOpen = true
                        },
                        openClockMode = {
                            if (currentPage && screen == LauncherScreen.Home && !studioVisible) {
                                startActivity(Intent(this@MainActivity, ClockModeActivity::class.java))
                            }
                        },
                        openClock = {
                            if (!open(Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS))) {
                                apps.firstOrNull { it.component.packageName in setOf("com.android.deskclock", "com.google.android.deskclock") }
                                    ?.let(::launch)
                            }
                        },
                        atmospherePreview = atmospherePreview,
                        showSummary = showHomeSummary,
                        pickAppWidget = pickAppWidget,
                        canPickAppWidget = canPickAppWidget,
                        widgetActions = { block ->
                            buildList {
                                if (block == HomeBlock.Summary) {
                                    add(LauncherMenuAction("Buka Smart Space") { screen = LauncherScreen.Smart })
                                    add(LauncherMenuAction("Segarkan cuaca") {
                                        lastWeatherFetch = null
                                        refreshWeather++
                                    })
                                }
                                add(LauncherMenuAction("Lepas widget") { removeHomeWidget(block) })
                            }
                        },
                        hostedWidget = { homeWidgets.Content() },
                        showQuickControls = showQuickControls,
                        summaryTrack = if (localSelected) localPlayer.track else remoteTrack,
                        summaryMediaSession = selectedMediaSession.takeUnless { localSelected },
                        openSummaryMedia = {
                            if (localSelected || !openMusicSource()) screen = LauncherScreen.Smart
                        },
                        refreshSummary = {
                            lastWeatherFetch = null
                            refreshWeather++
                        },
                        controlSummaryMedia = { sendMediaKey(it, localSelected) },
                        weatherNeedsLocation = effectiveWeatherPlace == null && !locationAllowed,
                        openWeatherFromHome = {
                            val weatherApp = apps.firstOrNull { it.component.packageName == "com.miui.weather2" }
                                ?: apps.firstOrNull { it.label.equals("Weather", true) || it.label.equals("Cuaca", true) }
                            if (weatherApp != null) {
                                launch(weatherApp)
                            } else if (effectiveWeatherPlace == null) {
                                if (!locationAllowed) requestAutomaticWeather() else cityPicker = true
                            } else {
                                weatherDetailsRequested = true
                                screen = LauncherScreen.Smart
                            }
                        },
                        icons = icons,
                        launch = ::launch,
                        toggleGrid = ::toggleHomeApp,
                        updateDrag = ::updateShortcutDrag,
                        finishDrag = ::finishShortcutDrag,
                    )
                }
                val dockGestureEnabled = autoHideDock && screen == LauncherScreen.Home &&
                    !drawerVisible && !smartVisible && !studioVisible && !widgetPicker &&
                    !cityPicker && !controlCenterOpen && drag == null
                BackHandler(enabled = dockGestureEnabled && dockRevealed) { dockRevealed = false }
                HomeFooter(
                    autoHideDock = autoHideDock && !studioVisible,
                    dockRevealed = dockRevealed,
                    onDockReveal = { dockRevealed = it },
                    dockGestureEnabled = dockGestureEnabled,
                    pickAppWidget = pickAppWidget,
                    canPickAppWidget = canPickAppWidget,
                    dock = dock,
                    pageIndex = homePageIndex,
                    pageCount = homePages.size,
                    icons = icons,
                    editBoard = editBoard.takeIf { editingHome },
                    widgetBoard = directWidgetBoard,
                    rainVisible = homeAtmosphereVisible && homeAtmosphere.effect.hasRain && drag == null,
                    launch = ::launch,
                    unpin = { saveFavorites(dock - it) },
                    reorderDock = { from, to ->
                        val changed = dock.toMutableList()
                        java.util.Collections.swap(changed, from, to)
                        saveFavorites(changed)
                    },
                    reportHeight = { homeFooterHeight = it },
                )
            }
            if (drawerVisible || preview == StudioPreviewTarget.Drawer || previewDrawerPosition > 0f) {
                Box(
                    Modifier.fillMaxSize()
                        .drawWithContent {
                            // Move only the drawing so the list receives stable touch coordinates.
                            val distance = 1f - maxOf(drawerMotion.position, previewDrawerPosition)
                            val x = if (drawerSide == 0) 0f else drawerSide * distance * size.width
                            val y = if (drawerSide == 0) distance * size.height else 0f
                            translate(left = x, top = y) { this@drawWithContent.drawContent() }
                        }
                        .then(if (!drawerOpen) Modifier.semantics { hideFromAccessibility() } else Modifier),
                ) {
                    AppDrawer(
                        pickAppWidget = pickAppWidget,
                        canPickAppWidget = canPickAppWidget,
                        openEntertainment = ::openEntertainmentMode,
                        apps = apps,
                        appsLoaded = appsLoaded,
                        groupAllApps = groupAllDrawerApps,
                        folderSettings = drawerFolders,
                        updateFolders = { updated ->
                            drawerFolders = updated
                            preferences.edit { putString("drawer_folders", updated.encode()) }
                        },
                        setGroupAllApps = { grouped ->
                            groupAllDrawerApps = grouped
                            preferences.edit { putBoolean("drawer_group_all", grouped) }
                        },
                        dock = dock,
                        icons = icons,
                        close = { screen = LauncherScreen.Home },
                        opacity = drawerOpacity,
                        shortUpCloses = closeDrawerOnShortUp,
                        onCloseProgress = { distance ->
                            if (distance != null) {
                                drawerSide = 0
                                drawerMotion.dragTo(1f - distance)
                            } else if (drawerSide == 0 && drawerMotion.dragging) {
                                drawerMotion.settle(screen == LauncherScreen.Drawer)
                            }
                        },
                        onRelease = ::settleDrawer,
                        onEdgeCloseProgress = { distance ->
                            if (distance != null) {
                                drawerSide = if (distance < 0f) -1 else 1
                                drawerMotion.dragTo(1f - abs(distance))
                            } else if (drawerSide != 0 && drawerMotion.dragging) {
                                drawerMotion.settle(screen == LauncherScreen.Drawer)
                            }
                        },
                        launch = ::launch,
                        grid = grid,
                        gridFull = homeShortcuts.gridPlacement(gridColumns, homeFolders).firstFree(wide = false) == null,
                        dragging = drag != null,
                        updateDrag = ::updateShortcutDrag,
                        finishDrag = ::finishShortcutDrag,
                        toggleGrid = ::toggleHomeApp,
                        toggleFavorite = { app ->
                            if (app in dock) saveFavorites(dock - app)
                            else if (dock.size < 4) saveFavorites(dock + app)
                        },
                    )
                }
            }
            drag?.let { ShortcutDragIcon(it, icons) }
            if (smartVisible) {
                Box(
                    Modifier.fillMaxSize()
                        .graphicsLayer { translationX = (smartPosition - 1f) * size.width }
                        .then(if (!smartOpen) Modifier.semantics { hideFromAccessibility() } else Modifier),
                ) {
                    SmartSpace(
                        weather = weather, location = effectiveWeatherPlace?.label, apps = apps, resumed = resumed && smartOpen,
                        weatherUpdatedAt = weatherUpdatedAt,
                        weatherOffline = weatherUnavailable,
                        weatherRefreshing = weatherRefreshing,
                        weatherDetailsRequested = weatherDetailsRequested,
                        weatherDetailsOpened = { weatherDetailsRequested = false },
                        openBattery = { openSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS) },
                        openStorage = { openSettings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) },
                        openUsageAccess = { openSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS) },
                        openDigitalWellbeing = ::openDigitalWellbeing,
                        refreshWeather = {
                            lastWeatherFetch = null
                            refreshWeather++
                        },
                        calendarAllowed = calendarAllowed,
                        requestCalendar = { calendarPermission.launch(Manifest.permission.READ_CALENDAR) },
                        openEvent = { entry ->
                            if (!open(Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, entry.id)))) {
                                Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                            }
                        },
                        openCalendar = ::openCalendar,
                        chooseWeather = { cityPicker = true },
                        openMusic = { openMusicSource() },
                        preferredMusicApp = preferredMusicApp,
                        connectedMusicApp = selectedMediaSession?.packageName.takeUnless { localSelected },
                        selectMusicApp = { packageName ->
                            preferredMediaPackage = packageName
                            preferredMusicApp = packageName
                            selectedMediaSession = activeMediaController()
                            remoteTrack = selectedMediaSession?.track()
                            VenOSWidget.update(this@MainActivity)
                        },
                        onMedia = { sendMediaKey(it, localSelected) },
                        openSettings = { openStudio(true) },
                        developerMode = developerMode,
                        openDeveloper = ::openDeveloperControl,
                        navigationAvailable = NavigationService.connected != null,
                        openNavigationSettings = { openStudio(true) },
                        openRecents = { runNavigation(AccessibilityService.GLOBAL_ACTION_RECENTS) },
                        openControlCenter = { controlCenterOpen = true },
                        mediaTrack = if (localSelected) localPlayer.track else remoteTrack,
                        mediaAccess = mediaAccess,
                        localMediaSelected = localSelected,
                        beatPermission = beatPermission,
                        beatEnabled = beatEnabled,
                        connectPlayback = ::requestPlaybackCapture,
                        stopPlayback = ::stopBeatPlayback,
                        audioSessionId = if (localSelected) localPlayer.audioSessionId else 0,
                        requestBeat = {
                            if (beatPermission) updateBeatEnabled(!beatEnabled)
                            else requestBeatPermission.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        requestMediaAccess = { openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) },
                        pickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                        clearAudio = localPlayer.track?.let { localPlayer::clear },
                        openApp = ::launch,
                        close = { screen = LauncherScreen.Home },
                        onSwipeProgress = { distance -> smartDrag = distance?.let { 1f - it } },
                        opacity = smartOpacity,
                        order = smartOrder,
                        onOrderChanged = { updated ->
                            smartOrder = updated
                            preferences.edit { putString("smart_order", updated.joinToString("|") { it.name }) }
                        },
                    )
                }
            }
            if (entertainmentActive) {
                val direction = if (LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) -1 else 1
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val progress = entertainmentOffset.value.coerceIn(0f, 1f)
                        val scale = 1f - .085f * progress
                        scaleX = scale
                        scaleY = scale
                        translationX = 48.dp.toPx() * progress * direction
                        translationY = 18.dp.toPx() * progress
                        alpha = 1f - progress
                        shape = RoundedCornerShape(28.dp * progress)
                        clip = progress > 0f
                    },
                ) {
                    val profile = entertainmentExtras.profile
                    val customColor = entertainmentExtras.customColor
                    val targetPalette = remember(palette, profile, customColor) {
                        entertainmentChromePalette(palette, profile, customColor)
                    }
                    val chromePalette = animateLauncherPalette(targetPalette)
                    val musicFallback = if (profile == EntertainmentProfile.Original) palette else targetPalette
                    val musicPalette = entertainmentPalette(entertainmentPlayback?.artwork, musicFallback)
                    MaterialTheme(colorScheme = darkColorScheme(primary = chromePalette.accent)) {
                        CompositionLocalProvider(
                            LocalLauncherPalette provides chromePalette,
                            androidx.compose.material3.LocalContentColor provides Color.White,
                        ) {
                            EntertainmentMode(
                                originalTheme = palette,
                                extras = entertainmentExtras,
                                resumed = resumed,
                                apps = apps,
                                selectedAppKeys = entertainmentAppKeys,
                                lastPlayedGameKey = lastEntertainmentGameKey,
                                gameUsage = gameUsage,
                                entertainmentUsage = entertainmentUsage,
                                statsApps = primaryEntertainmentApps,
                                statsCategories = statsCategories,
                                statsExtraPackages = statsExtraPackages,
                                saveStatsExtraPackages = { packages ->
                                    statsExtraPackages = packages
                                    preferences.edit { putStringSet("entertainment_stats_extra_apps", packages) }
                                },
                                listening = listening,
                                musicBackground = musicBackground,
                                openUsageAccess = { openSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS) },
                                openDigitalWellbeing = ::openDigitalWellbeing,
                                saveAppKeys = { keys ->
                                    entertainmentAppKeys = keys
                                    preferences.edit {
                                        if (keys == null) remove("entertainment_apps")
                                        else putString("entertainment_apps", keys.joinToString("|"))
                                    }
                                },
                                icons = icons,
                                music = entertainmentPlayback,
                                musicPalette = musicPalette,
                                mediaAccess = mediaAccess,
                                canResumeMusic = mediaAccess && Build.VERSION.SDK_INT >= 33 && apps.any { it.component.packageName == YouTubeMusicPackage },
                                requestMediaAccess = { openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) },
                                onMedia = onMedia@{ action ->
                                    if (action == android.media.session.PlaybackState.ACTION_PLAY && entertainmentPlayback == null) {
                                        playInactiveMedia(YouTubeMusicPackage)
                                        return@onMedia
                                    }
                                    withEntertainmentMusic { session, playback ->
                                        if (!playback.supports(action)) false
                                        else {
                                            when (action) {
                                                android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS -> session.transportControls.skipToPrevious()
                                                android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT -> session.transportControls.skipToNext()
                                                android.media.session.PlaybackState.ACTION_PAUSE -> session.transportControls.pause()
                                                android.media.session.PlaybackState.ACTION_PLAY -> session.transportControls.play()
                                            }
                                            true
                                        }
                                    }
                                },
                                onSeek = { shown, position ->
                                    withEntertainmentMusic { session, playback ->
                                        val duration = playback.durationMs
                                        if (duration == null || !playback.canSeek || shown.token != playback.token ||
                                            shown.itemIdentity != playback.itemIdentity
                                        ) false
                                        else {
                                            session.transportControls.seekTo(position.coerceIn(0L, duration))
                                            true
                                        }
                                    }
                                },
                                onQueueAction = { shown ->
                                    withEntertainmentMusic { session, playback ->
                                        val action = session.playbackState?.customActions?.firstOrNull {
                                            it.action == shown.id && it.name.toString() == shown.name && shown.control.matches(it)
                                        }
                                        if (action == null || shown !in playback.queueActions) false
                                        else {
                                            session.transportControls.sendCustomAction(action, action.extras)
                                            true
                                        }
                                    }
                                },
                                removeQueueItem = { shown, id ->
                                    withEntertainmentMusic { session, playback ->
                                        shown.token == playback.token && id in playback.removableQueueIds &&
                                            session.removeEntertainmentQueueItem(this@MainActivity, id)
                                    }
                                },
                                selectQueueItem = { id ->
                                    withEntertainmentMusic { session, playback ->
                                        if (!playback.canSelectQueue || playback.queue.none { it.id == id }) false
                                        else {
                                            session.transportControls.skipToQueueItem(id)
                                            true
                                        }
                                    }
                                },
                                openMusic = { openEntertainmentMusic(null) },
                                searchMusic = { query ->
                                    openEntertainmentMusic(android.net.Uri.parse("https://music.youtube.com/search").buildUpon()
                                        .appendQueryParameter("q", query).build())
                                },
                                openLibrary = { openEntertainmentMusic(android.net.Uri.parse("https://music.youtube.com/library")) },
                                launch = {
                                    if (it.isEntertainmentGame()) {
                                        lastEntertainmentGameKey = it.key
                                        preferences.edit { putString("entertainment_last_game", it.key) }
                                    }
                                    launchApp(it, returnToHome = false)
                                },
                                onExitBackProgress = { progress ->
                                    entertainmentBackProgress = progress?.coerceAtMost(.96f)
                                },
                                exitMode = { entertainmentExitRequested = true },
                                musicWidget = if (entertainmentWidgets.added) ({ entertainmentWidgets.Content() }) else null,
                                configureWidget = if (musicWidgetProviders.isNotEmpty()) ({ musicWidgetPicker = true }) else null,
                                removeWidget = if (entertainmentWidgets.added) entertainmentWidgets::remove else null,
                            )
                        }
                    }
                }
            }
            if (closingEntertainment) {
                Box(Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    }
                })
            }
            BackHandler(enabled = closingEntertainment) { }
            if (musicWidgetPicker && entertainmentActive) {
                AndroidWidgetPicker(
                    providers = musicWidgetProviders,
                    packageManager = packageManager,
                    close = { musicWidgetPicker = false },
                    choose = {
                        musicWidgetPicker = false
                        entertainmentWidgets.choose(it)
                    },
                )
            }
            if (showHomeStudio) {
                val pageTools: @Composable (Boolean) -> Unit = { compact ->
                    StudioHomePages(
                        pages = homePages,
                        selected = homePageIndex,
                        primaryPageId = primaryHomePageId,
                        makePrimary = ::setPrimaryHomePage,
                        columns = gridColumns,
                        folders = homeFolders,
                        board = editBoard.takeIf { editingHome },
                        choose = ::goToPage,
                        add = {
                            if (homePages.size < MaxHomePages) {
                                val index = homePages.size
                                saveHomePages(homePages + HomePage(java.util.UUID.randomUUID().toString()))
                                homeScope.launch {
                                    androidx.compose.runtime.withFrameNanos { }
                                    homePager.animateScrollToPage(index)
                                }
                            }
                        },
                        remove = { id ->
                            val index = homePages.indexOfFirst { it.id == id }
                            val remaining = homePages.removePage(id)
                            if (index >= 0 && remaining != homePages) {
                                val activePageId = homePages[homePageIndex].id
                                val next = remaining.indexOfFirst { it.id == activePageId }
                                    .takeIf { it >= 0 } ?: index.coerceAtMost(remaining.lastIndex)
                                val removedFolders = homePages[index].slots.toSet()
                                pageGridBounds.remove(id)
                                homePager.requestScrollToPage(next)
                                homePageIndex = next
                                saveHomePages(remaining, homeFolders - removedFolders)
                            }
                        },
                        compact = compact,
                        reorder = { offset ->
                            val destination = homePageIndex + offset
                            if (destination in homePages.indices) {
                                val original = homePageIndex
                                val order = homePages.toMutableList()
                                java.util.Collections.swap(order, original, destination)
                                homePager.requestScrollToPage(destination)
                                homePageIndex = destination
                                saveHomePages(order)
                            }
                        },
                    )
                }
                AnimatedVisibility(
                    visible = !homeSettingsExpanded,
                    modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(12.dp)
                        .graphicsLayer {
                            val progress = studioPosition.value
                            translationY = (1f - progress) * (size.height + 36.dp.toPx())
                            alpha = progress
                        },
                    enter = fadeIn(tween(180)), exit = fadeOut(tween(140)),
                ) {
                    HomeEditTools(
                        modifier = Modifier,
                        showPages = homePagesExpanded,
                        onPages = { homePagesExpanded = !homePagesExpanded },
                        onWidgets = {
                            widgetPickerApp = null
                            widgetPicker = true
                        },
                        onStudio = {
                            studioSection = null
                            homeSettingsExpanded = true
                        },
                        onDone = ::closeStudio,
                        pages = { pageTools(true) },
                    )
                }
                AnimatedVisibility(
                    visible = homeSettingsExpanded,
                    enter = fadeIn(tween(180)), exit = fadeOut(tween(140)),
                ) {
                    StudioHomePanel({ studioPosition.value }) {
                        StudioSettings(
                            host = studioHost,
                            chooseCity = { cityPicker = true },
                            chooseAndroidWidget = {
                                widgetPickerApp = null
                                widgetPicker = true
                            },
                            section = studioSection,
                            selectSection = { studioSection = it },
                            previewTarget = { studioPreview = it },
                            close = { homeSettingsExpanded = false },
                            onEdgeProgress = {},
                            overHome = true,
                            homePageControls = { pageTools(false) },
                        )
                    }
                }
                HomeEditRemoveTarget(
                    editBoard,
                    Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 10.dp),
                    ready = editingHome,
                )
            } else if (showStudioControls) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val progress = studioPosition.value
                        translationX = (1f - progress) * size.width
                        alpha = .6f + .4f * progress
                    }.then(if (!studioOpen) Modifier.semantics { hideFromAccessibility() } else Modifier),
                ) {
                    StudioSettings(
                        host = studioHost,
                        chooseCity = { cityPicker = true },
                        chooseAndroidWidget = {
                            widgetPickerApp = null
                            widgetPicker = true
                        },
                        section = studioSection,
                        selectSection = { studioSection = it },
                        previewTarget = { studioPreview = it },
                        close = ::closeStudio,
                        onEdgeProgress = { distance ->
                            studioDrag = distance?.takeIf { it > 0f }?.let { 1f - it.coerceIn(0f, 1f) }
                        },
                    )
                }
            }
            if (editingHome) editBoard.drag?.let { HomeEditGhost(it) }
            if (widgetEdgePage != null) directWidgetBoard.drag?.let { HomeEditGhost(it) }
            AnimatedContent(
                targetState = preview,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                label = "Overlay pratinjau Studio",
            ) { target ->
                if (target != null) StudioPreviewOverlay(target) { studioPreview = null }
            }
        }
        if (widgetPicker) AndroidWidgetPicker(widgetPickerApp?.let(::widgetsForApp) ?: appWidgetProviders, packageManager, compact = showHomeStudio,
            close = {
                widgetPicker = false
                widgetPickerApp = null
            },
            choose = { info ->
                widgetPicker = false
                widgetPickerApp = null
                homeWidgets.choose(info)
            },
        )
        if (controlCenterOpen) {
            ControlCenterSheet(
                resumed = resumed,
                dismiss = { controlCenterOpen = false },
            )
        }
        if (cityPicker) WeatherCityDialog(
            close = { cityPicker = false },
            useLocation = {
                cityPicker = false
                requestAutomaticWeather()
            },
        ) { place ->
            updateWeatherPlace(place)
            cityPicker = false
        }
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

    private fun openEntertainmentMusic(destination: android.net.Uri?) {
        if (destination != null && open(Intent(Intent.ACTION_VIEW, destination).setPackage(YouTubeMusicPackage))) return
        if (destination == null && packageManager.getLaunchIntentForPackage(YouTubeMusicPackage)?.let(::open) == true) return
        if (open(Intent(Intent.ACTION_VIEW, destination ?: android.net.Uri.parse("https://music.youtube.com")))) return
        Toast.makeText(this, "YouTube Music tidak dapat dibuka.", Toast.LENGTH_SHORT).show()
    }

    private fun openMusicSource(): Boolean {
        val session = activeMediaController()
        if (musicLaunchIntent(session)?.let(::open) == true) return true
        return session?.sessionActivity?.let { runCatching { it.send() }.isSuccess } == true
    }

    private fun sendMediaKey(code: Int, localSelected: Boolean) {
        if (localSelected) {
            when (code) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> localPlayer.toggle()
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> localPlayer.seekBy(-15_000)
                KeyEvent.KEYCODE_MEDIA_NEXT -> localPlayer.seekBy(15_000)
            }
            return
        }
        val session = activeMediaController()
        if (session != null) {
            runCatching { session.sendTransportKey(code) }
                .onFailure { Toast.makeText(this, "Kontrol media tidak tersedia.", Toast.LENGTH_SHORT).show() }
            return
        }
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
            playInactiveMedia()
            return
        }
        if (preferredMediaPackage != null) return
        val audio = getSystemService(AudioManager::class.java)
        runCatching {
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }.onFailure { Toast.makeText(this, "Kontrol media tidak tersedia.", Toast.LENGTH_SHORT).show() }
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

    private fun applyLayoutPreset(preset: StudioPreset) {
        gridColumns = preset.columns
        showHomeSummary = preset.summary
        drawerOpacity = preset.drawerOpacity
        smartOpacity = preset.smartOpacity
        preferences.edit {
            putInt("home_grid_columns", gridColumns)
            putBoolean("home_summary", showHomeSummary)
            putFloat("drawer_opacity", drawerOpacity)
            putFloat("smart_opacity", smartOpacity)
        }
    }

}
