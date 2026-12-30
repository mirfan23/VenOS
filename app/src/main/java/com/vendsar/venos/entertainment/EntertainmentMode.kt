package com.vendsar.venos.entertainment

import android.graphics.Bitmap
import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.vendsar.venos.home.FooterIndicator
import com.vendsar.venos.home.HomePageIndicator
import com.vendsar.venos.media.MusicBackgroundUsage
import com.vendsar.venos.media.MusicListeningSlice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import com.vendsar.venos.NavigationService
import com.vendsar.venos.R
import com.vendsar.venos.appearance.AdaptiveColorEngine
import com.vendsar.venos.appearance.AdaptiveColors
import com.vendsar.venos.appearance.GlassStyle
import com.vendsar.venos.appearance.LauncherPalette
import com.vendsar.venos.appearance.floatingSheet
import com.vendsar.venos.appearance.glassBorder
import com.vendsar.venos.appearance.glassCard
import com.vendsar.venos.appearance.glassInset
import com.vendsar.venos.appearance.backdropAlpha
import com.vendsar.venos.appearance.sheet
import com.vendsar.venos.appearance.styled
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.animateLauncherPalette
import com.vendsar.venos.controls.ControlCenterSheet
import com.vendsar.venos.launcher.AppTile
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.media.EntertainmentPlayback
import com.vendsar.venos.media.EntertainmentQueueAction
import com.vendsar.venos.media.EntertainmentQueueControl
import com.vendsar.venos.media.YouTubeMusicPackage
import com.vendsar.venos.media.track

private enum class EntertainmentTab(val label: Int, val icon: Int) {
    Home(R.string.ent_tab_home, R.drawable.entertainment_badge),
    Music(R.string.ent_tab_music, R.drawable.ss_music),
    Games(R.string.ent_tab_games, R.drawable.entertainment_game),
}

internal data class EntertainmentQueueItem(
    val id: Long,
    val title: String,
    val artist: String?,
    val artwork: Bitmap?,
    val durationMs: Long?,
)

/**
 * The colours of Entertainment Mode for [profile]. [style] is the glass style of VenOS panels: the VenOS palette
 * profile takes Home's styled colours, and the other profiles keep their own colours in that style.
 */
internal fun entertainmentChromePalette(
    theme: LauncherPalette,
    profile: EntertainmentProfile,
    customColor: Color = DefaultEntertainmentCustomColor,
    style: GlassStyle = GlassStyle.Default,
): LauncherPalette = if (profile == EntertainmentProfile.FollowVenOS) theme.styled(style)
else profileColors(theme, profile, customColor).copy(style = style)

private fun profileColors(theme: LauncherPalette, profile: EntertainmentProfile, customColor: Color): LauncherPalette = when (profile) {
    EntertainmentProfile.FollowVenOS -> theme
    EntertainmentProfile.Original -> LauncherPalette.adaptive(
        AdaptiveColors(
            base = 0xFF08090B.toInt(),
            surface = 0xFF15171B.toInt(),
            glass = 0xFF22252B.toInt(),
            primary = theme.primary.toArgb(),
            accent = theme.accent.toArgb(),
            atmosphere = 0xFF4ACBEE.toInt(),
        ),
    )
    EntertainmentProfile.Night -> LauncherPalette.adaptive(
        AdaptiveColors(
            base = 0xFF0D0917.toInt(),
            surface = 0xFF1D1631.toInt(),
            glass = 0xFF322748.toInt(),
            primary = 0xFFC4ACFF.toInt(),
            accent = 0xFFD1B7FF.toInt(),
            atmosphere = 0xFF9563FA.toInt(),
        ),
    )
    EntertainmentProfile.Relaxed -> LauncherPalette.adaptive(
        AdaptiveColors(
            base = 0xFF081410.toInt(),
            surface = 0xFF142921.toInt(),
            glass = 0xFF253E32.toInt(),
            primary = 0xFF9EDFC1.toInt(),
            accent = 0xFFAFE5BE.toInt(),
            atmosphere = 0xFF5CCD92.toInt(),
        ),
    )
    EntertainmentProfile.Custom -> LauncherPalette.adaptive(
        AdaptiveColors(
            base = lerp(Color(0xFF08090B), customColor, .08f).toArgb(),
            surface = lerp(Color(0xFF15171B), customColor, .15f).toArgb(),
            glass = lerp(Color(0xFF22252B), customColor, .20f).toArgb(),
            primary = lerp(customColor, Color.White, .52f).toArgb(),
            accent = lerp(customColor, Color.White, .62f).toArgb(),
            atmosphere = customColor.toArgb(),
        ),
    )
}

internal fun entertainmentApps(apps: List<LauncherApp>): List<LauncherApp> {
    val exactPackages = setOf(
        "com.google.android.youtube", "com.google.android.apps.youtube.music", "com.android.chrome",
        "com.whatsapp", "com.whatsapp.w4b", "com.android.camera", "com.android.camera2",
        "com.google.android.GoogleCamera", "com.google.android.apps.photos", "com.miui.gallery",
    )
    return apps.filter { app ->
        app.component.packageName in exactPackages ||
            app.isEntertainmentGame() ||
            app.label.contains("youtube", ignoreCase = true) ||
            app.label.contains("camera", ignoreCase = true) ||
            app.label.contains("kamera", ignoreCase = true) ||
            app.label.contains("gallery", ignoreCase = true) ||
            app.label.contains("galeri", ignoreCase = true) ||
            app.label.contains("whatsapp", ignoreCase = true)
    }.distinctBy(LauncherApp::key).sortedBy { app ->
        when (app.component.packageName) {
            "com.whatsapp", "com.whatsapp.w4b" -> 0
            "com.google.android.youtube", YouTubeMusicPackage -> 1
            else -> 2
        }
    }
}

@Composable
internal fun entertainmentPalette(artwork: Bitmap?, fallback: LauncherPalette): LauncherPalette {
    val extracted by produceState<Pair<Bitmap, LauncherPalette?>?>(null, artwork) {
        if (artwork == null) {
            value = null
        } else {
            val previous = value
            value = withContext(Dispatchers.Default) {
                artwork to runCatching {
                    if (previous != null && artwork.sameAs(previous.first)) previous.second
                    else artwork.launcherPalette()
                }.getOrNull()
            }
        }
    }
    // Artwork colours keep the glass style of [fallback].
    return animateLauncherPalette((if (artwork == null) fallback else extracted?.second ?: fallback).copy(style = fallback.style))
}

private fun Bitmap.launcherPalette(): LauncherPalette? {
    val scale = minOf(1f, 96f / maxOf(width, height))
    val sample = Bitmap.createScaledBitmap(this, (width * scale).toInt().coerceAtLeast(1),
        (height * scale).toInt().coerceAtLeast(1), true)
    val readable = if (sample.config == Bitmap.Config.HARDWARE) sample.copy(Bitmap.Config.ARGB_8888, false) else sample
    val pixels = IntArray(readable.width * readable.height)
    readable.getPixels(pixels, 0, readable.width, 0, 0, readable.width, readable.height)
    return AdaptiveColorEngine.fromPixels(pixels, readable.width, readable.height)?.let(LauncherPalette::adaptive)
}

@Composable
internal fun EntertainmentMode(
    originalTheme: LauncherPalette,
    extras: EntertainmentExtras,
    resumed: Boolean,
    apps: List<LauncherApp>,
    selectedAppKeys: List<String>?,
    lastPlayedGameKey: String?,
    gameUsage: GameUsage,
    entertainmentUsage: GameUsage,
    statsApps: Map<String, LauncherApp>,
    statsCategories: Map<String, EntertainmentCategory>,
    statsExtraPackages: Set<String>,
    saveStatsExtraPackages: (Set<String>) -> Unit,
    listening: List<MusicListeningSlice>?,
    musicBackground: MusicBackgroundUsage,
    openUsageAccess: () -> Unit,
    openDigitalWellbeing: () -> Unit,
    saveAppKeys: (List<String>?) -> Unit,
    icons: LauncherIcons,
    music: EntertainmentPlayback?,
    musicPalette: LauncherPalette,
    mediaAccess: Boolean,
    canResumeMusic: Boolean,
    requestMediaAccess: () -> Unit,
    onMedia: (Long) -> Unit,
    onSeek: (EntertainmentPlayback, Long) -> Unit,
    selectQueueItem: (Long) -> Unit,
    onQueueAction: (EntertainmentQueueAction) -> Unit,
    removeQueueItem: (EntertainmentPlayback, Long) -> Unit,
    openMusic: () -> Unit,
    searchMusic: (String) -> Unit,
    openLibrary: () -> Unit,
    launch: (LauncherApp) -> Unit,
    exitMode: () -> Unit,
    onExitBackProgress: (Float?) -> Unit,
    musicWidget: (@Composable () -> Unit)?,
    configureWidget: (() -> Unit)?,
    removeWidget: (() -> Unit)?,
    /** Opens the app search, which stands in for the Drawer here; null hides the pill. */
    openSearch: (() -> Unit)? = null,
    /** True while the app search is open over the mode: Back goes to the search. */
    covered: Boolean = false,
) {
    val palette = LocalLauncherPalette.current
    val appContext = LocalContext.current.applicationContext
    val banners = remember(appContext) { GameBannerStore(appContext) }
    val byKey = remember(apps) { apps.associateBy(LauncherApp::key) }
    val layout = remember(apps, selectedAppKeys) {
        selectedAppKeys ?: entertainmentApps(apps).map(LauncherApp::key)
    }
    val visible = layout.mapNotNull(byKey::get)
    val games = visible.filter(LauncherApp::isEntertainmentGame)
    val lastPlayedGame = lastPlayedGameKey?.let(byKey::get)?.takeIf(LauncherApp::isEntertainmentGame)
    val featuredGame = lastPlayedGame?.takeIf { it in games } ?: games.firstOrNull()
    val gameRows = games.filterNot { it == featuredGame }.chunked(2)
    val gameListState = rememberLazyListState()
    val musicListState = rememberLazyListState()
    val homeListState = rememberLazyListState()
    val statsListState = rememberLazyListState()
    val statsState = rememberSaveableStateHolder()
    var statsOpen by rememberSaveable { mutableStateOf(false) }
    var statsPeriod by rememberSaveable { mutableStateOf(GameUsagePeriod.Today) }
    var musicStatsPeriod by rememberSaveable { mutableStateOf(GameUsagePeriod.Today) }
    var gameStatsPeriodRequest by remember { mutableStateOf<Pair<GameUsagePeriod, Int>?>(null) }
    var statsReturnTab by rememberSaveable { mutableStateOf<EntertainmentTab?>(null) }
    val gameStatsIndex = 1 + (if (featuredGame != null) 1 else 0) +
        (if (games.isEmpty()) 1 else gameRows.size)
    val gamesByPackage = remember(apps) {
        apps.filter { it.profileSerial == null && it.isEntertainmentGame() }
            .associateBy { it.component.packageName }
    }
    val shortcutRows = visible.filterNot(LauncherApp::isEntertainmentGame).chunked(4)
    val appsByPackage = remember(apps) { apps.associateBy { it.component.packageName } }
    val socialApps = remember(apps) {
        fun socialApp(vararg packages: String): LauncherApp? {
            val candidates = apps.filter { it.component.packageName in packages }
            return packages.firstNotNullOfOrNull { name ->
                candidates.firstOrNull { it.component.packageName == name && it.profileSerial == null }
            } ?: candidates.firstOrNull()
        }
        listOfNotNull(
            socialApp("com.whatsapp", "com.whatsapp.w4b"),
            socialApp("org.telegram.messenger", "org.telegram.messenger.web"),
        )
    }
    val cameraApp = remember(apps) {
        apps.firstOrNull { app ->
            app.component.packageName in setOf("com.android.camera", "com.android.camera2", "com.google.android.GoogleCamera") ||
                app.label.contains("camera", ignoreCase = true) || app.label.contains("kamera", ignoreCase = true)
        }
    }
    val pager = rememberPagerState { EntertainmentTab.entries.size }
    val scope = rememberCoroutineScope()
    val tab = EntertainmentTab.entries[pager.currentPage]
    var statsNavigation by remember { mutableStateOf<Job?>(null) }
    fun goTo(page: EntertainmentTab) {
        statsNavigation?.cancel()
        statsOpen = false
        statsReturnTab = null
        scope.launch { pager.animateScrollToPage(page.ordinal, animationSpec = tween(250)) }
    }
    fun openSpecializedStats(category: EntertainmentCategory) {
        val page = when (category) {
            EntertainmentCategory.Music -> EntertainmentTab.Music
            EntertainmentCategory.Games -> EntertainmentTab.Games
            else -> return
        }
        statsNavigation?.cancel()
        statsReturnTab = page
        statsOpen = false
        if (page == EntertainmentTab.Music) musicStatsPeriod = statsPeriod
        else gameStatsPeriodRequest = statsPeriod to ((gameStatsPeriodRequest?.second ?: 0) + 1)
        statsNavigation = scope.launch {
            pager.animateScrollToPage(page.ordinal, animationSpec = tween(250))
            if (page == EntertainmentTab.Music) musicListState.animateScrollToItem(1)
            else gameListState.animateScrollToItem(gameStatsIndex)
        }
    }
    fun returnToStats() {
        statsNavigation?.cancel()
        statsReturnTab = null
        statsOpen = true
        scope.launch { pager.animateScrollToPage(EntertainmentTab.Home.ordinal, animationSpec = tween(250)) }
    }
    LaunchedEffect(pager.settledPage, pager.isScrollInProgress, statsReturnTab) {
        val target = statsReturnTab ?: return@LaunchedEffect
        if (!pager.isScrollInProgress && pager.settledPage != target.ordinal && statsNavigation?.isActive != true) {
            statsReturnTab = null
        }
    }
    var editing by rememberSaveable { mutableStateOf(false) }
    var extraAppsOpen by rememberSaveable { mutableStateOf(false) }
    var socialOpen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var profilesOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var searchFocused by remember { mutableStateOf(false) }
    var queueSearchFocused by remember { mutableStateOf(false) }
    var queueSearchBounds by remember { mutableStateOf(Rect.Zero) }
    var imeWasVisible by remember { mutableStateOf(false) }
    var searchBounds by remember { mutableStateOf(Rect.Zero) }
    var pageOrigin by remember { mutableStateOf(Offset.Zero) }
    fun submitMusicSearch() {
        val text = query.trim()
        focus.clearFocus()
        if (text.isNotEmpty()) searchMusic(text)
    }
    var queueOpen by rememberSaveable { mutableStateOf(false) }
    var queueBackProgress by remember { mutableStateOf<Float?>(null) }
    val queueOffset by animateFloatAsState(
        targetValue = queueBackProgress ?: if (queueOpen) 0f else 1f,
        animationSpec = if (queueBackProgress != null) snap() else tween(if (queueOpen) 280 else 240),
        label = "Posisi halaman antrean",
    )
    val queueVisible = queueOpen || queueOffset < 1f
    var statsBackProgress by remember { mutableStateOf<Float?>(null) }
    val statsOffset by animateFloatAsState(
        targetValue = statsBackProgress ?: if (statsOpen) 0f else 1f,
        animationSpec = if (statsBackProgress != null) snap() else tween(if (statsOpen) 280 else 240),
        label = "Entertainment statistics navigation",
    )
    val statsVisible = statsOpen || statsOffset < 1f
    val tabsActive = !queueVisible && !statsVisible
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    LaunchedEffect(tab, tabsActive, editing) {
        if (searchFocused && (tab != EntertainmentTab.Music || !tabsActive || editing)) focus.clearFocus()
    }
    LaunchedEffect(imeVisible) {
        if (!imeVisible && imeWasVisible && (searchFocused || queueSearchFocused)) focus.clearFocus()
        imeWasVisible = imeVisible
    }
    val backTarget = when {
        (queueSearchFocused && queueOpen) || (searchFocused && !queueOpen) -> EntertainmentBack.Search
        queueOpen -> EntertainmentBack.Queue
        statsOpen -> EntertainmentBack.Statistics
        statsReturnTab != null -> EntertainmentBack.StatisticsReturn
        pager.currentPage != 0 || pager.isScrollInProgress -> EntertainmentBack.Tab
        else -> EntertainmentBack.Exit
    }
    fun updateBack(target: EntertainmentBack, progress: Float?) {
        when (target) {
            EntertainmentBack.Queue -> queueBackProgress = progress
            EntertainmentBack.Statistics -> statsBackProgress = progress
            EntertainmentBack.Exit -> onExitBackProgress(progress)
            else -> Unit
        }
    }
    fun commitBack(target: EntertainmentBack) {
        when (target) {
            EntertainmentBack.Search -> focus.clearFocus()
            EntertainmentBack.Queue -> queueOpen = false
            EntertainmentBack.Statistics -> statsOpen = false
            EntertainmentBack.StatisticsReturn -> returnToStats()
            EntertainmentBack.Tab -> goTo(EntertainmentTab.Home)
            EntertainmentBack.Exit -> exitMode()
        }
    }
    val latestBackTarget by rememberUpdatedState(backTarget)
    val latestBackProgress by rememberUpdatedState(::updateBack)
    val latestBackCommit by rememberUpdatedState(::commitBack)
    val useQueueEdgeOverlay = (queueOpen && !queueSearchFocused || statsOpen) && !imeVisible && !extraAppsOpen
    DisposableEffect(useQueueEdgeOverlay, statsOpen) {
        if (useQueueEdgeOverlay) {
            NavigationService.setQueueEdgeBackHandler { progress, committed ->
                if (statsOpen) {
                    statsBackProgress = progress?.let { abs(it) }
                    if (committed) statsOpen = false
                } else {
                    queueBackProgress = progress?.let { abs(it) }
                    if (committed) queueOpen = false
                }
            }
        }
        onDispose {
            if (useQueueEdgeOverlay) {
                NavigationService.setQueueEdgeBackHandler(null)
                queueBackProgress = null
                statsBackProgress = null
            }
        }
    }
    PredictiveBackHandler(enabled = !covered && !editing && !socialOpen && !settingsOpen && !profilesOpen && !extraAppsOpen) { events ->
        val target = latestBackTarget
        try {
            events.collect { latestBackProgress(target, it.progress) }
            latestBackCommit(target)
        } finally {
            latestBackProgress(target, null)
        }
    }

    // In the glass styles the pages that slide over the mode have no backdrop of their own, so what they cover
    // fades out as they arrive, as Smart Space does under Studio.
    val glass = palette.style != GlassStyle.Default
    Box(
        Modifier.fillMaxSize().clipToBounds().entertainmentBackground(palette)
            .pointerInput(editing, socialOpen, settingsOpen, profilesOpen, extraAppsOpen, direction) {
                if (editing || socialOpen || settingsOpen || profilesOpen || extraAppsOpen) return@pointerInput
                val edge = 24.dp.toPx()
                val travel = 104.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    // The pager owns swipes starting away from either edge.
                    val inwardSign = when {
                        down.position.x <= edge -> 1
                        down.position.x >= size.width - edge -> -1
                        else -> return@awaitEachGesture
                    }
                    val target = latestBackTarget
                    val startingPage = pager.settledPage
                    var dragging = false
                    var committed = false
                    var lastInward = 0f
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (event.changes.any { it.id != down.id && it.pressed } || change.isConsumed) break
                            val offset = change.position - down.position
                            val inward = offset.x * inwardSign
                            if (!dragging) {
                                if (!change.pressed) break
                                if (abs(offset.y) > viewConfiguration.touchSlop && abs(offset.y) >= inward) break
                                if (inward < -viewConfiguration.touchSlop) break
                                if (inward <= viewConfiguration.touchSlop) continue
                                dragging = true
                            }
                            change.consume()
                            if (!change.pressed) {
                                if (inward >= travel) {
                                    latestBackCommit(target)
                                    committed = true
                                }
                                break
                            }
                            if (target == EntertainmentBack.Tab) {
                                val distance = inward.coerceAtLeast(0f)
                                pager.dispatchRawDelta(lastInward - distance)
                                lastInward = distance
                            } else {
                                latestBackProgress(target, (inward / size.width).coerceIn(0f, 1f))
                            }
                        }
                    } finally {
                        if (dragging) {
                            latestBackProgress(target, null)
                            if (target == EntertainmentBack.Tab && !committed) {
                                scope.launch { pager.animateScrollToPage(startingPage, animationSpec = tween(250)) }
                            }
                        }
                    }
                }
            }
            .onGloballyPositioned { pageOrigin = it.localToRoot(Offset.Zero) }
            .pointerInput(focus) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val bounds = when {
                        queueOpen && queueSearchFocused -> queueSearchBounds
                        !queueOpen && searchFocused -> searchBounds
                        else -> return@awaitEachGesture
                    }
                    if (bounds.contains(pageOrigin + down.position)) return@awaitEachGesture
                    do {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                        if (!change.pressed) {
                            focus.clearFocus()
                            break
                        }
                    } while (true)
                }
            },
    ) {
        Column(
            Modifier.fillMaxSize()
                .then(if (glass && queueVisible) Modifier.graphicsLayer { alpha = queueOffset } else Modifier)
                .then(if (queueVisible) Modifier.semantics { hideFromAccessibility() } else Modifier)
                .safeDrawingPadding().clickable(interactionSource = null, indication = null, enabled = tabsActive) { }
                .testTag("entertainment-mode").padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ven", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("OS", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = palette.accent)
                }
                Box(Modifier.width(1.dp).height(20.dp).background(Color.White.copy(alpha = .28f)))
                Text(stringResource(R.string.ent_mode_subtitle), modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Image(
                            painter = painterResource(R.drawable.entertainment_header_art),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp).clip(CircleShape),
                        )
                        Text(
                        when (tab) {
                            EntertainmentTab.Home -> stringResource(R.string.ent_mode_title)
                            EntertainmentTab.Music -> stringResource(R.string.ent_tab_music)
                            EntertainmentTab.Games -> stringResource(R.string.ent_tab_games)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(Modifier.padding(start = 44.dp).width(30.dp).height(3.dp)
                        .clip(CircleShape).background(palette.accent))
                }
                EntertainmentProfileButton(
                    profile = extras.profile,
                    enabled = tabsActive,
                    open = { profilesOpen = true },
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.glassCard(),
                    border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .18f))),
                ) {
                    IconButton(onClick = { settingsOpen = true }, enabled = tabsActive, modifier = Modifier.size(38.dp)) {
                        Icon(painterResource(R.drawable.ss_settings),
                            contentDescription = stringResource(R.string.ent_settings), tint = palette.accent)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.glassCard(),
                    border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .18f))),
                ) {
                    IconButton(onClick = exitMode, enabled = tabsActive, modifier = Modifier.size(38.dp)) {
                        Icon(painterResource(R.drawable.entertainment_exit),
                            contentDescription = stringResource(R.string.ent_exit), tint = Color.White)
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize()
                        .then(if (glass && statsVisible) Modifier.graphicsLayer { alpha = statsOffset } else Modifier)
                        .then(if (statsVisible) Modifier.semantics { hideFromAccessibility() } else Modifier),
                    userScrollEnabled = tabsActive && !editing,
                    beyondViewportPageCount = 1,
                    verticalAlignment = Alignment.Top,
                ) { index ->
                    val page = EntertainmentTab.entries[index]
                    val interactive = tabsActive && page == tab
                    EntertainmentPage(
                        modifier = Modifier
                            .zIndex(if (index == pager.currentPage) 1f else 0f)
                            .graphicsLayer {
                                val offset = index - pager.currentPage - pager.currentPageOffsetFraction
                                val distance = abs(offset)
                                alpha = (1f - distance).coerceIn(0f, 1f)
                                // Cancel most of the pager's travel while both pages are visible.
                                translationX = if (distance < 1f) {
                                    (14.dp.toPx() - size.width) * offset * direction
                                } else {
                                    0f
                                }
                            },
                        interactive = interactive,
                        listState = when (page) {
                            EntertainmentTab.Games -> gameListState
                            EntertainmentTab.Music -> musicListState
                            EntertainmentTab.Home -> homeListState
                        },
                        lockEnabled = interactive && resumed && !editing && !socialOpen && !settingsOpen && !profilesOpen && !imeVisible &&
                            !pager.isScrollInProgress && NavigationService.connected != null,
                    ) {
                        when (page) {
                            EntertainmentTab.Home -> {
                                item {
                                    EntertainmentWidget {
                                        HomeMusicCard(
                                            music, musicPalette, interactive, onMedia, onSeek, openMusic, onQueueAction,
                                            canResumeMusic, openQueue = { queueOpen = true },
                                        )
                                    }
                                }
                                item {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        EntertainmentCategoryChip(stringResource(R.string.ent_category_social), R.drawable.entertainment_social,
                                            modifier = Modifier.weight(1f), enabled = interactive && socialApps.isNotEmpty()) {
                                            socialOpen = true
                                        }
                                        EntertainmentCategoryChip(stringResource(R.string.ent_category_games), R.drawable.entertainment_game,
                                            modifier = Modifier.weight(1f), enabled = interactive) { goTo(EntertainmentTab.Games) }
                                        EntertainmentCategoryChip(stringResource(R.string.ent_category_music), R.drawable.ss_music,
                                            modifier = Modifier.weight(1f), enabled = interactive) { goTo(EntertainmentTab.Music) }
                                        EntertainmentCategoryChip(stringResource(R.string.ent_category_video), R.drawable.entertainment_video,
                                            modifier = Modifier.weight(1f), enabled = interactive && appsByPackage["com.google.android.youtube"] != null) {
                                            appsByPackage["com.google.android.youtube"]?.let(launch)
                                        }
                                        EntertainmentCategoryChip(stringResource(R.string.ent_category_camera), R.drawable.entertainment_camera,
                                            modifier = Modifier.weight(1f), enabled = interactive && cameraApp != null) {
                                            cameraApp?.let(launch)
                                        }
                                    }
                                }
                                if (lastPlayedGame != null) {
                                    item { Text(stringResource(R.string.ent_continue), style = MaterialTheme.typography.titleMedium) }
                                    item {
                                        ContinueGameBanner(lastPlayedGame, banners, icons, interactive, caption = stringResource(R.string.ent_last_played)) { launch(lastPlayedGame) }
                                    }
                                } else {
                                    item {
                                        EntertainmentWidget { Surface(color = palette.glassCard(), shape = RoundedCornerShape(22.dp), border = glassBorder()) {
                                            Column(Modifier.padding(12.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(stringResource(R.string.ent_continue_games), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                                    TextButton(onClick = { goTo(EntertainmentTab.Games) }, enabled = interactive) {
                                                        Text(stringResource(R.string.ent_see_all))
                                                    }
                                                }
                                                if (games.isEmpty()) Text(stringResource(R.string.ent_pick_games))
                                                else ShortcutRow(games.take(4), 4, icons, interactive, launch)
                                            }
                                        } }
                                    }
                                }
                                item(key = "entertainment-usage-today") {
                                    EntertainmentWidget {
                                        EntertainmentTodayCard(entertainmentUsage, statsCategories, interactive) { statsOpen = true }
                                    }
                                }
                                item { Text(stringResource(R.string.ent_favorite_apps), style = MaterialTheme.typography.titleMedium) }
                                if (shortcutRows.isEmpty()) item { Text(stringResource(R.string.ent_pick_shortcuts)) }
                                items(shortcutRows) { row ->
                                    ShortcutRow(row, 4, icons, interactive, launch, favorites = true)
                                }
                            }
                            EntertainmentTab.Music -> {
                                item {
                                    EntertainmentWidget {
                                        MusicCard(music, musicPalette, interactive, onMedia, onSeek, openMusic, onQueueAction, canResumeMusic,
                                            openQueue = { queueOpen = true }, artworkAbove = true)
                                    }
                                }
                                item(key = "music-usage-stats") {
                                    EntertainmentWidget {
                                        MusicStatsCard(listening, musicBackground, mediaAccess, requestMediaAccess, openUsageAccess, interactive, musicStatsPeriod) {
                                            musicStatsPeriod = it
                                        }
                                    }
                                }
                                item {
                                    Text(stringResource(R.string.ent_explore_music), style = MaterialTheme.typography.titleLarge)
                                    OutlinedTextField(
                                        value = query, onValueChange = { query = it },
                                        label = { Text(stringResource(R.string.ent_music_query)) },
                                        leadingIcon = { Icon(painterResource(R.drawable.ss_search), contentDescription = null) },
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier.fillMaxWidth()
                                            .onFocusChanged { searchFocused = it.isFocused }
                                            .onGloballyPositioned { searchBounds = it.boundsInRoot() },
                                        singleLine = true, enabled = interactive,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = { submitMusicSearch() }),
                                    )
                                    Row {
                                        TextButton(onClick = ::submitMusicSearch, enabled = interactive && query.isNotBlank()) {
                                            Text(stringResource(R.string.ent_search_music))
                                        }
                                        TextButton(onClick = openLibrary, enabled = interactive) { Text(stringResource(R.string.ent_library)) }
                                    }
                                }
                                if (!mediaAccess) item {
                                    TextButton(onClick = requestMediaAccess, enabled = interactive) { Text(stringResource(R.string.ent_media_access)) }
                                }
                                if (musicWidget != null) item { EntertainmentWidget { musicWidget() } }
                                if (configureWidget != null || removeWidget != null) item {
                                    Row {
                                        configureWidget?.let {
                                            TextButton(onClick = it, enabled = interactive) {
                                                Text(stringResource(if (removeWidget == null) R.string.ent_add_widget else R.string.ent_replace_widget))
                                            }
                                        }
                                        removeWidget?.let { TextButton(onClick = it, enabled = interactive) { Text(stringResource(R.string.ent_remove_widget)) } }
                                    }
                                }

                            }
                            EntertainmentTab.Games -> {
                                val artworkOffset = { pager.getOffsetDistanceInPages(index).coerceIn(-1f, 1f) * direction }
                                val featured = featuredGame
                                if (featured != null) {
                                    item(key = "featured") {
                                        ContinueGameBanner(
                                            featured, banners, icons, interactive, minHeight = 164.dp, artworkOffset = artworkOffset,
                                            caption = stringResource(
                                                if (featured == lastPlayedGame) R.string.ent_last_played
                                                else R.string.ent_continue_games,
                                            ),
                                        ) { launch(featured) }
                                    }
                                }
                                item(key = "game-library") {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            stringResource(R.string.ent_game_library_count, games.size),
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        TextButton(onClick = { editing = true }, enabled = interactive) {
                                            Text(stringResource(R.string.ent_edit))
                                        }
                                    }
                                }
                                if (games.isEmpty()) item { Text(stringResource(R.string.ent_pick_games)) }
                                items(gameRows, key = { it.first().key }) { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        row.forEach { game ->
                                            ContinueGameBanner(
                                                game, banners, icons, interactive, modifier = Modifier.weight(1f), showPlayIcon = false,
                                                artworkOffset = artworkOffset,
                                            ) { launch(game) }
                                        }
                                        if (row.size == 1) Box(Modifier.weight(1f))
                                    }
                                }
                                item(key = "game-usage-stats") {
                                    EntertainmentWidget {
                                        GameUsageDetails(gameUsage, gamesByPackage, icons, interactive, openUsageAccess, gameStatsPeriodRequest)
                                    }
                                }
                            }
                        }
                    }
                }
                if (statsVisible) statsState.SaveableStateProvider("entertainment-statistics") {
                    EntertainmentStatsPage(
                        modifier = Modifier.fillMaxSize().graphicsLayer { translationX = size.width * statsOffset * direction },
                        usage = entertainmentUsage,
                        apps = statsApps,
                        categories = statsCategories,
                        listState = statsListState,
                        period = statsPeriod,
                        onPeriod = { statsPeriod = it },
                        enabled = statsOpen,
                        openExtraApps = { extraAppsOpen = true },
                        openUsageAccess = openUsageAccess,
                        openDigitalWellbeing = openDigitalWellbeing,
                        onDrillIn = ::openSpecializedStats,
                        close = { statsOpen = false },
                    )
                }
            }
            // The search pill of Home, above the tabs as it sits above the Dock there. It makes way for the keyboard.
            if (openSearch != null) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !imeVisible && !queueVisible,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    enter = fadeIn(tween(160)) + scaleIn(tween(160), initialScale = .85f),
                    exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = .85f),
                ) {
                    HomePageIndicator(FooterIndicator.Search, 0, 1, openSearch, Modifier.height(24.dp).testTag("entertainment-search-pill"))
                }
            }
            Surface(
                color = palette.sheet(), shape = RoundedCornerShape(24.dp),
                border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .18f))),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(5.dp).drawWithCache {
                        val gap = 4.dp.toPx()
                        val tabWidth = (size.width - gap * (pager.pageCount - 1)) / pager.pageCount
                        val tint = palette.accent.copy(alpha = .22f)
                        onDrawBehind {
                            val progress = (pager.currentPage + pager.currentPageOffsetFraction)
                                .coerceIn(0f, (pager.pageCount - 1).toFloat())
                            val x = progress * (tabWidth + gap)
                            drawRoundRect(
                                tint,
                                topLeft = Offset(if (direction > 0) x else size.width - x - tabWidth, 0f),
                                size = Size(tabWidth, size.height),
                                cornerRadius = CornerRadius(size.height / 2),
                            )
                        }
                    },
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    EntertainmentTab.entries.forEach { page ->
                        TextButton(
                            onClick = { goTo(page) }, enabled = !queueVisible,
                            modifier = Modifier.weight(1f).clip(CircleShape)
                                .semantics { selected = tab == page },
                        ) {
                            val tint = if (tab == page) palette.accent else MaterialTheme.colorScheme.onSurface
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(painterResource(page.icon), contentDescription = null, Modifier.size(21.dp), tint = tint)
                                Text(stringResource(page.label), color = tint,
                                    fontWeight = if (tab == page) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
        if (queueVisible) {
            EntertainmentQueuePage(
                modifier = Modifier.fillMaxSize().graphicsLayer { translationX = size.width * queueOffset * direction },
                music = music,
                musicPalette = musicPalette,
                canResumeMusic = canResumeMusic,
                active = queueOpen,
                selectQueueItem = selectQueueItem,
                onQueueAction = onQueueAction,
                removeQueueItem = removeQueueItem,
                openMusic = openMusic,
                onMedia = onMedia,
                onSeek = onSeek,
                onSearchFocus = { queueSearchFocused = it },
                onSearchBounds = { queueSearchBounds = it },
                close = {
                    focus.clearFocus()
                    queueOpen = false
                },
            )
        }
    }
    if (extraAppsOpen) {
        ExtraStatsAppsDialog(
            apps = statsApps,
            selectedPackages = statsExtraPackages,
            icons = icons,
            dismiss = { extraAppsOpen = false },
            save = { packages ->
                saveStatsExtraPackages(packages)
                extraAppsOpen = false
            },
        )
    }
    if (socialOpen) {
        EntertainmentSocialSheet(socialApps, icons, dismiss = { socialOpen = false }, launch = launch)
    }
    if (settingsOpen) {
        ControlCenterSheet(
            resumed = resumed,
            dismiss = { settingsOpen = false },
            editApps = {
                settingsOpen = false
                editing = true
            },
        )
    }
    if (profilesOpen) {
        EntertainmentProfilesSheet(extras, originalTheme, dismiss = { profilesOpen = false })
    }
    if (editing) {
        EntertainmentAppEditor(
            apps, layout, icons, banners, showGames = tab == EntertainmentTab.Games, dismiss = { editing = false },
        ) { updated ->
            saveAppKeys(updated)
            editing = false
        }
    }
}

private enum class EntertainmentBack { Search, Queue, Statistics, StatisticsReturn, Tab, Exit }

@Composable
private fun EntertainmentPage(
    modifier: Modifier,
    interactive: Boolean,
    lockEnabled: Boolean,
    listState: LazyListState,
    content: LazyListScope.() -> Unit,
) {
    val lock by rememberUpdatedState(lockEnabled)
    Box(
        modifier.fillMaxSize()
            .then(if (interactive) Modifier else Modifier.semantics { hideFromAccessibility() })
            .lockOnEmptyDoubleTap({ lock && !listState.isScrollInProgress }),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/**
 * Locks the screen on a double tap that no child took: the gaps between cards, chips and icons, the section
 * titles and the space below the list. Buttons, icons and cards consume their own taps, and [EntertainmentWidget]
 * covers the plain parts of a card, so a double tap there never locks. It reads the Main pass, which reaches the
 * page after its children and before its ancestors: the pager and the launcher layers consume every down there,
 * so by the Final pass each tap looks taken.
 */
private fun Modifier.lockOnEmptyDoubleTap(enabled: () -> Boolean) = pointerInput(Unit) {
    var previousTapTime: Long? = null
    var previousTapPosition = Offset.Zero
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
        val earlierTapTime = previousTapTime
        previousTapTime = null
        if (down.isConsumed || !enabled()) return@awaitEachGesture
        var up: PointerInputChange? = null
        while (up == null) {
            val change = awaitPointerEvent(PointerEventPass.Main).changes.singleOrNull() ?: return@awaitEachGesture
            if (change.id != down.id || change.isConsumed ||
                (change.position - down.position).getDistance() > viewConfiguration.touchSlop
            ) return@awaitEachGesture
            if (change.changedToUpIgnoreConsumed()) up = change
        }
        if (up.uptimeMillis - down.uptimeMillis > viewConfiguration.longPressTimeoutMillis) return@awaitEachGesture
        if (earlierTapTime != null &&
            down.uptimeMillis - earlierTapTime in
                viewConfiguration.doubleTapMinTimeMillis..viewConfiguration.doubleTapTimeoutMillis &&
            (down.position - previousTapPosition).getDistance() <= viewConfiguration.touchSlop * 2
        ) {
            NavigationService.lockScreen()
        } else {
            previousTapTime = up.uptimeMillis
            previousTapPosition = down.position
        }
    }
}

/** A card of Entertainment Mode: a tap anywhere on it, even where it has no button, does not count toward locking. */
@Composable
private fun EntertainmentWidget(content: @Composable () -> Unit) {
    Box(Modifier.takesTaps()) { content() }
}

/** Takes every tap on this element, so the page's double tap to lock ignores it even while it is disabled. */
private fun Modifier.takesTaps() = pointerInput(Unit) {
    awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() }
}

/**
 * The backdrop of Entertainment Mode. In the glass styles it is a translucent shade over the wallpaper that the
 * launcher blurs, and a page drawn over the mode's own backdrop ([overlay]), such as the statistics or the
 * queue, draws none, so the shade does not double.
 */
internal fun Modifier.entertainmentBackground(palette: LauncherPalette, overlay: Boolean = false): Modifier {
    if (overlay && palette.style != GlassStyle.Default) return this
    return entertainmentBackdrop(palette)
}

private fun Modifier.entertainmentBackdrop(palette: LauncherPalette) = drawWithCache {
    val glow = palette.atmosphere ?: palette.accent
    val alpha = palette.style.backdropAlpha
    val backdrop = Brush.verticalGradient(
        0f to lerp(palette.scrim, glow, .12f).copy(alpha = alpha),
        .55f to palette.scrim.copy(alpha = alpha),
        1f to palette.scrim.copy(alpha = alpha),
    )
    val headerGlow = Brush.radialGradient(
        colors = listOf(glow.copy(alpha = .20f), glow.copy(alpha = 0f)),
        center = Offset(size.width * .22f, minOf(size.height * .08f, 64.dp.toPx())),
        radius = (size.width * .78f).coerceAtLeast(1f),
    )
    onDrawBehind {
        drawRect(backdrop)
        drawRect(headerGlow)
    }
}

@Composable
private fun EntertainmentQueuePage(
    modifier: Modifier,
    music: EntertainmentPlayback?,
    musicPalette: LauncherPalette,
    canResumeMusic: Boolean,
    active: Boolean,
    selectQueueItem: (Long) -> Unit,
    onQueueAction: (EntertainmentQueueAction) -> Unit,
    removeQueueItem: (EntertainmentPlayback, Long) -> Unit,
    openMusic: () -> Unit,
    onMedia: (Long) -> Unit,
    onSeek: (EntertainmentPlayback, Long) -> Unit,
    onSearchFocus: (Boolean) -> Unit,
    onSearchBounds: (Rect) -> Unit,
    close: () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val queue = music?.queue.orEmpty()
    // Rows play when tapped if the session selects them, or by skipping forward to them.
    val canSelect = music?.canSelectQueue == true || music?.supports(PlaybackState.ACTION_SKIP_TO_NEXT) == true
    var filter by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val visibleQueue = remember(queue, filter) {
        val term = filter.trim()
        queue.filter { it.title.contains(term, ignoreCase = true) || it.artist?.contains(term, ignoreCase = true) == true }
    }
    val currentIndex = visibleQueue.indexOfFirst { it.id == music?.activeQueueId }
    val headerItems = 2
    Column(
        modifier.entertainmentBackground(palette, overlay = true)
            .clickable(interactionSource = null, indication = null, enabled = active) { }
            .safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("entertainment-queue"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = close, enabled = active) {
                Icon(painterResource(R.drawable.ss_back), contentDescription = stringResource(R.string.ent_queue_back))
            }
            Text(stringResource(R.string.ent_queue), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        if (queue.isNotEmpty()) {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                label = { Text(stringResource(R.string.ent_queue_search)) },
                leadingIcon = { Icon(painterResource(R.drawable.ss_search), contentDescription = null) },
                trailingIcon = if (filter.isEmpty()) null else {{
                    IconButton(onClick = { filter = "" }, enabled = active) {
                        Icon(painterResource(R.drawable.entertainment_remove), contentDescription = stringResource(R.string.ent_clear_search))
                    }
                }},
                modifier = Modifier.fillMaxWidth()
                    .onFocusChanged { onSearchFocus(it.isFocused) }
                    .onGloballyPositioned { onSearchBounds(it.boundsInRoot()) },
                singleLine = true,
                enabled = active,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            )
            if (currentIndex >= 0) {
                TextButton(
                    onClick = {
                        focus.clearFocus()
                        scope.launch { listState.animateScrollToItem(currentIndex + headerItems) }
                    },
                    enabled = active,
                ) { Text(stringResource(R.string.ent_current_track)) }
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = listState,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item { MusicCard(music, musicPalette, active, onMedia, onSeek, openMusic, onQueueAction, canResumeMusic, compact = true) }
            val clear = music?.queueActions?.firstOrNull { it.control == EntertainmentQueueControl.Clear }
            item {
                if (clear != null && queue.isNotEmpty() && filter.isBlank()) {
                    TextButton(onClick = { onQueueAction(clear) }, enabled = active) { Text(stringResource(R.string.ent_clear_queue)) }
                }
                if (queue.isEmpty()) Text(stringResource(R.string.ent_queue_unavailable))
                else if (visibleQueue.isEmpty()) Text(stringResource(R.string.ent_queue_no_match))
                else Text(stringResource(R.string.ent_queue_count, visibleQueue.size), style = MaterialTheme.typography.titleMedium)
                if (queue.isNotEmpty()) {
                    Text(
                        stringResource(if (canSelect) R.string.ent_queue_edit_hint else R.string.ent_queue_manage_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = openMusic, enabled = active) {
                    Text(stringResource(R.string.ent_open_youtube_music))
                }
            }
            items(visibleQueue) { item ->
                val isCurrent = music?.activeQueueId == item.id
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isCurrent) palette.accent.copy(alpha = .14f) else Color.Transparent)
                        .semantics { selected = isCurrent }
                        .then(if (active && music?.canPlayQueueItem(item.id) == true) {
                            Modifier.clickable { selectQueueItem(item.id) }
                        } else Modifier)
                        .heightIn(min = 46.dp).padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(7.dp)).background(palette.panel),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (item.artwork != null) {
                            Image(item.artwork.asImageBitmap(), contentDescription = null,
                                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Icon(painterResource(R.drawable.ss_music), contentDescription = null, Modifier.size(16.dp),
                                tint = if (isCurrent) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall,
                            color = if (isCurrent) palette.accent else Color.White,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        item.artist?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    item.durationMs?.let {
                        Text(formatMusicTime(it), style = MaterialTheme.typography.labelMedium)
                    }
                    if (music?.removableQueueIds?.contains(item.id) == true) {
                        IconButton(onClick = { removeQueueItem(music, item.id) }, enabled = active) {
                            Icon(painterResource(R.drawable.entertainment_remove),
                                contentDescription = stringResource(R.string.ent_remove_track, item.title))
                        }
                    }
                }
            }
        }
    }
}

private fun entertainmentGameArtwork(packageName: String): Int? = when (packageName.lowercase()) {
    "com.mihoyo.genshinimpact", "com.mihoyo.yuanshen" -> R.drawable.entertainment_banner_genshin
    "com.aniplex.fategrandorder.en", "com.aniplex.fategrandorder" -> R.drawable.entertainment_banner_fgo
    "com.kurogame.wutheringwaves.global" -> R.drawable.entertainment_banner_wuthering
    "com.hoyoverse.hkrpgoversea", "com.mihoyo.hkrpg" -> R.drawable.entertainment_banner_star_rail
    "com.bandainamcoent.tensuramrkww", "com.bandainamcoent.tensuramrkjp" -> R.drawable.entertainment_banner_slime
    else -> if (packageName.isUmaMusumePackage()) R.drawable.entertainment_banner_umamusume
        else null
}

@Composable
private fun GameBannerArtwork(
    game: LauncherApp,
    banners: GameBannerStore,
    icons: LauncherIcons,
    fetch: Boolean,
    wide: Boolean,
    modifier: Modifier,
) {
    val packageName = game.component.packageName
    val bundled = entertainmentGameArtwork(packageName)
    val revision = banners.revision(packageName)
    val artwork by produceState<Bitmap?>(null, packageName, revision, fetch) {
        value = banners.load(packageName, fetch, bundled != null)
    }
    Crossfade(targetState = artwork, modifier = modifier, animationSpec = tween(220), label = "Game banner") { image ->
        when {
            image != null -> Image(
                remember(image) { image.asImageBitmap() }, null,
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.CenterEnd,
            )
            bundled != null -> Image(
                painterResource(bundled), null,
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.CenterEnd,
            )
            else -> {
                val pixels = with(LocalDensity.current) { 50.dp.roundToPx() }
                val icon by produceState(icons.cached(game, pixels), game, pixels) {
                    if (value == null) value = icons.load(game, pixels)
                }
                val colors = entertainmentPalette(icon, LocalLauncherPalette.current)
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(colors.scrim, colors.primary)))) {
                    icon?.let {
                        Image(
                            remember(it) { it.asImageBitmap() }, null,
                            Modifier.align(Alignment.CenterEnd).padding(end = if (wide) 64.dp else 12.dp)
                                .size(if (wide) 64.dp else 48.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueGameBanner(
    game: LauncherApp,
    banners: GameBannerStore,
    icons: LauncherIcons,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    minHeight: androidx.compose.ui.unit.Dp = 112.dp,
    caption: String? = null,
    showPlayIcon: Boolean = true,
    artworkOffset: (() -> Float)? = null,
    onClick: () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) .975f else 1f, tween(120), label = "Tekan banner game")
    val iconScale by animateFloatAsState(if (pressed) .88f else 1f, tween(120), label = "Tekan ikon game")
    Surface(
        modifier = modifier.fillMaxWidth()
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        color = palette.glassCard(),
        shape = RoundedCornerShape(22.dp),
        border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .18f))),
    ) {
        Box {
            GameBannerArtwork(
                game, banners, icons, enabled, showPlayIcon,
                Modifier.matchParentSize().graphicsLayer {
                    val offset = artworkOffset?.invoke() ?: 0f
                    translationX = size.width * .035f * offset
                    scaleX = 1f + .08f * abs(offset)
                    scaleY = scaleX
                },
            )
            Box(
                Modifier.matchParentSize().background(
                    if (showPlayIcon) {
                        Brush.horizontalGradient(
                            0f to Color(0xF0080A12),
                            .5f to Color(0xBF080A12),
                            1f to Color(0x39080A12),
                        )
                    } else {
                        Brush.verticalGradient(listOf(Color(0x16080A12), Color(0xF0080A12)))
                    },
                ),
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = minHeight).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = if (showPlayIcon) Alignment.CenterVertically else Alignment.Bottom,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (caption != null) Text(
                        caption,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = .8f),
                    )
                    Text(
                        game.displayName,
                        style = if (showPlayIcon) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (showPlayIcon) Icon(
                    painterResource(R.drawable.entertainment_video),
                    contentDescription = null,
                    modifier = Modifier.size(38.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                        .background(if (pressed) palette.scrim else Color.Black.copy(alpha = .48f), CircleShape)
                        .padding(9.dp),
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun EntertainmentCategoryChip(
    label: String,
    icon: Int,
    modifier: Modifier,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    var pressed by remember(enabled) { mutableStateOf(false) }
    LaunchedEffect(interactionSource, enabled) {
        if (!enabled) return@LaunchedEffect
        interactionSource.interactions.filterIsInstance<PressInteraction>().collectLatest { interaction ->
            when (interaction) {
                is PressInteraction.Press -> pressed = true
                is PressInteraction.Release -> {
                    // Keep quick taps visible even when Press and Release arrive in one frame.
                    delay(80)
                    pressed = false
                }
                is PressInteraction.Cancel -> pressed = false
            }
        }
    }
    val scale by animateFloatAsState(if (pressed) .94f else 1f, tween(120), label = "Tekan chip hiburan")
    val chip = palette.glassCard()
    val color by animateColorAsState(
        if (pressed) lerp(chip, palette.accent, .12f) else chip,
        tween(120),
        label = "Warna chip hiburan",
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier.takesTaps().graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        shape = RoundedCornerShape(16.dp),
        color = color,
        border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = if (enabled) .14f else .07f))),
    ) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 3.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            val fontScale = LocalDensity.current.fontScale
            val chipIcon: @Composable () -> Unit = {
                Icon(
                    painterResource(icon), contentDescription = null, modifier = Modifier.size(15.dp),
                    tint = if (enabled) palette.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = .38f),
                )
            }
            val chipLabel: @Composable () -> Unit = {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (enabled) Color.White else Color.White.copy(alpha = .42f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (maxWidth >= (20 + 42 * fontScale).dp) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    chipIcon()
                    chipLabel()
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    chipIcon()
                    chipLabel()
                }
            }
        }
    }
}

@Composable
private fun ShortcutRow(
    apps: List<LauncherApp>, columns: Int, icons: LauncherIcons, active: Boolean, launch: (LauncherApp) -> Unit,
    favorites: Boolean = false,
) {
    val palette = LocalLauncherPalette.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        apps.forEach { app ->
            Surface(
                Modifier.weight(1f),
                shape = RoundedCornerShape(if (favorites) 16.dp else 20.dp),
                color = palette.glassCard(if (favorites) palette.glass.copy(alpha = .55f) else palette.glass),
                border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = if (favorites) .08f else .12f))),
            ) {
                AppTile(
                    app = app,
                    icons = icons,
                    modifier = Modifier.fillMaxWidth().padding(vertical = if (favorites) 5.dp else 7.dp),
                    launch = { launch(app) },
                    framed = !favorites,
                    handleClick = active,
                    compact = true,
                )
            }
        }
        repeat(columns - apps.size) { Box(Modifier.weight(1f)) }
    }
}

@Composable
private fun HomeMusicCard(
    music: EntertainmentPlayback?,
    palette: LauncherPalette,
    active: Boolean,
    onMedia: (Long) -> Unit,
    onSeek: (EntertainmentPlayback, Long) -> Unit,
    openMusic: () -> Unit,
    onQueueAction: (EntertainmentQueueAction) -> Unit,
    canResumeMusic: Boolean,
    openQueue: () -> Unit,
) {
    val hasTrack = music?.track?.title?.isNotBlank() == true || music?.playing == true
    AnimatedContent(
        targetState = hasTrack,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
        label = "Ukuran kartu musik",
    ) { expanded ->
        val current = active && expanded == hasTrack
        if (expanded) {
            MusicCard(music, palette, current, onMedia, onSeek, openMusic, onQueueAction, canResumeMusic, openQueue)
        } else {
            val resume = music?.supports(PlaybackState.ACTION_PLAY) ?: canResumeMusic
            val shape = RoundedCornerShape(20.dp)
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) .975f else 1f, tween(120), label = "Tekan kartu musik")
            Surface(
                modifier = Modifier.fillMaxWidth()
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .clip(shape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.foundation.LocalIndication.current,
                        enabled = current,
                        onClickLabel = stringResource(R.string.ent_open_youtube_music),
                        role = Role.Button,
                        onClick = openMusic,
                    ),
                color = palette.glassCard(palette.panel),
                shape = shape,
                border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .28f))),
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(palette.accent.copy(alpha = .14f), Color.Transparent)))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(42.dp).background(palette.scrim, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(R.drawable.ss_music), contentDescription = null, tint = palette.accent)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("YouTube Music", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.ent_no_track), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (resume) {
                        EntertainmentPlayButton(
                            playing = false,
                            enabled = current,
                            diameter = 48.dp,
                            palette = palette,
                            description = stringResource(R.string.ent_play),
                        ) { onMedia(PlaybackState.ACTION_PLAY) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicCard(
    music: EntertainmentPlayback?,
    palette: LauncherPalette,
    active: Boolean,
    onMedia: (Long) -> Unit,
    onSeek: (EntertainmentPlayback, Long) -> Unit,
    openMusic: () -> Unit,
    onQueueAction: (EntertainmentQueueAction) -> Unit,
    canResumeMusic: Boolean,
    openQueue: (() -> Unit)? = null,
    compact: Boolean = false,
    artworkAbove: Boolean = false,
) {
    val presentation = MusicTrackPresentation(music?.mediaId, music?.track?.title, music?.track?.artist, music?.artwork)
    val playAction = if (music?.playing == true) PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY
    val previous = music?.supports(PlaybackState.ACTION_SKIP_TO_PREVIOUS) == true
    val next = music?.supports(PlaybackState.ACTION_SKIP_TO_NEXT) == true
    val play = music?.supports(playAction) ?: canResumeMusic
    val shuffle = music?.queueActions?.firstOrNull { it.control == EntertainmentQueueControl.Shuffle }
    val repeat = music?.queueActions?.firstOrNull { it.control == EntertainmentQueueControl.Repeat }
    val showQueueControls = shuffle != null || repeat != null
    androidx.compose.runtime.CompositionLocalProvider(LocalLauncherPalette provides palette) {
        MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = palette.accent)) {
            Surface(
                Modifier.fillMaxWidth(),
                color = palette.glassCard(palette.panel),
                shape = RoundedCornerShape(if (compact) 20.dp else 28.dp),
                border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .28f))),
            ) {
                Column(
                    Modifier.background(Brush.linearGradient(listOf(palette.accent.copy(alpha = .24f), Color.Transparent)))
                        .padding(if (compact) 12.dp else 18.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 12.dp),
                ) {
                    if (!compact) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(painterResource(R.drawable.ss_music), contentDescription = null, tint = palette.accent)
                            Text("YouTube Music", modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            if (openQueue != null) IconButton(onClick = openQueue, enabled = active, modifier = Modifier.size(40.dp)) {
                                Icon(painterResource(R.drawable.entertainment_queue), contentDescription = stringResource(R.string.ent_open_queue),
                                    tint = palette.accent)
                            }
                        }
                    }
                    AnimatedContent(
                        targetState = presentation,
                        contentKey = { it.identity },
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(170)) },
                        label = "Sampul dan judul lagu",
                    ) { display ->
                        val current = active && display.identity == presentation.identity
                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 12.dp)) {
                                val trackDetails: @Composable (Modifier) -> Unit = { modifier ->
                                    Column(modifier) {
                                        Text(display.title ?: stringResource(R.string.ent_no_track), style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
                                        display.artist?.let {
                                            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (!compact) TextButton(onClick = openMusic, enabled = current) { Text(stringResource(R.string.ent_open_app)) }
                                    }
                                }
                                if (artworkAbove) {
                                    val artwork = display.artwork
                                    MusicArtwork(
                                        artwork = artwork,
                                        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()
                                            .then(if (artwork != null) Modifier.aspectRatio(16f / 10f) else Modifier.height(82.dp))
                                            .clip(RoundedCornerShape(18.dp)),
                                        contentScale = ContentScale.Fit,
                                    )
                                    trackDetails(Modifier.fillMaxWidth())
                                } else {
                                    Row(
                                        modifier = if (compact) Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = current, onClickLabel = stringResource(R.string.ent_open_youtube_music), onClick = openMusic) else Modifier,
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
                                    ) {
                                        MusicArtwork(
                                            artwork = display.artwork,
                                            modifier = Modifier.size(if (compact) 56.dp else 106.dp)
                                                .clip(RoundedCornerShape(if (compact) 12.dp else 18.dp)),
                                            placeholderSize = if (compact) 24.dp else 42.dp,
                                        )
                                        trackDetails(Modifier.weight(1f))
                                    }
                                }
                        }
                    }
                    if (music != null) MusicProgress(music, active, onSeek)
                    if (previous || play || next || showQueueControls) {
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = if (showQueueControls) Arrangement.SpaceEvenly
                            else Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (shuffle != null) QueueModeButton(shuffle, active, onQueueAction)
                            if (previous) IconButton(onClick = { onMedia(PlaybackState.ACTION_SKIP_TO_PREVIOUS) }, enabled = active) {
                                Icon(painterResource(R.drawable.ss_previous), stringResource(R.string.ent_previous), Modifier.size(24.dp))
                            }
                            if (play) EntertainmentPlayButton(
                                playing = music?.playing == true,
                                enabled = active,
                                diameter = if (compact) 48.dp else 58.dp,
                                palette = palette,
                            ) { onMedia(playAction) }
                            if (next) IconButton(onClick = { onMedia(PlaybackState.ACTION_SKIP_TO_NEXT) }, enabled = active) {
                                Icon(painterResource(R.drawable.ss_next), stringResource(R.string.ent_next), Modifier.size(24.dp))
                            }
                            if (repeat != null) QueueModeButton(repeat, active, onQueueAction)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EntertainmentPlayButton(
    playing: Boolean,
    enabled: Boolean,
    diameter: androidx.compose.ui.unit.Dp,
    palette: LauncherPalette,
    description: String = stringResource(if (playing) R.string.ent_pause else R.string.ent_play),
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .88f else 1f, tween(120), label = "Tekan kontrol musik")
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(diameter).graphicsLayer { scaleX = scale; scaleY = scale }
            .semantics { contentDescription = description },
        interactionSource = interactionSource,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = palette.accent, contentColor = palette.scrim),
    ) {
        Crossfade(playing, label = "Ikon pemutaran") { pausedIcon ->
            val color = androidx.compose.material3.LocalContentColor.current
            Canvas(Modifier.size(26.dp)) {
                if (pausedIcon) {
                    drawRect(color, Offset(size.width * .25f, size.height * .17f), Size(size.width * .18f, size.height * .66f))
                    drawRect(color, Offset(size.width * .57f, size.height * .17f), Size(size.width * .18f, size.height * .66f))
                } else {
                    drawPath(Path().apply {
                        moveTo(size.width * .27f, size.height * .14f)
                        lineTo(size.width * .82f, size.height * .5f)
                        lineTo(size.width * .27f, size.height * .86f)
                        close()
                    }, color)
                }
            }
        }
    }
}

private data class MusicTrackPresentation(
    val mediaId: String?,
    val title: String?,
    val artist: String?,
    val artwork: Bitmap?,
) {
    val identity get() = listOf(mediaId, title, artist, artwork != null)
}

@Composable
private fun MusicArtwork(
    artwork: Bitmap?,
    modifier: Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholderSize: androidx.compose.ui.unit.Dp = 42.dp,
) {
    val palette = LocalLauncherPalette.current
    Box(modifier.background(palette.scrim), contentAlignment = Alignment.Center) {
        if (artwork != null) {
            Image(artwork.asImageBitmap(), contentDescription = null, Modifier.fillMaxSize(), contentScale = contentScale)
        } else {
            Icon(painterResource(R.drawable.ss_music), contentDescription = null,
                modifier = Modifier.size(placeholderSize), tint = palette.accent)
        }
    }
}

@Composable
private fun QueueModeButton(
    action: EntertainmentQueueAction,
    active: Boolean,
    onQueueAction: (EntertainmentQueueAction) -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val mode = action.name.lowercase(java.util.Locale.ROOT)
    val selected = mode == "shuffle on" || mode == "repeat all" || mode == "repeat one"
    val icon = if (action.control == EntertainmentQueueControl.Shuffle) R.drawable.entertainment_shuffle
    else R.drawable.entertainment_repeat
    val description = when (mode) {
        "shuffle off" -> stringResource(R.string.ent_shuffle_off)
        "shuffle on" -> stringResource(R.string.ent_shuffle_on)
        "repeat off" -> stringResource(R.string.ent_repeat_off)
        "repeat all" -> stringResource(R.string.ent_repeat_all)
        "repeat one" -> stringResource(R.string.ent_repeat_one)
        else -> action.name
    }
    val tint by animateColorAsState(if (selected) palette.accent else Color.White, label = "Status mode antrean")
    IconButton(
        onClick = { onQueueAction(action) },
        enabled = active,
        modifier = Modifier.semantics { this.selected = selected },
    ) {
        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = description, Modifier.size(22.dp), tint = tint)
            if (selected) Box(Modifier.align(Alignment.BottomCenter).size(3.dp).background(tint, CircleShape))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicProgress(
    music: EntertainmentPlayback,
    active: Boolean,
    seek: (EntertainmentPlayback, Long) -> Unit,
) {
    val progressDescription = stringResource(R.string.ent_position)
    val duration = music.durationMs
    val position = music.positionMs.takeUnless { music.awaitingPosition }
    if (duration == null && position == null) return

    var preview by remember(music.token, music.itemIdentity, duration, active, music.canSeek) { mutableStateOf<Float?>(null) }
    var pending by remember(music.token, music.itemIdentity, duration, active, music.canSeek) { mutableStateOf<Long?>(null) }
    var frameTime by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val followsPlayback = active && music.playing && position != null && music.positionUpdatedAtMs != null &&
        music.playbackSpeed != 0f && preview == null && pending == null
    LaunchedEffect(followsPlayback) {
        if (!followsPlayback) return@LaunchedEffect
        frameTime = SystemClock.elapsedRealtime()
        while (true) withFrameNanos { frameTime = SystemClock.elapsedRealtime() }
    }
    LaunchedEffect(pending) {
        if (pending != null) {
            delay(900)
            pending = null
        }
    }
    LaunchedEffect(position, pending) {
        val target = pending
        if (position != null && target != null && kotlin.math.abs(position.toDouble() - target) < 800) pending = null
    }
    val shownPosition = preview?.let { fraction -> duration?.let { (fraction.toDouble() * it).toLong() } }
        ?: pending ?: music.positionAt(if (followsPlayback) frameTime else SystemClock.elapsedRealtime())

    val palette = LocalLauncherPalette.current
    val accent = palette.accent
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = .19f)
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(shownPosition?.let(::formatMusicTime) ?: "—", style = MaterialTheme.typography.labelMedium)
        if (duration != null && (shownPosition != null || music.canSeek)) {
            val fraction = ((shownPosition ?: 0).toDouble() / duration).toFloat().coerceIn(0f, 1f)
            if (music.canSeek) {
                val interactionSource = remember { MutableInteractionSource() }
                val dragging by interactionSource.collectIsDraggedAsState()
                Slider(
                    value = fraction,
                    onValueChange = { preview = it },
                    onValueChangeFinished = {
                        preview?.let {
                            val target = (it.toDouble() * duration).toLong()
                            pending = target
                            preview = null
                            seek(music, target)
                        }
                    },
                    enabled = active,
                    modifier = Modifier.weight(1f).semantics { contentDescription = progressDescription },
                    interactionSource = interactionSource,
                    thumb = {
                        Box(Modifier.size(16.dp)) {
                            SakuraThumb(spinning = active && music.playing && !dragging, palette = palette)
                            androidx.compose.animation.AnimatedVisibility(
                                visible = active && dragging && preview != null,
                                modifier = Modifier.layout { measurable, _ ->
                                    val bubble = measurable.measure(Constraints())
                                    layout(0, 0) {
                                        bubble.place((16.dp.roundToPx() - bubble.width) / 2, -bubble.height - 5.dp.roundToPx())
                                    }
                                },
                                enter = fadeIn(tween(100)),
                                exit = fadeOut(tween(120)),
                            ) {
                                Surface(color = palette.scrim, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        shownPosition?.let(::formatMusicTime) ?: "—",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.accent,
                                    )
                                }
                            }
                        }
                    },
                    track = { state ->
                        Canvas(Modifier.fillMaxWidth().height(16.dp)) {
                            val rtl = layoutDirection == LayoutDirection.Rtl
                            val start = if (rtl) size.width else 0f
                            val end = if (rtl) 0f else size.width
                            val position = start + (end - start) * state.value.coerceIn(0f, 1f)
                            drawLine(trackColor, Offset(start, center.y), Offset(end, center.y), 2.dp.toPx(), StrokeCap.Round)
                            drawLine(accent, Offset(start, center.y), Offset(position, center.y), 2.dp.toPx(), StrokeCap.Round)
                        }
                    },
                )
            } else {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.weight(1f).height(2.dp),
                    color = accent,
                    trackColor = trackColor,
                )
            }
        } else {
            Box(Modifier.weight(1f))
        }
        Text(duration?.let(::formatMusicTime) ?: "—", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun SakuraThumb(spinning: Boolean, palette: LauncherPalette) {
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(spinning) {
        if (!spinning) return@LaunchedEffect
        val durationScale = coroutineContext[MotionDurationScale]
        var previousFrame = withFrameNanos { it }
        while (true) {
            val frame = withFrameNanos { it }
            val scale = durationScale?.scaleFactor ?: 1f
            if (scale > 0f) {
                val elapsed = (frame - previousFrame).coerceAtMost(50_000_000L)
                angle = (angle + elapsed / 8_000_000_000f * 360f / scale) % 360f
            }
            previousFrame = frame
        }
    }
    Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
        Icon(
            painterResource(R.drawable.entertainment_sakura),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = angle },
            tint = palette.accent,
        )
        Box(Modifier.size(4.dp).background(palette.scrim, CircleShape))
    }
}

private fun formatMusicTime(milliseconds: Long): String {
    val seconds = milliseconds / 1_000
    val minutes = seconds / 60
    val remainder = (seconds % 60).toString().padStart(2, '0')
    return if (minutes < 60) "$minutes:$remainder"
    else "${minutes / 60}:${(minutes % 60).toString().padStart(2, '0')}:$remainder"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntertainmentSocialSheet(
    apps: List<LauncherApp>, icons: LauncherIcons, dismiss: () -> Unit, launch: (LauncherApp) -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var choosing by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = sheet, containerColor = palette.floatingSheet()) {
        Text(
            stringResource(R.string.ent_category_social),
            Modifier.padding(horizontal = 20.dp),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Row(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            apps.forEach { app ->
                Surface(
                    modifier = Modifier.weight(1f).clickable(enabled = !choosing, role = Role.Button) {
                        choosing = true
                        scope.launch {
                            sheet.hide()
                            if (!sheet.isVisible) {
                                dismiss()
                                launch(app)
                            } else choosing = false
                        }
                    },
                    color = palette.glassInset(),
                    shape = RoundedCornerShape(20.dp),
                    border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .2f))),
                ) {
                    AppTile(app, icons, Modifier.fillMaxWidth().padding(12.dp), launch = {}, handleClick = false)
                }
            }
        }
    }
}

private enum class EntertainmentEditorFilter(val label: Int) {
    All(R.string.ent_editor_all),
    Selected(R.string.ent_editor_selected),
    Games(R.string.ent_tab_games),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntertainmentAppEditor(
    apps: List<LauncherApp>, layout: List<String>, icons: LauncherIcons,
    banners: GameBannerStore, showGames: Boolean,
    dismiss: () -> Unit, save: (List<String>?) -> Unit,
) {
    var bannerGameKey by rememberSaveable { mutableStateOf<String?>(null) }
    var draft by rememberSaveable { mutableStateOf(ArrayList(layout)) }
    var search by rememberSaveable { mutableStateOf("") }
    val byKey = remember(apps) { apps.associateBy(LauncherApp::key) }
    val palette = LocalLauncherPalette.current
    val grid = rememberLazyGridState()
    val density = LocalDensity.current
    var draggedKey by remember { mutableStateOf<String?>(null) }
    var originalOrder by remember { mutableStateOf<List<String>?>(null) }
    var dragPosition by remember { mutableStateOf(Offset.Zero) }
    var grabOffset by remember { mutableStateOf(Offset.Zero) }
    var draggedSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val selectedApps = draft.mapNotNull(byKey::get)
    val available = apps.filterNot { it.key in draft }.sortedBy { it.displayName.lowercase() }
    fun move(from: String, to: String): Boolean {
        val fromIndex = draft.indexOf(from)
        val toIndex = draft.indexOf(to)
        if (fromIndex < 0 || toIndex < 0 || fromIndex == toIndex) return false
        draft = ArrayList(draft).apply {
            add(toIndex, removeAt(fromIndex))
        }
        return true
    }

    fun keyAt(position: Offset): String? = grid.layoutInfo.visibleItemsInfo.firstOrNull { item ->
        position.x >= item.offset.x && position.x < item.offset.x + item.size.width &&
            position.y >= item.offset.y && position.y < item.offset.y + item.size.height
    }?.key as? String

    fun moveDraggedItem() {
        val key = draggedKey ?: return
        val center = dragPosition - grabOffset + Offset(draggedSize.width / 2f, draggedSize.height / 2f)
        keyAt(center)?.let { move(key, it) }
    }

    LaunchedEffect(draggedKey) {
        if (draggedKey == null) return@LaunchedEffect
        val edge = with(density) { 36.dp.toPx() }
        while (draggedKey != null) {
            withFrameNanos { }
            val bounds = grid.layoutInfo
            val y = dragPosition.y
            val scroll = when {
                y < bounds.viewportStartOffset + edge -> -edge + y - bounds.viewportStartOffset
                y > bounds.viewportEndOffset - edge -> edge + y - bounds.viewportEndOffset
                else -> 0f
            }
            if (scroll != 0f && grid.scrollBy(scroll.coerceIn(-edge, edge) * .22f) != 0f) moveDraggedItem()
        }
    }
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    var onClosed by remember { mutableStateOf<(() -> Unit)?>(null) }
    val defaults = remember(apps) { entertainmentApps(apps).map(LauncherApp::key) }
    var restoringDefaults by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable {
        mutableStateOf(if (showGames) EntertainmentEditorFilter.Games else EntertainmentEditorFilter.All)
    }
    var closing by remember { mutableStateOf(false) }
    val filteredApps = when (filter) {
        EntertainmentEditorFilter.All -> selectedApps + available
        EntertainmentEditorFilter.Selected -> selectedApps
        EntertainmentEditorFilter.Games -> (selectedApps + available).filter(LauncherApp::isEntertainmentGame)
    }.filter { it.displayName.contains(search.trim(), ignoreCase = true) }

    fun finish(action: () -> Unit) {
        if (closing) return
        closing = true
        onClosed = action
        visibility.targetState = false
    }

    LaunchedEffect(visibility.isIdle, visibility.targetState) {
        if (visibility.isIdle && !visibility.targetState) onClosed?.invoke()
    }
    val clearSearchLabel = stringResource(R.string.ent_clear_search)
    LaunchedEffect(filter, search) { grid.scrollToItem(0) }
    Dialog(
        onDismissRequest = { finish(dismiss) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn(tween(170)) + scaleIn(tween(230), initialScale = .94f),
            exit = fadeOut(tween(140)) + scaleOut(tween(180), targetScale = .96f),
            label = "Editor aplikasi Entertainment",
        ) {
            Surface(
                modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 560.dp).fillMaxWidth(),
                color = palette.floatingSheet(),
                contentColor = Color.White,
                shape = RoundedCornerShape(28.dp),
                border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .22f))),
            ) {
                Column(
                    Modifier.fillMaxWidth().fillMaxHeight(.86f).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(painterResource(R.drawable.entertainment_header_art), null, Modifier.size(36.dp).clip(CircleShape))
                        Text(stringResource(R.string.ent_edit_apps), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        search, { search = it }, modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.ent_search_apps)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ss_search), null, Modifier.size(20.dp)) },
                        trailingIcon = if (search.isBlank()) null else {{
                            IconButton(onClick = { search = "" }) {
                                Text("×", Modifier.semantics { contentDescription = clearSearchLabel },
                                    style = MaterialTheme.typography.titleLarge)
                            }
                        }},
                        singleLine = true, shape = RoundedCornerShape(18.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EntertainmentEditorFilter.entries.forEach { option ->
                            FilterChip(
                                selected = filter == option,
                                onClick = { filter = option },
                                label = {
                                    Text(
                                        if (option == EntertainmentEditorFilter.Selected)
                                            stringResource(R.string.ent_editor_selected_count, selectedApps.size)
                                        else stringResource(option.label),
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                    Text(stringResource(R.string.ent_reorder_hint), style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = .68f))
                    Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
                        if (filteredApps.isEmpty()) {
                            Text(
                                stringResource(R.string.ent_editor_empty),
                                Modifier.align(Alignment.Center),
                                color = Color.White.copy(alpha = .7f),
                            )
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(76.dp),
                            state = grid,
                            modifier = Modifier.fillMaxSize().pointerInput(grid) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { position ->
                                        val key = keyAt(position)
                                        val item = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
                                        if (key != null && key in draft && item != null) {
                                            originalOrder = draft.toList()
                                            dragPosition = position
                                            grabOffset = position - Offset(item.offset.x.toFloat(), item.offset.y.toFloat())
                                            draggedSize = item.size
                                            draggedKey = key
                                        }
                                    },
                                    onDrag = { change, delta ->
                                        if (draggedKey != null) {
                                            change.consume()
                                            dragPosition += delta
                                            moveDraggedItem()
                                        }
                                    },
                                    onDragEnd = {
                                        draggedKey = null
                                        originalOrder = null
                                    },
                                    onDragCancel = {
                                        originalOrder?.let { draft = ArrayList(it) }
                                        originalOrder = null
                                        draggedKey = null
                                    },
                                )
                            },
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(filteredApps,
                                key = LauncherApp::key,
                            ) { app ->
                                val index = selectedApps.indexOf(app)
                                val included = index >= 0
                                val fill by animateColorAsState(
                                    if (included) palette.accent.copy(alpha = .19f) else palette.glassInset(),
                                    label = "Pilihan aplikasi hiburan",
                                )
                                Surface(
                                    modifier = Modifier.animateItem().fillMaxWidth().graphicsLayer {
                                        alpha = if (draggedKey == app.key) .24f else 1f
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = fill,
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = if (included) .45f else .08f)),
                                ) {
                                    val moveEarlier = stringResource(R.string.ent_move_earlier)
                                    val moveLater = stringResource(R.string.ent_move_later)
                                    Column {
                                        Box(Modifier.clickable(role = Role.Button) {
                                            draft = ArrayList(if (included) draft - app.key else draft + app.key)
                                        }.semantics {
                                            selected = included
                                            if (included) {
                                                customActions = listOfNotNull(
                                                    selectedApps.getOrNull(index - 1)?.let { previous ->
                                                        CustomAccessibilityAction(moveEarlier) { move(app.key, previous.key) }
                                                    },
                                                    selectedApps.getOrNull(index + 1)?.let { next ->
                                                        CustomAccessibilityAction(moveLater) { move(app.key, next.key) }
                                                    },
                                                )
                                            }
                                        }.padding(vertical = 6.dp)) {
                                            AppTile(app, icons, Modifier.fillMaxWidth(), launch = {}, handleClick = false, compact = true)
                                            Box(
                                                Modifier.align(Alignment.TopEnd).padding(end = 4.dp).size(18.dp)
                                                    .background(if (included) palette.accent else palette.panel, CircleShape)
                                                    .clearAndSetSemantics {},
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    if (included) (index + 1).toString() else "+",
                                                    color = if (included) palette.scrim else palette.accent,
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }
                                        }
                                        if (filter == EntertainmentEditorFilter.Games) {
                                            IconButton(
                                                onClick = { bannerGameKey = app.key },
                                                enabled = !closing,
                                                modifier = Modifier.align(Alignment.CenterHorizontally),
                                            ) {
                                                Icon(
                                                    painterResource(R.drawable.game_banner_edit),
                                                    stringResource(R.string.game_banner_edit_for, app.displayName),
                                                    tint = palette.accent,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        draggedKey?.let(byKey::get)?.let { app ->
                            Surface(
                                modifier = Modifier.size(with(density) { draggedSize.width.toDp() },
                                    with(density) { draggedSize.height.toDp() }).graphicsLayer {
                                    translationX = dragPosition.x - grabOffset.x
                                    translationY = dragPosition.y - grabOffset.y
                                }.semantics { hideFromAccessibility() },
                                shape = RoundedCornerShape(14.dp),
                                color = palette.floatingSheet(),
                                border = BorderStroke(1.dp, palette.accent),
                                shadowElevation = 6.dp,
                            ) {
                                AppTile(app, icons, Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    launch = {}, handleClick = false, compact = true)
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = {
                            draft = ArrayList(defaults)
                            restoringDefaults = true
                            search = ""
                            filter = EntertainmentEditorFilter.Selected
                        }, enabled = !closing) {
                            Text(stringResource(R.string.ent_reset))
                        }
                        Box(Modifier.weight(1f))
                        TextButton(onClick = { finish(dismiss) }, enabled = !closing) {
                            Text(stringResource(R.string.ent_cancel))
                        }
                        Button(
                            onClick = {
                                val result = draft.toList().takeUnless { restoringDefaults && it == defaults }
                                finish { save(result) }
                            },
                            enabled = !closing && (restoringDefaults || draft != layout),
                        ) {
                            Text(stringResource(R.string.ent_save))
                        }
                    }
                }
            }
        }
    }
    bannerGameKey?.let(byKey::get)?.let { game ->
        GameBannerEditor(game, banners) { bannerGameKey = null }
    }
}
