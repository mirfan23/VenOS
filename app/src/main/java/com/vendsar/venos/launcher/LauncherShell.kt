package com.vendsar.venos.launcher

import com.vendsar.venos.R
import androidx.compose.ui.res.stringResource
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.blursLayers
import com.vendsar.venos.appearance.WallpaperBlur
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.clickable
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import com.vendsar.venos.drawer.DrawerLayer
import com.vendsar.venos.drawer.HomeExposure
import com.vendsar.venos.drawer.DrawerSettings
import com.vendsar.venos.drawer.DrawerMotion
import com.vendsar.venos.drawer.drawerShouldOpen
import com.vendsar.venos.entertainment.EntertainmentActions
import com.vendsar.venos.entertainment.EntertainmentLayer
import com.vendsar.venos.entertainment.EntertainmentTransition
import com.vendsar.venos.entertainment.FollowEntertainment
import com.vendsar.venos.entertainment.rememberEntertainmentApps
import com.vendsar.venos.entertainment.EntertainmentExtras
import com.vendsar.venos.entertainment.EntertainmentHost
import com.vendsar.venos.entertainment.EntertainmentMusic
import com.vendsar.venos.home.HomeAction
import com.vendsar.venos.home.HomeConditions
import com.vendsar.venos.home.HomeHost
import com.vendsar.venos.home.HomeLayer
import com.vendsar.venos.home.HomeLayoutStore
import com.vendsar.venos.home.HomeStudioFrame
import com.vendsar.venos.home.HomeWidgetDrag
import com.vendsar.venos.home.HomeWidgetSettings
import com.vendsar.venos.home.FolderSpan
import com.vendsar.venos.home.HomeLayoutSnapshot
import com.vendsar.venos.home.HomeWidget
import com.vendsar.venos.home.HomeWidgetKind
import com.vendsar.venos.home.defaultSpan
import com.vendsar.venos.home.newHomeWidgetKey
import com.vendsar.venos.home.HomeEditBoard
import com.vendsar.venos.home.HomeEditGhost
import com.vendsar.venos.home.HomeEditTarget
import com.vendsar.venos.home.itemSpan
import com.vendsar.venos.home.HomePage
import com.vendsar.venos.home.SwipeDirection
import com.vendsar.venos.home.defaultDock
import com.vendsar.venos.home.gridPlacement
import com.vendsar.venos.home.homeEditPinch
import com.vendsar.venos.home.homeSwipes
import com.vendsar.venos.home.primaryPageId
import com.vendsar.venos.media.SmartMediaHost
import com.vendsar.venos.media.YouTubeMusicPackage
import com.vendsar.venos.smartspace.SmartLayer
import com.vendsar.venos.smartspace.SmartSpaceHost
import com.vendsar.venos.studio.StudioLayer
import com.vendsar.venos.studio.StudioPageControls
import com.vendsar.venos.studio.StudioPreviewLayer
import com.vendsar.venos.studio.rememberStudioNavigation
import com.vendsar.venos.studio.BackupController
import com.vendsar.venos.studio.BackupRestoreDialog
import com.vendsar.venos.appearance.ThemeController
import com.vendsar.venos.studio.StudioSettingsHost
import com.vendsar.venos.studio.StudioPreviewTarget
import com.vendsar.venos.weather.WeatherController
import com.vendsar.venos.widgets.HomeWidgetHosting
import com.vendsar.venos.widgets.VenOSWidgetChoice
import com.vendsar.venos.widgets.WidgetUndoBar
import com.vendsar.venos.NavigationService
import com.vendsar.venos.NavigationRecoveryJob
import com.vendsar.venos.PlaybackBeatService
import com.vendsar.venos.smartspace.SmartSpaceSettings
import com.vendsar.venos.search.AppLaunchHistory
import com.vendsar.venos.search.GlobalSearchLayer
import com.vendsar.venos.search.GlobalSearchMemory
import com.vendsar.venos.search.PreferencesGlobalSearchStorage

/** The launcher's screens. Settings is Studio; Search is the global search over Home. */
/** [EntertainmentSearch] is the app search opened from Entertainment Mode, which stays under it and returns there. */
internal enum class LauncherScreen { Home, Drawer, Settings, Smart, Entertainment, Search, EntertainmentSearch }

/** What [LauncherShell] needs from the Activity: its holders, window state, and actions. */
internal interface ShellHost {
    val context: Context
    val packageManager: PackageManager
    var screen: LauncherScreen
    /** Increases each time Home is requested, so the shell returns to the primary page. */
    val homeRequests: Int
    val resumed: Boolean
    val focused: Boolean
    val fullscreen: Boolean
    val gestures: Map<SwipeDirection, HomeAction>
    var entertainmentExitRequested: Boolean
    val apps: List<LauncherApp>
    val appsLoaded: Boolean
    val icons: LauncherIcons
    val appLauncher: AppLauncher<LauncherApp>
    val backup: BackupController<*>
    val homeLayout: HomeLayoutStore
    val homeWidgetSettings: HomeWidgetSettings
    val homeWidgets: HomeWidgetHosting
    val entertainmentWidgets: HomeWidgetHosting
    val drawerSettings: DrawerSettings
    val smartSettings: SmartSpaceSettings
    val theme: ThemeController
    val weather: WeatherController
    val media: SmartMediaHost
    val entertainment: EntertainmentHost
    val entertainmentMusic: EntertainmentMusic
    val entertainmentExtras: EntertainmentExtras
    val studioHost: StudioSettingsHost
    val smartHost: SmartSpaceHost
    val homeHost: HomeHost
    val entertainmentActions: EntertainmentActions
    val launchHistory: AppLaunchHistory
    fun launch(app: LauncherApp)
    fun saveDock(apps: List<LauncherApp>)
    fun returnToPrimaryHome()
    fun runNavigation(action: Int)
    fun requestAutomaticWeather()
    fun requestDrawerRefreshRate(preferHigh: Boolean)
    fun updateNavigationBar()
}

/**
 * Home, the drawer, Smart Space, Entertainment Mode, Studio, and the overlays above them, with the state and
 * gestures that connect them. Written as an extension of [ShellHost] so it reads the Activity's holders by name.
 */
@Composable
internal fun ShellHost.LauncherShell() {
    BackupRestoreDialog(backup)
    val shell = rememberShellState()
    val pageGridBounds = remember { mutableStateMapOf<String, Rect>() }
    val appWidgetProviders = remember(apps, resumed) { homeWidgets.providers() }
    val musicWidgetProviders = appWidgetProviders.filter {
        it.provider.packageName == YouTubeMusicPackage && it.profile == android.os.Process.myUserHandle()
    }
    val entertainmentActive = screen == LauncherScreen.Entertainment || screen == LauncherScreen.EntertainmentSearch
    val entertainmentApps = rememberEntertainmentApps(apps, entertainment.statsExtraPackages)
    FollowEntertainment(
        entertainment, entertainmentMusic, entertainmentExtras, apps, entertainmentApps,
        resumed = resumed, active = entertainmentActive, mediaAccess = media.access,
    )
    fun openEntertainmentMode() {
        if (screen == LauncherScreen.Home || screen == LauncherScreen.Drawer) {
            screen = LauncherScreen.Entertainment
        }
    }
    fun widgetsForApp(app: LauncherApp) = appWidgetProviders.filter {
        it.provider.packageName == app.component.packageName &&
            it.profile == (app.user ?: android.os.Process.myUserHandle())
    }
    val canPickAppWidget: (LauncherApp) -> Boolean = { widgetsForApp(it).isNotEmpty() }
    val pickAppWidget: (LauncherApp) -> Unit = { app -> shell.pickWidget(app) }

    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(resumed, weather.automatic, weather.locationAllowed, weather.place, weather.refreshRequests) {
        if (resumed) weather.run()
    }
    LaunchedEffect(resumed, media.access, media.preferredApp) { media.follow(resumed) }
    val homePager = rememberPagerState(initialPage = homeLayout.pageIndex) { homeLayout.pages.size }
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
            homePager.animateScrollToPage(index.coerceIn(homeLayout.pages.indices))
        }
    }
    LaunchedEffect(homeRequests) {
        if (handledHomeRequest != homeRequests) {
            handledHomeRequest = homeRequests
            dockRevealed = false
            shell.returnHome()
            goToPage(homeLayout.pages.indexOfFirst { it.id == homeLayout.primaryPageId })
        }
    }
    LaunchedEffect(resumed, screen, homeLayout.autoHideDock) {
        if (!resumed || screen != LauncherScreen.Home || !homeLayout.autoHideDock) dockRevealed = false
    }
    LaunchedEffect(homePager.settledPage, pageSwipeInProgress, homePager.isScrollInProgress) {
        if (!pageSwipeInProgress && !homePager.isScrollInProgress) {
            homeLayout.pageIndex = homePager.settledPage.coerceIn(homeLayout.pages.indices)
        }
    }
    val localSelected = media.localSelected
    fun updateShortcutDrag(update: ShortcutDrag?) {
        if (shell.updateDrag(update)) keyboard?.hide()
    }
    fun finishShortcutDrag(drop: ShortcutDrag) {
        if (homePager.isScrollInProgress) return
        val key = drop.app.key
        val installed = apps.mapTo(hashSetOf(), LauncherApp::key)
        val target = previewSlot(drop, pageGridBounds[homeLayout.pages[homeLayout.pageIndex].id] ?: Rect.Zero, homeLayout.columns, homeLayout.rows, homeLayout.currentSlots, homeLayout.folders, homeLayout.widgets, installed::contains)
        if (target == null) {
            Toast.makeText(context, R.string.msg_home_grid_full, Toast.LENGTH_SHORT).show()
            return
        }
        if (!homeLayout.dropApp(key, target, installed::contains) { "folder:" + java.util.UUID.randomUUID() }) return
        screen = LauncherScreen.Home
    }
    val dock = homeLayout.dock?.let { keys -> keys.mapNotNull { key -> apps.find { it.key == key } } }
        ?: defaultDock(apps)
    val indexed = remember(apps) { apps.associateBy(LauncherApp::key) }
    val grid = homeLayout.pages.flatMap(HomePage::slots).mapNotNull(indexed::get) + homeLayout.folders.values.flatMap { folder -> folder.apps.mapNotNull(indexed::get) }
    val navigationConnected = NavigationService.connected != null
    LaunchedEffect(resumed, focused, screen, appLauncher.starting, appLauncher.waitingForDeparture, appLauncher.pendingApp) {
        appLauncher.follow(onHome = screen == LauncherScreen.Home) { screen = LauncherScreen.Home }
    }
    LaunchedEffect(resumed, navigationConnected) {
        if (resumed) {
            updateNavigationBar()
            NavigationRecoveryJob.updateSchedule(context)
            if (!navigationConnected) NavigationService.recoverIfNeeded(context, "Home")
        }
    }
    LaunchedEffect(screen, resumed, focused, shell.cityPicker) {
        NavigationService.setLauncherVisibility(
            foreground = resumed,
            homeVisible = shell.homeVisible(resumed, focused, screen == LauncherScreen.Home || entertainmentActive),
            onHome = ::returnToPrimaryHome,
        )
    }
    LaunchedEffect(screen, resumed) {
        PlaybackBeatService.setSmartSpaceVisible(resumed && screen == LauncherScreen.Smart)
    }
    LaunchedEffect(fullscreen, screen) { updateNavigationBar() }
    LaunchedEffect(screen) {
        if (screen != LauncherScreen.Drawer) shell.cancelDrag()
    }
    val searchMemory = remember(context) {
        GlobalSearchMemory(PreferencesGlobalSearchStorage(context.getSharedPreferences("global_search", Context.MODE_PRIVATE)))
    }
    val searchOpen = screen == LauncherScreen.Search || screen == LauncherScreen.EntertainmentSearch
    val entertainmentSearch = screen == LauncherScreen.EntertainmentSearch
    // The search starts moving once its layer has drawn, so its first composition does not eat the animation.
    var searchReady by remember { mutableStateOf(false) }
    val searchPosition = animateFloatAsState(
        if (searchOpen && searchReady) 1f else 0f,
        tween(if (searchOpen) 240 else 200, easing = FastOutSlowInEasing),
        label = "Posisi pencarian",
    )
    val searchShowing by remember(searchPosition) { derivedStateOf { searchPosition.value > 0f } }
    val searchVisible = searchOpen || searchShowing
    LaunchedEffect(searchVisible) { if (!searchVisible) searchReady = false }
    val drawerScope = rememberCoroutineScope()
    val drawerMotion = remember(drawerScope) { DrawerMotion(drawerScope) }
    var drawerHeight by remember { mutableIntStateOf(1) }
    val drawerOpen = screen == LauncherScreen.Drawer
    val dropPageEdge = with(LocalDensity.current) { 32.dp.toPx() }
    val dragPageOffset = if (drawerOpen) when {
        shell.drag?.position?.x?.let { it <= dropPageEdge } == true -> -1
        shell.drag?.position?.x?.let { it >= homeWidthPx.intValue - dropPageEdge } == true -> 1
        else -> 0
    } else 0
    LaunchedEffect(dragPageOffset, homeLayout.pageIndex) {
        if (dragPageOffset == 0) return@LaunchedEffect
        val target = homeLayout.pageIndex + dragPageOffset
        if (target in homeLayout.pages.indices) {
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
    LaunchedEffect(drawerVisible, drawerOpen, drawerAtRestOpen) { drawerMotion.resetSide(drawerVisible, drawerOpen) }

    val studio = rememberStudioNavigation()
    val studioOpen = screen == LauncherScreen.Settings
    val studioHaptic = LocalHapticFeedback.current
    fun openStudio(fromSmart: Boolean, overHome: Boolean = false) {
        if (screen != LauncherScreen.Settings) {
            studioHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        studio.prepareOpen(fromSmart, overHome)
        screen = LauncherScreen.Settings
    }
    fun closeStudio() {
        screen = if (studio.fromSmart) LauncherScreen.Smart else LauncherScreen.Home
    }
    BackHandler(enabled = screen != LauncherScreen.Home && !entertainmentActive) {
        shell.cancelDrag()
        if (studioOpen) {
            if (!studio.back()) closeStudio()
        } else screen = LauncherScreen.Home
    }
    val entertainmentTransition = remember { EntertainmentTransition(entertainmentActive) }
    val closingEntertainment = entertainmentActive && entertainmentExitRequested
    val entertainmentCoversHome by remember(entertainmentActive) {
        derivedStateOf { entertainmentTransition.coversHome(entertainmentActive) }
    }
    LaunchedEffect(entertainmentActive, closingEntertainment, entertainmentTransition.gestureProgress(closingEntertainment)) {
        entertainmentTransition.run(entertainmentActive, closingEntertainment) {
            entertainmentExitRequested = false
            screen = LauncherScreen.Home
        }
    }
    val preview = studio.preview.takeIf { studioOpen }
    val studioPosition = animateFloatAsState(
        targetValue = studio.drag ?: if (studioOpen && preview == null) 1f else 0f,
        animationSpec = if (studio.drag != null) snap()
            else tween(if (studioOpen) 310 else 240, easing = FastOutSlowInEasing),
        label = "Posisi Studio",
    )
    val studioAnimatingOrVisible by remember(studioPosition) { derivedStateOf { studioPosition.value > 0f } }
    val studioAtRestOpen by remember(studioPosition) { derivedStateOf { studioPosition.value == 1f } }
    val studioVisible = studioOpen || studio.drag != null || studioAnimatingOrVisible
    val previewDrawerPosition by animateFloatAsState(
        if (preview == StudioPreviewTarget.Drawer) 1f else 0f,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "Posisi pratinjau laci",
    )
    val showStudioControls = studioVisible && (preview == null || studioAnimatingOrVisible)
    val showHomeStudio = showStudioControls && studio.overHome
    val editingHome = studioOpen && preview == null && showHomeStudio && studioAtRestOpen
    val editBoard = remember(editingHome) { HomeEditBoard() }
    val expandedHomeScale by animateFloatAsState(
        if (studio.homeSettingsExpanded) 1f else if (studio.homePagesExpanded) .36f else 0f,
        tween(240, easing = FastOutSlowInEasing), label = "Ruang alat Edit Home",
    )
    // Whether the Studio sheet of edit mode still shows, while it closes too; derived so frames skip recomposing.
    val studioSheetShown by remember { derivedStateOf { expandedHomeScale > .36f } }
    // The layout before the last widget was taken off with ⊖, which Undo brings back for a few seconds. A removed
    // Android widget stays bound until then, so Undo returns it without setting it up again.
    var undoWidget by remember { mutableStateOf<Pair<HomeLayoutSnapshot, HomeWidget>?>(null) }
    fun forgetRemovedWidget(removed: HomeWidget) {
        if (removed.kind == HomeWidgetKind.Android && removed.appWidgetId !in homeLayout.appWidgetIds) {
            homeWidgets.delete(removed.appWidgetId)
        }
    }
    fun removeHomeWidget(pageIndex: Int, slot: Int) {
        undoWidget?.let { (_, previous) -> forgetRemovedWidget(previous) }
        val before = homeLayout.snapshot()
        undoWidget = homeLayout.removeWidget(pageIndex, slot)?.let { before to it }
    }
    fun undoWidgetRemoval() {
        undoWidget?.let { (snapshot, _) -> homeLayout.restore(snapshot) }
        undoWidget = null
    }
    LaunchedEffect(undoWidget) {
        val (_, removed) = undoWidget ?: return@LaunchedEffect
        delay(5_000)
        forgetRemovedWidget(removed)
        undoWidget = null
    }
    // Android widgets chosen in the picker join the grid once bound and set up.
    DisposableEffect(homeWidgets, homeLayout) {
        // A restored backup may name widgets bound on another device.
        homeLayout.dropWidgets { it.kind == HomeWidgetKind.Android && homeWidgets.spanOf(it.appWidgetId, 1) == null }
        homeWidgets.keepOnly(homeLayout.appWidgetIds)
        homeWidgets.onAdded = { id ->
            val (width, height) = homeWidgets.spanOf(id, homeLayout.columns) ?: (homeLayout.columns to 1)
            val page = homeLayout.addWidget(
                HomeWidget(HomeWidgetKind.Android, FolderSpan(width, height), id), newHomeWidgetKey(),
            )
            if (page == null) {
                homeWidgets.delete(id)
                Toast.makeText(context, R.string.msg_no_room_widget, Toast.LENGTH_SHORT).show()
            } else if (page != homeLayout.pageIndex) goToPage(page)
        }
        onDispose { homeWidgets.onAdded = null }
    }
    val directWidgetBoard = remember { HomeEditBoard() }
    var widgetDragOrigin by remember { mutableStateOf<Int?>(null) }
    var widgetEdgePage by remember { mutableStateOf<Int?>(null) }
    val widgetMoving = directWidgetBoard.drag != null
    LaunchedEffect(widgetMoving) {
        if (widgetMoving) widgetDragOrigin = homeLayout.pageIndex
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
    LaunchedEffect(widgetEdgeDirection, widgetDragOrigin, homeLayout.pageIndex) {
        val origin = widgetDragOrigin ?: return@LaunchedEffect
        val target = homeLayout.pageIndex + widgetEdgeDirection
        if (widgetEdgeDirection != 0 && target in homeLayout.pages.indices && abs(target - origin) <= 1) {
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
            (studio.fromSmart && showStudioControls)
        ) 1f else 0f,
        animationSpec = if (smartDrag != null) snap() else tween(285, easing = FastOutSlowInEasing),
        label = "Posisi Smart Space",
    )
    val smartVisible = smartOpen || smartDrag != null || smartPosition > 0f
    val glassLayers = LocalLauncherPalette.current.style.blursLayers
    val shellConditions = shell.conditions(
        ShellSurface(
            resumed = resumed, focused = focused, onHome = screen == LauncherScreen.Home,
            drawerVisible = drawerVisible, smartVisible = smartVisible, studioVisible = studioVisible,
            entertainmentCoversHome = entertainmentCoversHome, autoHideDock = homeLayout.autoHideDock,
        ),
    )

    Box(Modifier.fillMaxSize().onSizeChanged { drawerHeight = it.height }.clipToBounds()
        .homeEditPinch(
            enabled = shellConditions.homePinch,
            onProgress = studio::followPinch,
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
        val homeSwipeModifier = if (!editingHome) Modifier.homeSwipes(
            resetKey = homeRequests,
            onVerticalProgress = { distance ->
                if (distance == null || screen == LauncherScreen.Home) {
                    val direction = if ((distance ?: 0f) > 0f) SwipeDirection.Down else SwipeDirection.Up
                    if (distance != null && distance != 0f && gestures[direction] == HomeAction.Drawer) {
                        drawerMotion.dragVertically(abs(distance))
                    } else {
                        drawerMotion.endVertical(drawerOpen)
                    }
                }
            },
            onHorizontalProgress = { distance ->
                if (distance == null) {
                    if (pagerDrag != 0f && !pagerRelease && pagerDragRequest == homeRequests) {
                        goToPage(homeLayout.pageIndex)
                    }
                    pagerDrag = 0f
                    pageSwipeInProgress = false
                    pagerRelease = false
                    smartDrag = null
                } else if (screen == LauncherScreen.Home && distance != 0f) {
                    val direction = if (distance < 0f) SwipeDirection.Left else SwipeDirection.Right
                    val adjacent = homeLayout.pageIndex + if (direction == SwipeDirection.Left) 1 else -1
                    val pageDistance = if (adjacent in homeLayout.pages.indices) -distance * homeWidthPx.intValue else 0f
                    if (pageDistance != pagerDrag) {
                        if (!pageSwipeInProgress) pagerDragRequest = homeRequests
                        pageSwipeInProgress = true
                        homePager.dispatchRawDelta(pageDistance - pagerDrag)
                        pagerDrag = pageDistance
                    }
                    smartDrag = abs(distance).coerceIn(0f, 1f).takeIf {
                        adjacent !in homeLayout.pages.indices && gestures[direction] == HomeAction.SmartSpace
                    }
                }
            },
            smartSpaceDirections = gestures.filterValues { it == HomeAction.SmartSpace }.keys,
            drawerDirections = gestures.filterValues { it == HomeAction.Drawer }.keys,
            onDrawerRelease = { velocity -> settleDrawer(drawerMotion.position, velocity) },
            onSwipe = { direction ->
                val adjacent = when (direction) {
                    SwipeDirection.Left -> homeLayout.pageIndex + 1
                    SwipeDirection.Right -> homeLayout.pageIndex - 1
                    else -> -1
                }
                if (adjacent in homeLayout.pages.indices) {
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
        val homeStudioVisible = screen == LauncherScreen.Home && !studioVisible
        HomeLayer(
            layout = homeLayout,
            widgets = homeWidgetSettings,
            androidWidget = homeWidgets,
            weather = weather,
            media = media,
            host = homeHost,
            pager = homePager,
            appsByKey = indexed,
            dock = dock,
            icons = icons,
            conditions = HomeConditions(
                inFront = homeStudioVisible && !drawerVisible && !smartVisible,
                homeScreen = homeStudioVisible,
                studioVisible = studioVisible,
                longPressOpensStudio = shellConditions.homeLongPress,
                atmosphereVisible = shellConditions.homeAtmosphere,
                dockGestureEnabled = shellConditions.dockGesture,
                hiddenFromAccessibility = drawerOpen || smartOpen || searchOpen || screen == LauncherScreen.Entertainment ||
                    ((studioOpen || showHomeStudio) && !editingHome),
            ),
            studio = if (showHomeStudio) HomeStudioFrame({ studioPosition.value }, { expandedHomeScale }, landscape) else null,
            exposure = {
                if (drawerOpen && shell.drag != null) {
                    // The drawer hides its own contents while dragging a shortcut over Home.
                    null
                } else if (!drawerOpen && !smartOpen && (!studioOpen || studio.overHome || preview != null || previewDrawerPosition > 0f)) {
                    drawerMotion.homeExposure(smartPosition, previewDrawerPosition)
                } else HomeExposure.Hidden
            },
            onWidth = { homeWidthPx.intValue = it },
            footerHeight = footerHeight,
            onFooterHeight = { homeFooterHeight = it },
            drag = shell.drag,
            gridBounds = pageGridBounds,
            editBoard = editBoard.takeIf { editingHome },
            widgetDrag = HomeWidgetDrag(directWidgetBoard, widgetDragOrigin, widgetEdgePage, widgetMoving) { widgetEdgePage = null },
            dockRevealed = dockRevealed,
            onDockReveal = { dockRevealed = it },
            goToPage = ::goToPage,
            openStudio = { openStudio(false, overHome = true) },
            openSmartSpace = { screen = LauncherScreen.Smart },
            openWeatherDetails = {
                shell.requestWeatherDetails()
                screen = LauncherScreen.Smart
            },
            chooseCity = shell::chooseCity,
            openControlCenter = shell::openControlCenter,
            openEntertainment = ::openEntertainmentMode,
            removeWidget = ::removeHomeWidget,
            pickAppWidget = pickAppWidget,
            canPickAppWidget = canPickAppWidget,
            updateDrag = ::updateShortcutDrag,
            finishDrag = ::finishShortcutDrag,
            openSearch = { screen = LauncherScreen.Search },
            modifier = homeSwipeModifier,
            surface = if (searchVisible && !entertainmentActive) Modifier.graphicsLayer {
                // Blurs Home and its Dock under the global search; the wallpaper blurs in GlobalSearchLayer.
                val radius = 24.dp.toPx() * searchPosition.value
                renderEffect = if (radius > .5f) BlurEffect(radius, radius, TileMode.Clamp) else null
            } else if (glassLayers && entertainmentActive) Modifier.graphicsLayer {
                // Entertainment Mode is translucent in the glass styles, so Home fades out under it, with the
                // entry, the exit and the Back gesture, and leaves only the blurred wallpaper.
                alpha = entertainmentTransition.offset.value.coerceIn(0f, 1f)
            } else Modifier,
        )
        // Glass styles blur the wallpaper behind the Drawer, Smart Space, Studio and Entertainment Mode, in one place, since each
        // blur sets the same window flag. The global search has its own blur.
        val studioBlurs = studioVisible && (!studio.overHome || studio.homeSettingsExpanded || studioSheetShown)
        if (glassLayers && (!searchVisible || entertainmentActive) && (drawerVisible || smartVisible || studioBlurs || entertainmentActive)) {
            WallpaperBlur {
                val studioBlur = when {
                    !studioBlurs -> 0f
                    !studio.overHome -> studioPosition.value
                    // The Studio sheet of edit mode; the smaller Pages panel (.36) leaves the wallpaper sharp.
                    else -> ((expandedHomeScale - .36f) / .64f).coerceAtLeast(0f)
                }
                val entertainmentBlur = if (entertainmentActive) 1f - entertainmentTransition.offset.value else 0f
                maxOf(drawerMotion.position, smartPosition, studioBlur, entertainmentBlur)
            }
        }
        if (drawerVisible || preview == StudioPreviewTarget.Drawer || previewDrawerPosition > 0f) {
            DrawerLayer(
                motion = drawerMotion,
                previewPosition = { previewDrawerPosition },
                open = drawerOpen,
                settings = drawerSettings,
                apps = apps,
                appsLoaded = appsLoaded,
                dock = dock,
                icons = icons,
                grid = grid,
                gridFull = homeLayout.placement(homeLayout.pages[homeLayout.pageIndex]).firstFree() == null,
                dragging = shell.drag != null,
                close = { screen = LauncherScreen.Home },
                onRelease = ::settleDrawer,
                launch = ::launch,
                toggleGrid = { homeLayout.toggleApp(it.key) },
                toggleFavorite = { app ->
                    if (app in dock) saveDock(dock - app)
                    else if (dock.size < 4) saveDock(dock + app)
                },
                updateDrag = ::updateShortcutDrag,
                finishDrag = ::finishShortcutDrag,
                pickAppWidget = pickAppWidget,
                canPickAppWidget = canPickAppWidget,
            )
        }
        shell.drag?.let { ShortcutDragIcon(it, icons) }
        if (smartVisible) {
            SmartLayer(
                position = { smartPosition },
                open = smartOpen,
                resumed = resumed,
                apps = apps,
                host = smartHost,
                weather = weather,
                media = media,
                settings = smartSettings,
                weatherDetailsRequested = shell.weatherDetailsRequested,
                weatherDetailsOpened = shell::weatherDetailsOpened,
                chooseWeather = shell::chooseCity,
                openStudio = { openStudio(true) },
                openControlCenter = shell::openControlCenter,
                close = { screen = LauncherScreen.Home },
                onSwipeProgress = { distance -> smartDrag = distance?.let { 1f - it } },
                covered = {
                    if (studio.fromSmart && !studio.overHome && showStudioControls) studioPosition.value else 0f
                },
            )
        }
        EntertainmentLayer(
            transition = entertainmentTransition,
            active = entertainmentActive,
            closing = closingEntertainment,
            host = entertainment,
            music = entertainmentMusic,
            extras = entertainmentExtras,
            stats = entertainmentApps,
            originalTheme = theme.palette,
            resumed = resumed,
            apps = apps,
            icons = icons,
            mediaAccess = media.access,
            widgets = entertainmentWidgets,
            widgetProviders = musicWidgetProviders,
            packageManager = packageManager,
            actions = entertainmentActions,
            exit = { entertainmentExitRequested = true },
            openSearch = { screen = LauncherScreen.EntertainmentSearch },
            underSearch = { if (entertainmentActive && searchVisible) searchPosition.value else 0f },
            searchOpen = entertainmentSearch,
        )
        // The search sits above Entertainment Mode when opened from it, and above Home otherwise.
        if (searchVisible) {
            GlobalSearchLayer(
                position = { searchPosition.value },
                open = searchOpen,
                resumed = resumed,
                apps = apps,
                icons = icons,
                memory = searchMemory,
                launchHistory = launchHistory,
                // From Entertainment Mode an app opens as the mode opens its own, so the mode is there on return.
                launch = { app ->
                    when (screen) {
                        LauncherScreen.EntertainmentSearch -> {
                            entertainmentActions.launch(app)
                            screen = LauncherScreen.Entertainment
                        }
                        LauncherScreen.Search -> launch(app)
                        // A search fading out no longer takes taps.
                        else -> Unit
                    }
                },
                // Only an open search closes: a second tap on the search while it fades out must not move on from
                // where the first one returned, such as from Entertainment Mode to Home.
                close = {
                    when (screen) {
                        LauncherScreen.EntertainmentSearch -> screen = LauncherScreen.Entertainment
                        LauncherScreen.Search -> screen = LauncherScreen.Home
                        else -> Unit
                    }
                },
                // Over Entertainment Mode the wallpaper is already blurred by the mode.
                blurWallpaper = !entertainmentActive,
                onDrawn = { searchReady = true },
            )
        }
        BackHandler(enabled = entertainmentSearch) { screen = LauncherScreen.Entertainment }
        if (showStudioControls) {
            StudioLayer(
                navigation = studio,
                position = { studioPosition.value },
                open = studioOpen,
                overHome = showHomeStudio,
                visible = showStudioControls,
                editingHome = editingHome,
                editBoard = editBoard,
                pages = StudioPageControls(homeLayout, homePager, homeScope, ::goToPage) { pageGridBounds.remove(it) },
                host = studioHost,
                chooseCity = shell::chooseCity,
                chooseAndroidWidget = { shell.pickWidget() },
                close = ::closeStudio,
            )
        }
        if (editingHome) editBoard.drag?.let { move ->
            // Widgets and large folders lift and follow the finger themselves; icons get a name tag.
            val key = (move.source as? HomeEditTarget.Grid)?.slot?.let { homeLayout.pages.getOrNull(homeLayout.pageIndex)?.slots?.getOrNull(it) }
            val lifted = key != null && (key in homeLayout.widgets || !itemSpan(key, homeLayout.folders, homeLayout.widgets).isSingle)
            if (!lifted) HomeEditGhost(move)
        }
        // On another page the lifted widget stays behind on its own, so a card of its size follows the finger.
        if (widgetEdgePage != null) directWidgetBoard.drag?.let { HomeEditGhost(it, lifted = true) }
        StudioPreviewLayer(preview, studio)
        WidgetUndoBar(undoWidget != null, ::undoWidgetRemoval, Modifier.align(Alignment.BottomCenter))
    }
    ShellOverlays(
        shell = shell,
        resumed = resumed,
        widgetProviders = { app -> app?.let(::widgetsForApp) ?: appWidgetProviders },
        packageManager = packageManager,
        venOSWidgets = listOf(
            VenOSWidgetChoice(
                HomeWidgetKind.Summary.name, stringResource(HomeWidgetKind.Summary.label),
                stringResource(R.string.home_widget_summary_detail), "${homeLayout.columns} × 2",
            ),
            VenOSWidgetChoice(
                HomeWidgetKind.Controls.name, stringResource(HomeWidgetKind.Controls.label),
                stringResource(R.string.home_widget_controls_detail), "${homeLayout.columns} × 1",
            ),
        ),
        chooseWidget = homeWidgets::choose,
        chooseVenOSWidget = { choice ->
            val kind = HomeWidgetKind.valueOf(choice.key)
            val page = homeLayout.addWidget(HomeWidget(kind, kind.defaultSpan(homeLayout.columns)), newHomeWidgetKey())
            if (page == null) Toast.makeText(context, R.string.msg_no_room_widget, Toast.LENGTH_SHORT).show()
            else if (page != homeLayout.pageIndex) goToPage(page)
        },
        useLocation = ::requestAutomaticWeather,
        choosePlace = weather::selectPlace,
    )
}
