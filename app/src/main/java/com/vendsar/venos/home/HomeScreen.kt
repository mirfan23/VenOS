package com.vendsar.venos.home

import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.runtime.mutableStateListOf
import com.vendsar.venos.appearance.glassEdge
import com.vendsar.venos.appearance.glassBorder
import androidx.compose.foundation.BorderStroke
import android.content.res.Configuration
import android.widget.TextClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.constrainHeight
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vendsar.venos.NavigationService
import com.vendsar.venos.R
import com.vendsar.venos.appearance.AtmosphereState
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.WallpaperBlur
import com.vendsar.venos.appearance.WeatherEffect
import com.vendsar.venos.controls.HomeQuickControls
import com.vendsar.venos.drawer.trackSurfaceDrag
import com.vendsar.venos.launcher.AppTile
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherContextMenu
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.launcher.LauncherMenuAction
import com.vendsar.venos.launcher.ShortcutDrag
import com.vendsar.venos.launcher.dragShortcut
import com.vendsar.venos.media.SmartTrack
import com.vendsar.venos.media.track
import com.vendsar.venos.weather.CurrentWeather
import com.vendsar.venos.weather.HomeAtmosphereBackdrop
import com.vendsar.venos.weather.HomeRainSurfaces
import com.vendsar.venos.weather.hasRain
import com.vendsar.venos.weather.previewLabel
import com.vendsar.venos.widgets.HomeDeviceWidget

internal fun defaultDock(apps: List<LauncherApp>): List<LauncherApp> = listOf(
    listOf("com.google.android.dialer", "com.android.contacts", "com.android.dialer"),
    listOf("com.google.android.apps.messaging", "com.android.mms"),
    listOf("com.android.chrome", "com.mi.globalbrowser", "com.android.browser"),
    listOf("com.android.camera", "com.android.camera2", "com.google.android.GoogleCamera"),
).mapNotNull { packages ->
    packages.firstNotNullOfOrNull { name -> apps.find { it.component.packageName == name && it.profileSerial == null } }
}

@Composable
internal fun HomeScreen(
    footerHeight: androidx.compose.ui.unit.Dp,
    /** The footer's height with an auto-hidden Dock hidden, or zero before it was measured so. */
    restFooterHeight: Dp,
    slots: List<LauncherApp?>,
    folderSlots: List<HomeFolder?>,
    /** Widget keys by slot, null where no widget is anchored. */
    widgetKeys: List<String?>,
    appsByKey: Map<String, LauncherApp>,
    renameFolder: (Int, String) -> Unit,
    saveFolder: (Int, HomeFolder) -> Unit,
    /** Label of a widget dragged here from another page, shown where it will land. */
    /** A widget or large folder carried here from another page, with its size, or null. */
    incoming: Pair<HomeEditMove, FolderSpan>?,
    /** Tells where [incoming] would land on this page. */
    reportIncomingCell: (Int?) -> Unit,
    /** The name shown for a widget: its app's name for an Android widget. */
    widgetLabel: (HomeWidget) -> String,
    reorderFolder: (Int, List<String>) -> Unit,
    moveFromFolder: (LauncherApp) -> Unit,
    highlightedSlot: Int?,
    isDragging: Boolean,
    reportGridBounds: (androidx.compose.ui.geometry.Rect) -> Unit,
    gridColumns: Int,
    slotCount: Int,
    /** Where items are drawn: while a widget is dragged, where they would go if it were dropped. */
    placement: HomeGridPlacement,
    /** Where items are now, which a drag measures from. */
    dragPlacement: HomeGridPlacement,
    /** Tells the widget being dragged on this page, from its slot to where it would land, or null. */
    reportWidgetMove: (Pair<Int, Int>?) -> Unit,
    atmosphere: AtmosphereState,
    atmosphereVisible: Boolean,
    onBackgroundLongPress: (() -> Unit)?,
    onBackgroundTap: () -> Unit,
    lockOnDoubleTap: Boolean,
    weather: CurrentWeather?,
    weatherCity: String?,
    weatherOffline: Boolean,
    compactHomeClock: Boolean,
    /** Widgets on this page, by the key their anchor slot holds. */
    widgets: Map<String, HomeWidget>,
    gridRows: Int,
    editBoard: HomeEditBoard?,
    directWidgetBoard: HomeEditBoard?,
    /** The menu of the widget at a slot; a widget drawn beside the grid offers no resize. */
    widgetActions: (Int, HomeWidget, Boolean) -> List<LauncherMenuAction>,
    pickAppWidget: (LauncherApp) -> Unit,
    canPickAppWidget: (LauncherApp) -> Boolean,
    moveEditItem: (HomeEditTarget, HomeEditTarget) -> Unit,
    folderResize: FolderResizeActions,
    folderFocus: HomeFolderFocus,
    /** Removes the folder at a slot, putting its apps on the page. */
    ungroupFolder: (Int) -> Unit,
    openClock: () -> Unit,
    openClockMode: () -> Unit,
    openEntertainment: () -> Unit,
    openControlCenter: () -> Unit,
    openCalendar: () -> Unit,
    atmospherePreview: WeatherEffect?,
    weatherNeedsLocation: Boolean,
    /** An Android widget by its id, sized to the cells it covers. */
    androidWidget: @Composable (Int, DpSize) -> Unit,
    summaryTrack: SmartTrack?,
    summaryMediaSession: android.media.session.MediaController?,
    openSummaryMedia: () -> Unit,
    refreshSummary: () -> Unit,
    controlSummaryMedia: (Int) -> Unit,
    openWeatherFromHome: () -> Unit,
    icons: LauncherIcons,
    launch: (LauncherApp) -> Unit,
    toggleGrid: (LauncherApp) -> Unit,
    updateDrag: (ShortcutDrag?) -> Unit,
    finishDrag: (ShortcutDrag) -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val editHomeLabel = stringResource(R.string.home_edit_home)
    val folderMenuLabel = stringResource(R.string.home_folder_menu)
    val manageShortcutLabel = stringResource(R.string.home_manage_shortcut)
    val pickWidgetLabel = stringResource(R.string.home_pick_widget)
    val removeFromHomeLabel = stringResource(R.string.home_remove_from_home)
    var openFolderSlot by rememberSaveable { mutableStateOf<Int?>(null) }
    var editFolderSlot by rememberSaveable { mutableStateOf<Int?>(null) }
    val folderBounds = remember { mutableMapOf<Int, androidx.compose.ui.geometry.Rect>() }
    var folderAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var gridSelection by remember { mutableStateOf<LauncherApp?>(null) }
    var widgetSelection by remember { mutableStateOf<Int?>(null) }
    val folderDragBoard = remember { HomeEditBoard() }
    // A long press on a folder shows its menu and resize handle over the blurred Home.
    var folderMenu by remember { mutableStateOf<Int?>(null) }
    val folderResizing = remember { FolderResizeState() }
    val gridGeometry = remember { HomeGridGeometry() }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // In landscape the Summary and Controls widgets sit under the clock, where they have the height they need, and
    // the rows only they cover are left out of the grid. Their slots stay the same, so portrait is unchanged.
    val liftedWidgets = if (landscape) widgetKeys.indices.filter { index ->
        widgetKeys[index]?.let(widgets::get)?.kind.let { it == HomeWidgetKind.Summary || it == HomeWidgetKind.Controls }
    } else emptyList()
    val shownRows = HomeGridRows(gridRows, placement.rowsCoveredOnlyBy(liftedWidgets, gridColumns, gridRows))
    gridGeometry.rows = shownRows
    // A widget or large folder moves by how far the finger went, so the part held stays under the finger.
    fun largeItemDestination(anchor: Int, move: HomeEditMove): Int? {
        val span = dragPlacement.spanAt(anchor)
        val bounds = gridGeometry.coordinates?.takeIf { it.isAttached }?.boundsInRoot() ?: return null
        val rows = gridGeometry.rows
        val cellWidth = bounds.width / gridColumns
        val cellHeight = bounds.height / rows.visible
        if (cellWidth <= 0f || cellHeight <= 0f) return null
        val delta = move.position - move.origin
        val column = (anchor % gridColumns + (delta.x / cellWidth).roundToInt()).coerceIn(0, (gridColumns - span.width).coerceAtLeast(0))
        val row = rows.rowAt(rows.top(anchor / gridColumns) + (delta.y / cellHeight).roundToInt())
            .coerceIn(0, (gridRows - span.height).coerceAtLeast(0))
        // A row left out in landscape holds a widget drawn beside the grid, which this move must not push away.
        return (row * gridColumns + column).takeIf { rows.fits(it, span, gridColumns) }
    }
    fun moveWith(board: HomeEditBoard?): (HomeEditTarget, HomeEditTarget) -> Unit = { source, target ->
        val move = board?.drag ?: board?.lastMove
        if (source is HomeEditTarget.Grid && target is HomeEditTarget.Grid && source.slot in dragPlacement.anchors && move != null) {
            largeItemDestination(source.slot, move)?.takeIf { it != source.slot }?.let { moveEditItem(source, HomeEditTarget.Grid(it)) }
        } else moveEditItem(source, target)
    }
    val gridHistory = remember { mutableMapOf<String, Pair<Int, Int>>() }
    val homeCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val resizeScope = rememberCoroutineScope()
    val folderHaptic = LocalHapticFeedback.current
    val folderFocused = folderMenu != null || folderResizing.anchor != null
    BackHandler(enabled = folderMenu != null) { folderMenu = null }
    DisposableEffect(folderMenu != null) {
        val close = { folderMenu = null }
        if (folderMenu != null) folderFocus.dismiss = close
        onDispose { if (folderFocus.dismiss === close) folderFocus.dismiss = null }
    }
    LaunchedEffect(editBoard) { if (editBoard != null) folderMenu = null }
    LaunchedEffect(folderResizing.span) {
        if (folderResizing.dragging) folderHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    // The resize handles keep references to the functions below, and the Compose compiler remembers those references
    // without the values they read. Through State they see the page as it is now, not as it was when the handles were
    // first composed: otherwise a widget added to a new page could shrink below its minimum and then never grow, and a
    // second drag after the page changed could snap back to the old size.
    val currentFolderResize by rememberUpdatedState(folderResize)
    val currentPlacement by rememberUpdatedState(placement)
    fun beginFolderResize(index: Int) {
        folderResizing.begin(index, currentPlacement.spanAt(index), gridGeometry.cellWidth, gridGeometry.cellHeight)
        folderMenu = null
    }
    fun followFolderResize(index: Int, distance: Offset) {
        val actions = currentFolderResize
        // It stops above a row left out in landscape, which holds a widget drawn beside the grid.
        val max = actions.maxSpan(index).let { max ->
            val row = index / gridGeometry.columns.coerceAtLeast(1)
            max.copy(height = (row until row + max.height).takeWhile { it !in gridGeometry.rows.hidden }.size.coerceAtLeast(1))
        }
        folderResizing.follow(
            distance, gridGeometry.cellWidth, gridGeometry.cellHeight, max, actions.minSpan(index),
        ) { candidate ->
            actions.preview(index, candidate)
        }
    }
    fun endFolderResize(index: Int) {
        currentFolderResize.commit(index, folderResizing.span)
        resizeScope.launch { folderResizing.settle(gridGeometry.cellWidth, gridGeometry.cellHeight) }
    }
    val folderBlur by animateFloatAsState(
        if (folderMenu != null) 1f else 0f, tween(300, easing = FastOutSlowInEasing), label = "Blur menu folder",
    )
    val blurUnderFolder = Modifier.graphicsLayer {
        val radius = 18.dp.toPx() * folderBlur
        renderEffect = if (radius > .5f) BlurEffect(radius, radius, TileMode.Clamp) else null
    }
    val rainSurfaces = remember { HomeRainSurfaces() }
    val showRainImpacts = atmosphereVisible && atmosphere.effect.hasRain &&
        editBoard == null && !isDragging && directWidgetBoard?.drag == null && folderDragBoard.drag == null &&
        gridSelection == null && widgetSelection == null && openFolderSlot == null && editFolderSlot == null && !folderFocused
    val occupied = remember { mutableMapOf<String, LayoutCoordinates>() }
    @Composable
    fun Modifier.occupiedBy(key: String): Modifier {
        val registration = remember(key) { arrayOfNulls<LayoutCoordinates>(1) }
        DisposableEffect(key) {
            onDispose {
                if (occupied[key] === registration[0]) occupied.remove(key)
            }
        }
        return onGloballyPositioned {
            registration[0] = it
            occupied[key] = it
        }
    }
    val openStudio = onBackgroundLongPress.takeIf {
        !isDragging && openFolderSlot == null && editFolderSlot == null && gridSelection == null && widgetSelection == null &&
            !folderFocused
    }
    @Composable
    fun WidgetContent(item: HomeWidget, androidSize: DpSize) {
        when (item.kind) {
            HomeWidgetKind.Summary -> HomeDeviceWidget(
                weather = weather, location = weatherCity, track = summaryTrack,
                session = summaryMediaSession,
                active = atmosphereVisible, openWeather = openWeatherFromHome, openMedia = openSummaryMedia,
                refresh = refreshSummary, mediaControl = controlSummaryMedia, sections = item.sections,
                modifier = Modifier.fillMaxWidth(),
            )
            HomeWidgetKind.Controls -> HomeQuickControls(active = atmosphereVisible, modifier = Modifier.fillMaxWidth())
            HomeWidgetKind.Android -> Box(Modifier.fillMaxSize().drawnSmallerToFit(androidSize)) {
                androidWidget(item.appWidgetId, androidSize)
            }
        }
    }
    val liftedNow = liftedWidgets.mapNotNull { slot ->
        val key = widgetKeys[slot] ?: return@mapNotNull null
        widgets[key]?.let { LiftedHomeWidget(key, slot, it) }
    }
    // A widget removed from beside the grid stays until it has faded out; one added later fades in.
    val liftedShown = remember { mutableStateListOf<LiftedHomeWidget>().apply { addAll(liftedNow) } }
    val liftedAtStart = remember { liftedNow.map { it.key }.toSet() }
    LaunchedEffect(liftedNow) {
        val merged = (liftedShown.filter { shown -> liftedNow.none { it.key == shown.key } } + liftedNow).sortedBy { it.slot }
        if (merged != liftedShown.toList()) {
            liftedShown.clear()
            liftedShown.addAll(merged)
        }
    }
    // A long press opens the widget's menu; a widget beside the grid does not move, so its drag goes nowhere.
    val liftedHold = remember { HomeEditBoard() }
    @Composable
    fun LiftedWidget(entry: LiftedHomeWidget, interactive: Boolean) {
        val (key, index, item) = entry
        val label = widgetLabel(item)
        Box(
            Modifier.fillMaxWidth().padding(vertical = WidgetInsetY)
                .then(if (interactive) Modifier.occupiedBy("widget-$key") else Modifier)
                .testTag("home-widget-${item.kind.name}")
                .then(if (interactive) {
                    Modifier.homeHoldDrag(liftedHold, HomeEditTarget.Grid(index), label, { _, _ -> },
                        onHold = { widgetSelection = index })
                } else Modifier),
        ) {
            Box(
                Modifier.fillMaxWidth().animateContentSize(tween(220, easing = FastOutSlowInEasing))
                    .then(rainSurfaces.edge("widget-$key", showRainImpacts && interactive)),
            ) {
                WidgetContent(item, DpSize.Zero)
            }
            if (editBoard != null) {
                // As on the grid, the widget itself does not respond in edit mode.
                Box(Modifier.matchParentSize().clickable(interactionSource = null, indication = null) {})
                if (interactive) {
                    HomeEditRemoveBadge(
                        stringResource(R.string.home_edit_remove_widget, label),
                        Modifier.align(Alignment.TopStart).offset(x = (-10).dp, y = (-4).dp),
                    ) { moveEditItem(HomeEditTarget.Grid(index), HomeEditTarget.Remove) }
                }
            }
            if (interactive) {
                LauncherContextMenu(widgetSelection == index, { widgetSelection = null }, widgetActions(index, item, false))
            }
        }
    }
    @Composable
    fun LiftedWidgets() {
        Column(
            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
        ) {
            liftedShown.forEach { shown ->
                key(shown.key) {
                    val current = liftedNow.find { it.key == shown.key }
                    val entry = current ?: shown
                    val visibility = remember { MutableTransitionState(shown.key in liftedAtStart) }
                    visibility.targetState = current != null
                    if (visibility.isIdle && !visibility.currentState && current == null) {
                        LaunchedEffect(Unit) { liftedShown.removeAll { it.key == shown.key } }
                    }
                    AnimatedVisibility(
                        visibility,
                        enter = fadeIn(tween(220)) + expandVertically(tween(220, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(160)) + shrinkVertically(tween(220, easing = FastOutSlowInEasing)),
                    ) {
                        LiftedWidget(entry, interactive = current != null)
                    }
                }
            }
        }
    }
    Box(
        Modifier.fillMaxSize().testTag("venos-home").onGloballyPositioned { homeCoordinates[0] = it }
            .then(if (openStudio != null) Modifier.semantics {
                onLongClick(editHomeLabel) { openStudio(); true }
            } else Modifier)
            .background(
                Brush.verticalGradient(
                    0f to palette.scrim.copy(alpha = .63f),
                    .43f to Color.Transparent,
                    .60f to Color.Transparent,
                    1f to palette.scrim.copy(alpha = .77f),
                ),
            )
            .then(
                if (editBoard == null) Modifier
                    .homeBackgroundGestures(occupied, lockOnDoubleTap, openStudio, onBackgroundTap)
                else Modifier,
            ),
    ) {
        HomeAtmosphereBackdrop(
            atmosphere, atmosphereVisible && gridSelection == null,
            Modifier.matchParentSize().then(blurUnderFolder),
        )
        val header: @Composable () -> Unit = {
            Row(
                // Only the clock is marked: the weather and the buttons take their own taps, and the space between
                // them is empty Home that a double tap locks.
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f).padding(top = if (landscape) 2.dp else 10.dp)) {
                    Box(Modifier.occupiedBy("clock-date")) {
                        Clock(
                            date = true, compact = landscape || compactHomeClock,
                            open = openCalendar.takeIf { editBoard == null },
                        )
                    }
                    Box(Modifier.occupiedBy("clock-time")) {
                        Clock(date = false, compact = landscape || compactHomeClock, open = openClock.takeIf { editBoard == null })
                    }
                    val summary = when {
                        atmospherePreview != null -> stringResource(
                            R.string.atmosphere_preview_condition, stringResource(atmospherePreview.previewLabel),
                        )
                        weather != null -> listOfNotNull("${weather.temperature.roundToInt()}°", weatherCity).joinToString(" · ")
                        weatherCity != null -> stringResource(R.string.ui_weather_location_unavailable, weatherCity)
                        weatherNeedsLocation -> stringResource(R.string.home_use_current_location)
                        else -> stringResource(R.string.ui_weather_unavailable)
                    }
                    val icon = when (atmosphere.effect) {
                        WeatherEffect.Clear -> if (atmospherePreview != null || atmosphere.daylight) R.drawable.ss_sun else R.drawable.ss_cloud
                        WeatherEffect.Rain, WeatherEffect.Storm -> R.drawable.ss_rain
                        else -> R.drawable.ss_cloud
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        onClick = { if (editBoard == null) openWeatherFromHome() },
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Row(
                            Modifier.padding(vertical = if (landscape) 2.dp else 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Image(
                                painterResource(icon), weather?.description(LocalContext.current),
                                Modifier.size(22.dp),
                                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                                    if (weather?.effect == WeatherEffect.Clear && weather.daylight) Color(0xFFFFD172)
                                    else Color(0xFFDEF1FF),
                                ),
                            )
                            Column {
                                Text(summary, color = Color.White, style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                weather?.let {
                                    Text(
                                        if (weatherOffline) "${it.source} · Data tersimpan" else it.source,
                                        color = Color.White.copy(alpha = .82f),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    Modifier.padding(top = if (landscape) 2.dp else 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (editBoard == null) {
                        Surface(onClick = openClockMode, shape = RoundedCornerShape(18.dp), color = palette.glass, border = glassBorder()) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    painterResource(R.drawable.clock_mode),
                                    contentDescription = stringResource(R.string.clock_mode_title),
                                    modifier = Modifier.size(24.dp), tint = palette.accent,
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(onClick = openEntertainment, shape = RoundedCornerShape(18.dp), color = palette.glass, border = glassBorder()) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.entertainment_badge), contentDescription = stringResource(R.string.ent_open),
                                    modifier = Modifier.size(26.dp), tint = palette.accent)
                            }
                        }
                        if (editBoard == null) {
                            val controlTitle = stringResource(R.string.cc_title)
                            Surface(onClick = openControlCenter, shape = RoundedCornerShape(18.dp), color = palette.glass, border = glassBorder()) {
                                Column(
                                    Modifier.size(48.dp).semantics { contentDescription = controlTitle },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(painterResource(R.drawable.ss_settings), contentDescription = null,
                                        modifier = Modifier.size(26.dp), tint = palette.accent)
//                                    Text(
//                                        stringResource(R.string.cc_shortcut),
//                                        modifier = Modifier.clearAndSetSemantics {},
//                                        style = MaterialTheme.typography.labelSmall,
//                                        color = Color.White,
//                                        maxLines = 1,
//                                        overflow = TextOverflow.Ellipsis,
//                                    )
                                }
                            }
                        }
                    }
                }

            }
        }
        val shortcuts: @Composable (Modifier) -> Unit = { modifier ->
            val rows = gridRows
            val gridDensity = LocalDensity.current
            // In edit mode every folder has a resize handle at the corner of its card, and every widget at the
            // corner of its box, in grid coordinates.
            val editHandles: () -> List<Pair<Int, Offset>> = {
                val folderHandles = folderSlots.indices.filter { folderSlots[it] != null && placement.coveredAnchor(it) == null }.map { index ->
                    val span = placement.spanAt(index)
                    val box = Rect(
                        gridGeometry.cellOrigin(index),
                        Size(gridGeometry.cellWidth * span.width, gridGeometry.cellHeight * span.height),
                    )
                    index to folderCardRect(box, span.isSingle, gridGeometry.compact, gridDensity).bottomRight
                }
                val widgetHandles = widgetKeys.indices.filter { widgetKeys[it] != null && it !in liftedWidgets }.map { index ->
                    val span = placement.spanAt(index)
                    index to with(gridDensity) {
                        gridGeometry.cellOrigin(index) + Offset(
                            gridGeometry.cellWidth * span.width - WidgetInsetX.toPx(),
                            gridGeometry.cellHeight * span.height - WidgetInsetY.toPx(),
                        )
                    }
                }
                folderHandles + widgetHandles
            }
            val gridCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
            BoxWithConstraints(
                modifier.fillMaxWidth()
                    .onGloballyPositioned {
                        gridCoordinates[0] = it
                        gridGeometry.coordinates = it
                        reportGridBounds(it.boundsInRoot())
                    }
                    .then(if (editBoard != null) Modifier.folderHandles(editHandles, ::beginFolderResize,
                        ::followFolderResize, ::endFolderResize) else Modifier),
            ) {
                val compactGrid = landscape || maxHeight / shownRows.visible < 84.dp
                val cellWidth = maxWidth / gridColumns
                val cellHeight = maxHeight / shownRows.visible
                // The grid shrinks while an auto-hidden Dock shows. An Android widget keeps the size it has with the
                // Dock hidden and is drawn smaller instead: its app lays it out for one size, so a shorter box would
                // cut off its bottom, and its app hears no new size each time the Dock comes and goes.
                val dockGrowth = if (restFooterHeight > 0.dp) (footerHeight - restFooterHeight).coerceAtLeast(0.dp) else 0.dp
                val restCellHeight = (maxHeight + dockGrowth) / shownRows.visible
                /** The top-left corner of the cell at [index]. */
                fun cellOffset(index: Int) = Modifier.offset(
                    x = cellWidth * (index % gridColumns), y = cellHeight * shownRows.top(index / gridColumns),
                )
                val gridEditBoard = editBoard ?: folderDragBoard
                val density = LocalDensity.current
                gridGeometry.cellWidth = with(density) { cellWidth.toPx() }
                gridGeometry.cellHeight = with(density) { cellHeight.toPx() }
                gridGeometry.columns = gridColumns
                gridGeometry.compact = compactGrid
                fun spanArea(span: FolderSpan) = DpSize(cellWidth * span.width, cellHeight * span.height)

                @Composable
                fun WidgetAt(index: Int, key: String, item: HomeWidget, area: DpSize, cellWidth: Dp, cellHeight: Dp) {
                    val target = HomeEditTarget.Grid(index)
                    val label = widgetLabel(item)
                    // A widget that changes size from its menu, such as a Summary that hides a part, grows or shrinks
                    // into its new cells. While its handle is dragged it follows the finger instead.
                    val handled = index == folderResizing.anchor
                    val shownWidth by animateDpAsState(area.width, if (handled) snap() else tween(220, easing = FastOutSlowInEasing), label = "Lebar widget")
                    val shownHeight by animateDpAsState(area.height, if (handled) snap() else tween(220, easing = FastOutSlowInEasing), label = "Tinggi widget")
                    Box(
                        cellOffset(index)
                            .size(shownWidth, shownHeight)
                            .then(if (index == folderResizing.anchor) Modifier.zIndex(1f) else Modifier
                                .slideFromLastCell(key, index, gridGeometry, gridHistory))
                            .liftedByDrag(editBoard ?: directWidgetBoard, target)
                            .testTag("home-widget-${item.kind.name}")
                            .then(if (editBoard == null && directWidgetBoard != null) {
                                Modifier.homeHoldDrag(directWidgetBoard, target, label, moveWith(directWidgetBoard),
                                    onHold = { widgetSelection = index })
                            } else Modifier)
                            .padding(horizontal = WidgetInsetX, vertical = WidgetInsetY),
                        contentAlignment = Alignment.Center,
                    ) {
                        // The drawn card, not its whole cells, is what a double tap must miss: the margin around a
                        // card that wraps its parts is empty Home.
                        Box(
                            Modifier.fillMaxWidth().occupiedBy("widget-$key").then(
                                if (item.kind == HomeWidgetKind.Android) Modifier.fillMaxHeight()
                                // The card wraps its parts, so a part shown or hidden grows or shrinks the card itself.
                                else Modifier.animateContentSize(tween(220, easing = FastOutSlowInEasing)),
                            ).then(rainSurfaces.edge("widget-$key", showRainImpacts)),
                            contentAlignment = Alignment.Center,
                        ) {
                            WidgetContent(item, DpSize(area.width - WidgetInsetX * 2, area.height * (restCellHeight / cellHeight) - WidgetInsetY * 2))
                        }
                        if (editBoard != null) {
                            Box(Modifier.matchParentSize().homeEditDrag(editBoard, target, label, moveWith(editBoard)))
                            HomeEditRemoveBadge(
                                stringResource(R.string.home_edit_remove_widget, label),
                                Modifier.align(Alignment.TopStart).offset(x = (-10).dp, y = (-4).dp),
                            ) { moveEditItem(target, HomeEditTarget.Remove) }
                            val handleDensity = LocalDensity.current
                            Box(Modifier.matchParentSize()) {
                                ResizeHandle(with(handleDensity) {
                                    Offset((area.width - WidgetInsetX * 2).toPx(), (area.height - WidgetInsetY * 2).toPx())
                                })
                            }
                        }
                        LauncherContextMenu(widgetSelection == index, { widgetSelection = null }, widgetActions(index, item, true))
                    }
                }

                @Composable
                fun FolderAt(index: Int, folder: HomeFolder, area: DpSize? = null) {
                    val source = HomeEditTarget.Grid(index)
                    val dragModifier = if (editBoard == null) {
                        Modifier.homeHoldDrag(
                            folderDragBoard, source, folder.title, moveWith(folderDragBoard),
                            onHold = {}, onPress = { folderMenu = index }, onDragStart = { folderMenu = null },
                        ).semantics { onLongClick(folderMenuLabel) { folderMenu = index; true } }
                    } else Modifier
                    HomeFolderTile(
                        folder, folder.apps.mapNotNull(appsByKey::get), icons, compact = compactGrid,
                        area = area,
                        surfaceModifier = rainSurfaces.edge("folder-$index", showRainImpacts),
                        launch = launch.takeIf { editBoard == null },
                        modifier = dragModifier.graphicsLayer {
                            alpha = if (folderDragBoard.drag?.source == source) .30f else 1f
                        },
                        reportBounds = { folderBounds[index] = it },
                        open = {
                            if (editBoard == null) {
                                folderAnchor = folderBounds[index]
                                openFolderSlot = index
                            }
                        },
                    )
                }
                // The widget being dragged keeps its slot while the page previews the move around it.
                val draggedWidget = ((editBoard ?: directWidgetBoard)?.drag?.source as? HomeEditTarget.Grid)?.slot
                    ?.takeIf { widgetKeys.getOrNull(it) != null }
                Column(Modifier.fillMaxSize()) {
                    repeat(rows) { row ->
                        if (row in shownRows.hidden) return@repeat
                        Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            repeat(gridColumns) cell@{ column ->
                                val index = row * gridColumns + column
                                val app = slots.getOrNull(index)
                                val folder = folderSlots.getOrNull(index)
                                val reserved = index in placement.anchors || placement.coveredAnchor(index) != null ||
                                    index == folderResizing.anchor || (widgetKeys.getOrNull(index) != null && index != draggedWidget)
                                if (reserved) {
                                    // Still a target, so a widget or large folder can move over cells it covers.
                                    Spacer(Modifier.weight(1f).fillMaxHeight()
                                        .homeEditTarget(gridEditBoard, HomeEditTarget.Grid(index), showIdleBorder = false, marks = draggedWidget == null)
                                        .homeEditTarget(directWidgetBoard.takeIf { editBoard == null }, HomeEditTarget.Grid(index),
                                            showIdleBorder = false, marks = draggedWidget == null))
                                    return@cell
                                }
                                val editTarget = HomeEditTarget.Grid(index)
                                val itemKey = app?.key ?: folder?.apps?.joinToString()
                                Box(
                                    Modifier.weight(1f).fillMaxWidth().then(
                                        if (app != null || folder != null) Modifier.occupiedBy("slot-$index")
                                        else Modifier,
                                    ).then(
                                        if (itemKey != null) Modifier.slideFromLastCell(itemKey, index, gridGeometry, gridHistory)
                                        else Modifier,
                                    ).then(
                                        if (index < slotCount) {
                                            Modifier.fillMaxHeight()
                                                .then(if (editBoard != null) Modifier.padding(2.dp) else Modifier)
                                                // The dragged widget's own slot is not marked as its source when the preview
                                                // moved another item into it.
                                                .homeEditTarget(gridEditBoard.takeIf { index != draggedWidget }, editTarget,
                                                    showIdleBorder = editBoard != null, empty = app == null && folder == null,
                                                    marks = draggedWidget == null)
                                                .homeEditTarget(directWidgetBoard.takeIf { editBoard == null && index != draggedWidget },
                                                    editTarget, showIdleBorder = false, marks = draggedWidget == null)
                                        } else Modifier,
                                    ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val active = index == highlightedSlot
                                    val empty = app == null && folder == null
                                    if (index < slotCount && isDragging && empty) {
                                        val shape = RoundedCornerShape(15.dp)
                                        Box(
                                            Modifier.size(if (compactGrid) 43.dp else 54.dp)
                                                .background(palette.scrim.copy(alpha = if (active) .67f else .48f), shape)
                                                .border(
                                                    if (active) 2.dp else 1.dp,
                                                    palette.accent.copy(alpha = if (active) 1f else .64f), shape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("+", color = palette.accent, style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                    if (folder != null) FolderAt(index, folder.copy(span = FolderSpan.Single))
                                    if (app != null) {
                                        val options = { gridSelection = app }
                                        AppTile(
                                            app, icons,
                                            Modifier.fillMaxWidth().then(
                                                if (editBoard == null) Modifier
                                                    .dragShortcut(app, updateDrag, finishDrag, options) { launch(app) }
                                                    .semantics {
                                                        onClick { launch(app); true }
                                                        onLongClick(manageShortcutLabel) { options(); true }
                                                    }
                                                else Modifier,
                                            ),
                                            launch = { launch(app) }, framed = true, handleClick = false, compact = compactGrid,
                                            iconModifier = rainSurfaces.edge("app-$index", showRainImpacts),
                                        )
                                        LauncherContextMenu(
                                            gridSelection == app, { gridSelection = null },
                                            buildList {
                                                if (canPickAppWidget(app)) add(LauncherMenuAction(pickWidgetLabel, R.drawable.launcher_menu_widgets) { pickAppWidget(app) })
                                                add(LauncherMenuAction(removeFromHomeLabel, R.drawable.launcher_menu_remove_home) { toggleGrid(app) })
                                            },
                                            app,
                                        )
                                    }
                                    val editLabel = app?.label ?: folder?.title
                                    if (editBoard != null && editLabel != null) {
                                        Box(Modifier.matchParentSize().homeEditDrag(editBoard, editTarget, editLabel, moveEditItem))
                                    }
                                    if (editBoard != null && folder != null) {
                                        FolderEditMarks(DpSize(cellWidth - 4.dp, cellHeight - 4.dp), single = true, compactGrid,
                                            stringResource(R.string.home_edit_ungroup_folder, folder.title)) { ungroupFolder(index) }
                                    }
                                    if (isDragging && active && !empty) {
                                        Box(Modifier.size(if (compactGrid) 50.dp else 62.dp).border(2.dp, palette.accent, RoundedCornerShape(17.dp)))
                                    }
                                }
                            }
                        }
                    }
                }
                placement.anchors.forEach { index ->
                    if (index == folderResizing.anchor) return@forEach
                    val folder = folderSlots.getOrNull(index) ?: return@forEach
                    val target = HomeEditTarget.Grid(index)
                    val area = spanArea(placement.spanAt(index))
                    Box(
                        cellOffset(index)
                            .size(area)
                            .slideFromLastCell(folder.apps.joinToString(), index, gridGeometry, gridHistory)
                            .liftedByDrag(editBoard, target)
                            .occupiedBy("slot-$index")
                            .homeEditTarget(gridEditBoard, target, showIdleBorder = editBoard != null)
                            .then(if (isDragging && highlightedSlot == index) {
                                Modifier.border(2.dp, palette.accent, RoundedCornerShape(17.dp))
                            } else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        FolderAt(index, folder, area)
                        if (editBoard != null) {
                            Box(Modifier.matchParentSize().homeEditDrag(editBoard, target, folder.title, moveWith(editBoard)))
                            FolderEditMarks(area, single = false, compactGrid,
                                stringResource(R.string.home_edit_ungroup_folder, folder.title)) { ungroupFolder(index) }
                        }
                    }
                }
                widgetKeys.forEachIndexed { index, key ->
                    val item = key?.let(widgets::get) ?: return@forEachIndexed
                    if (index in liftedWidgets) return@forEachIndexed
                    // While its handle is dragged the widget follows the finger, then settles to the chosen size.
                    val area = if (index == folderResizing.anchor) with(density) {
                        DpSize(folderResizing.size.width.toDp(), folderResizing.size.height.toDp())
                    } else spanArea((if (index == draggedWidget) dragPlacement else placement).spanAt(index))
                    androidx.compose.runtime.key(key) {
                        WidgetAt(index, key, item, area, cellWidth, cellHeight)
                    }
                }
                // Where a dragged widget or large folder will land, drawn over the cells it will cover.
                val landing = (editBoard ?: directWidgetBoard)?.drag?.let { move ->
                    val source = (move.source as? HomeEditTarget.Grid)?.slot ?: return@let null
                    if (source !in dragPlacement.anchors || move.target == null) return@let null
                    largeItemDestination(source, move)?.let { it to dragPlacement.spanAt(source) }
                }
                SideEffect { reportWidgetMove(landing?.first?.let { to -> draggedWidget?.let { it to to } }) }
                // An item carried here from another page lands under the finger when it fits, or in the closest free place.
                val incomingLanding = incoming?.let { (move, span) ->
                    val grid = gridCoordinates[0]?.takeIf { it.isAttached } ?: return@let null
                    if (gridGeometry.cellWidth <= 0f || gridGeometry.cellHeight <= 0f) return@let null
                    val topLeft = grid.localPositionOf(grid.findRootCoordinates(), move.originBounds.topLeft + (move.position - move.origin))
                    val column = (topLeft.x / gridGeometry.cellWidth).roundToInt().coerceIn(0, (gridColumns - span.width).coerceAtLeast(0))
                    val row = shownRows.rowAt((topLeft.y / gridGeometry.cellHeight).roundToInt())
                        .coerceIn(0, (gridRows - span.height).coerceAtLeast(0))
                    placement.firstFree(span, preferred = row * gridColumns + column)?.let { it to span }
                }
                SideEffect { if (incoming != null) reportIncomingCell(incomingLanding?.first) }
                (landing ?: incomingLanding)?.let { (anchor, span) ->
                    Box(
                        cellOffset(anchor)
                            .size(spanArea(span)).padding(3.dp)
                            .background(palette.accent.copy(alpha = .16f), RoundedCornerShape(18.dp))
                            .border(2.dp, palette.accent, RoundedCornerShape(18.dp)),
                    )
                }
                folderResizing.anchor?.let { index ->
                    val folder = folderSlots.getOrNull(index) ?: return@let
                    // Follows the finger while the page previews the closest size, then settles to it.
                    val live = with(density) { DpSize(folderResizing.size.width.toDp(), folderResizing.size.height.toDp()) }
                    val single = folderResizing.span.isSingle && !folderResizing.dragging
                    Box(
                        cellOffset(index)
                            .size(live).clearAndSetSemantics { hideFromAccessibility() },
                        contentAlignment = Alignment.Center,
                    ) {
                        HomeFolderTile(
                            folder.copy(span = folderResizing.span), folder.apps.mapNotNull(appsByKey::get), icons,
                            compact = compactGrid, area = live.takeUnless { single }, launch = null, open = {},
                        )
                    }
                }
                val draggedFolder = folderDragBoard.drag?.source as? HomeEditTarget.Grid
                if (draggedFolder != null) {
                    val index = draggedFolder.slot
                    val folder = folderSlots.getOrNull(index)
                    if (folder != null) {
                        val area = spanArea(placement.spanAt(index)).takeIf { index in placement.anchors }
                        val iconSize = area?.let { folderCardSize(it, compactGrid).height } ?: if (compactGrid) 44.dp else 56.dp
                        Box(
                            Modifier.offset {
                                val rootPosition = folderDragBoard.drag?.position ?: Offset.Zero
                                val local = gridCoordinates[0]?.takeIf { it.isAttached }?.let {
                                    it.localPositionOf(it.findRootCoordinates(), rootPosition)
                                } ?: Offset.Zero
                                IntOffset((local.x - 64.dp.toPx()).roundToInt(), (local.y - iconSize.toPx() / 2).roundToInt())
                            }.width(128.dp).clearAndSetSemantics { hideFromAccessibility() },
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            val preview = if (area == null) folder.copy(span = FolderSpan.Single) else folder
                            HomeFolderTile(preview, folder.apps.mapNotNull(appsByKey::get), icons, compact = compactGrid,
                                area = area, launch = null, open = {})
                        }
                    }
                }
            }
        }
        val contentModifier = Modifier.fillMaxSize().then(blurUnderFolder)
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
            .padding(horizontal = 22.dp, vertical = 8.dp)
        if (landscape) {
            Row(contentModifier, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(.9f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    header()
                    LiftedWidgets()
                }
                Column(Modifier.weight(1.1f).fillMaxHeight()) {
                    shortcuts(Modifier.weight(1f))
                    Spacer(Modifier.height(footerHeight))
                }
            }
        } else {
            Column(contentModifier, verticalArrangement = Arrangement.SpaceBetween) {
                header()
                shortcuts(Modifier.weight(1f).padding(top = 8.dp))
                Spacer(Modifier.height(footerHeight))
            }
        }
        rainSurfaces.Overlay(showRainImpacts, Modifier.matchParentSize())
        if (folderBlur > 0f) WallpaperBlur { folderBlur }
        val focusedFolder = folderResizing.anchor ?: folderMenu
        val focused = focusedFolder?.let(folderSlots::getOrNull)
        if (focusedFolder != null && focused != null) {
            val density = LocalDensity.current
            val span = if (folderResizing.anchor != null) folderResizing.span else placement.spanAt(focusedFolder)
            val size = if (folderResizing.anchor != null) folderResizing.size
                else Size(gridGeometry.cellWidth * span.width, gridGeometry.cellHeight * span.height)
            val box = run {
                val home = homeCoordinates[0]?.takeIf { it.isAttached } ?: return@run null
                val grid = gridGeometry.coordinates?.takeIf { it.isAttached } ?: return@run null
                val origin = home.localPositionOf(grid, gridGeometry.cellOrigin(focusedFolder))
                Rect(origin, size)
            }
            val single = span.isSingle && !folderResizing.dragging
            FolderMenuOverlay(
                menuVisible = folderMenu != null,
                card = box?.let { folderCardRect(it, single, gridGeometry.compact, density) },
                resizing = folderResizing.anchor != null,
                folderCopy = {
                    val area = box?.let { with(density) { DpSize(it.width.toDp(), it.height.toDp()) } }
                    HomeFolderTile(
                        focused, focused.apps.mapNotNull(appsByKey::get), icons, compact = gridGeometry.compact,
                        area = area.takeUnless { single }, launch = launch,
                        open = {
                            folderMenu = null
                            folderAnchor = folderBounds[focusedFolder]
                            openFolderSlot = focusedFolder
                        },
                    )
                },
                folderBox = box,
                openFolder = {
                    folderMenu = null
                    folderAnchor = folderBounds[focusedFolder]
                    openFolderSlot = focusedFolder
                },
                editFolder = {
                    folderMenu = null
                    editFolderSlot = focusedFolder
                },
                close = { folderMenu = null },
                beginResize = { beginFolderResize(focusedFolder) },
                followResize = { distance -> followFolderResize(focusedFolder, distance) },
                endResize = { endFolderResize(focusedFolder) },
            )
        }
    }

    editFolderSlot?.let { slot ->
        folderSlots.getOrNull(slot)?.let { folder ->
            EditHomeFolder(folder, folder.apps.mapNotNull(appsByKey::get), icons,
                close = { editFolderSlot = null }, save = { saveFolder(slot, it) })
        }
    }
    openFolderSlot?.let { slot ->
        folderSlots.getOrNull(slot)?.let { folder ->
            HomeFolderDialog(
                folder, folder.apps.mapNotNull(appsByKey::get), icons,
                close = { openFolderSlot = null },
                launch = launch,
                rename = { renameFolder(slot, it) },
                anchor = folderAnchor,
                moveOut = moveFromFolder,
                reorder = { ordered -> reorderFolder(slot, ordered) },
            )
        }
    }

}

/** Space between the search pill or page dots and a visible Dock. */
private val PillDockGap = 10.dp

@Composable
internal fun HomeFooter(
    autoHideDock: Boolean,
    dockRevealed: Boolean,
    onDockReveal: (Boolean) -> Unit,
    dockGestureEnabled: Boolean,
    dock: List<LauncherApp>,
    pageIndex: Int,
    pageCount: Int,
    searchPill: Boolean,
    pagesMoving: Boolean,
    openSearch: () -> Unit,
    icons: LauncherIcons,
    editBoard: HomeEditBoard?,
    widgetBoard: HomeEditBoard,
    rainVisible: Boolean,
    launch: (LauncherApp) -> Unit,
    unpin: (LauncherApp) -> Unit,
    pickAppWidget: (LauncherApp) -> Unit,
    canPickAppWidget: (LauncherApp) -> Boolean,
    reorderDock: (Int, Int) -> Unit,
    reportHeight: (Int) -> Unit,
    /** Tells the footer's height when an auto-hidden Dock is hidden, which the grid lays Android widgets out for. */
    reportRestHeight: (Int) -> Unit,
    folderFocus: HomeFolderFocus,
    /** How far edit mode has opened; the Dock slides down and fades with it, as in HyperOS. */
    editProgress: () -> Float,
) {
    val palette = LocalLauncherPalette.current
    val pickWidgetLabel = stringResource(R.string.home_pick_widget)
    val removeFromDockLabel = stringResource(R.string.home_remove_from_dock)
    val showDockLabel = stringResource(R.string.home_show_dock)
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var selected by remember { mutableStateOf<LauncherApp?>(null) }
    val dockVisible = !autoHideDock || dockRevealed
    val currentDockVisible by rememberUpdatedState(dockVisible)
    val revealDock by rememberUpdatedState(onDockReveal)
    var dockHeight by remember { mutableIntStateOf(0) }
    var dockDrag by remember { mutableStateOf<Float?>(null) }
    val dockProgress = animateFloatAsState(
        dockDrag ?: if (dockVisible) 1f else 0f,
        animationSpec = if (dockDrag == null) tween(230, easing = FastOutSlowInEasing) else snap(),
        label = "Posisi Dock",
    )
    val revealThreshold = with(LocalDensity.current) { 24.dp.toPx() }
    // Matches the blur of Home under an open folder menu.
    val menuBlur by animateFloatAsState(
        if (folderFocus.dismiss != null) 1f else 0f, tween(300, easing = FastOutSlowInEasing), label = "Blur footer",
    )
    LaunchedEffect(dockVisible) {
        if (!dockVisible) selected = null
    }
    val rainSurfaces = remember { HomeRainSurfaces() }
    val showRainImpacts = rainVisible && dockVisible && editBoard == null && widgetBoard.drag == null && selected == null &&
        folderFocus.dismiss == null
    val dockBoard = remember { HomeEditBoard() }
    // Apps that change place in the Dock slide there; the one dropped by the finger is already in place.
    val dockHistory = remember { mutableMapOf<String, Int>() }
    var dockItemWidth by remember { mutableFloatStateOf(0f) }
    var droppedDockKey by remember { mutableStateOf<String?>(null) }
    val moveDock: (HomeEditTarget, HomeEditTarget) -> Unit = { source, target ->
        if (source is HomeEditTarget.Dock) {
            droppedDockKey = dock.getOrNull(source.slot)?.key
            when (target) {
                is HomeEditTarget.Dock -> reorderDock(source.slot, target.slot)
                HomeEditTarget.Remove -> dock.getOrNull(source.slot)?.let(unpin)
                else -> Unit
            }
        }
    }
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
        .padding(horizontal = 22.dp, vertical = 8.dp)) {
        val footer: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier.onSizeChanged {
                reportHeight(it.height)
                if (!autoHideDock || dockProgress.value == 0f) reportRestHeight(it.height)
            }
                .blurredByFolderMenu({ menuBlur }, folderFocus.dismiss), horizontalAlignment = Alignment.CenterHorizontally) {
                // The row stays while the pill is on, so entering edit mode never moves the grid.
                if (searchPill || pageCount > 1) {
                    Row(
                        Modifier.fillMaxWidth().height(24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val movingWidget = widgetBoard.drag != null
                        if (movingWidget && pageIndex > 0) {
                            Text(stringResource(R.string.home_page_previous, pageIndex), Modifier.homeEditTarget(widgetBoard, HomeEditTarget.Page(pageIndex - 1))
                                .padding(horizontal = 8.dp, vertical = 3.dp), color = palette.accent,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        val indicator = footerIndicator(
                            searchPill = searchPill,
                            pageCount = pageCount,
                            pagesMoving = rememberPagesMovingWithHold(pagesMoving),
                            editing = editBoard != null || widgetBoard.drag != null,
                        )
                        HomePageIndicator(indicator, pageIndex, pageCount, openSearch,
                            Modifier.padding(horizontal = 8.dp).fillMaxHeight())
                        if (movingWidget && pageIndex < pageCount - 1) {
                            Text(stringResource(R.string.home_page_next, pageIndex + 2), Modifier.homeEditTarget(widgetBoard, HomeEditTarget.Page(pageIndex + 1))
                                .padding(horizontal = 8.dp, vertical = 3.dp), color = palette.accent,
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (dock.isNotEmpty()) {
                        // Space between the pill and the Dock, growing with the Dock as it is revealed.
                        Spacer(Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val height = (PillDockGap.toPx() * dockProgress.value).roundToInt()
                            layout(placeable.width, height) { placeable.place(0, 0) }
                        })
                    }
                }
                if (dock.isNotEmpty()) {
                    Box(
                        Modifier.graphicsLayer {
                            val editing = editProgress()
                            alpha = 1f - editing
                            translationY = editing * (size.height + 16.dp.toPx())
                        }.widthIn(max = 420.dp).fillMaxWidth().clipToBounds().then(
                            if (dockGestureEnabled) Modifier.pointerInput(revealThreshold) {
                                var startProgress = 0f
                                var gestureStarted = false
                                trackSurfaceDrag(
                                    verticalOnly = true,
                                    onMove = { distance ->
                                        if (!gestureStarted) {
                                            startProgress = dockProgress.value
                                            gestureStarted = true
                                        }
                                        dockDrag = (startProgress - distance.y / dockHeight.coerceAtLeast(1))
                                            .coerceIn(0f, 1f)
                                    },
                                    onRelease = { distance, _ ->
                                        val travel = if (currentDockVisible) distance.y else -distance.y
                                        if (travel >= revealThreshold) revealDock(!currentDockVisible)
                                        gestureStarted = false
                                        dockDrag = null
                                    },
                                    onCancel = {
                                        gestureStarted = false
                                        dockDrag = null
                                    },
                                )
                            } else Modifier,
                        ),
                    ) {
                        if (autoHideDock) {
                            Box(
                                Modifier.align(Alignment.Center).size(width = 70.dp, height = 44.dp)
                                    .graphicsLayer { alpha = 1f - dockProgress.value }
                                    .then(if (!dockRevealed && dockGestureEnabled) {
                                        Modifier.clickable(role = Role.Button) { revealDock(true) }
                                            .semantics { contentDescription = showDockLabel }
                                    } else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(30.dp, 4.dp).background(palette.accent, RoundedCornerShape(50)))
                            }
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth().layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                val progress = dockProgress.value
                                val collapsedHeight = if (autoHideDock) 44.dp.roundToPx() else placeable.height
                                val height = constraints.constrainHeight(
                                    (collapsedHeight + (placeable.height - collapsedHeight) * progress).roundToInt(),
                                )
                                layout(placeable.width, height) {
                                    val offset = ((placeable.height + 8.dp.toPx()) * (1f - progress)).roundToInt()
                                    placeable.placeRelative(0, height - placeable.height + offset)
                                }
                            }.onSizeChanged { dockHeight = it.height }
                                .then(if (dockVisible) Modifier.testTag("home-dock")
                                    else Modifier.clearAndSetSemantics { hideFromAccessibility() })
                                .then(rainSurfaces.edge("dock", showRainImpacts))
                                .glassEdge(RoundedCornerShape(28.dp), BorderStroke(1.dp, Color.White.copy(alpha = .14f))),
                            shape = RoundedCornerShape(28.dp),
                            color = palette.glass,
                        ) {
                            Row(
                                Modifier.padding(vertical = if (landscape) 3.dp else 8.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                dock.forEachIndexed { index, app ->
                                    val target = HomeEditTarget.Dock(index)
                                    // Hold and drag reorders the Dock; it hides in edit mode, as in HyperOS.
                                    val held = dockBoard.drag?.takeIf { it.source == target }
                                    val slide = remember(app.key, index) {
                                        val previous = dockHistory[app.key]
                                        Animatable(
                                            if (previous == null || previous == index || app.key == droppedDockKey) 0f
                                            else (previous - index) * dockItemWidth,
                                        )
                                    }
                                    LaunchedEffect(slide) {
                                        if (slide.value != 0f) slide.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                                    }
                                    SideEffect { dockHistory[app.key] = index }
                                    Box(
                                        Modifier.weight(1f).homeEditTarget(dockBoard, target, showIdleBorder = false)
                                            .then(if (editBoard == null && dockVisible) Modifier.homeHoldDrag(
                                                dockBoard, target, app.label, moveDock,
                                                onHold = {}, onPress = { selected = app }, onDragStart = { selected = null },
                                            ) else Modifier)
                                            .zIndex(if (held != null) 1f else 0f)
                                            .onSizeChanged { dockItemWidth = it.width.toFloat() }
                                            .graphicsLayer {
                                                translationX = held?.let { it.position.x - it.origin.x } ?: slide.value
                                            },
                                    ) {
                                        AppTile(app, icons, Modifier.fillMaxWidth(), { launch(app) }, { selected = app },
                                            compact = landscape, handleClick = editBoard == null && dockVisible)
                                        LauncherContextMenu(
                                            selected == app, { selected = null },
                                            buildList {
                                                if (canPickAppWidget(app)) add(LauncherMenuAction(pickWidgetLabel, R.drawable.launcher_menu_widgets) { pickAppWidget(app) })
                                                add(LauncherMenuAction(removeFromDockLabel) { unpin(app) })
                                            },
                                            app,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (landscape) {
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Spacer(Modifier.weight(.9f))
                footer(Modifier.weight(1.1f))
            }
        } else {
            footer(Modifier.align(Alignment.BottomCenter).fillMaxWidth())
        }
        rainSurfaces.Overlay(showRainImpacts, Modifier.matchParentSize())
    }
}

@Composable
private fun Clock(date: Boolean, compact: Boolean, open: (() -> Unit)? = null) {
    val openCalendarLabel = stringResource(R.string.home_open_calendar)
    if (date && open != null) {
        Box {
            ClockText(date = true, compact = compact)
            Box(
                Modifier.matchParentSize()
                    .semantics { contentDescription = openCalendarLabel }
                    .clickable(role = Role.Button, onClick = open),
            )
        }
    } else {
        ClockText(date, compact, open)
    }
}

@Composable
private fun ClockText(date: Boolean, compact: Boolean, open: (() -> Unit)? = null) {
    val color = if (date) LocalLauncherPalette.current.accent else Color.White
    AndroidView(factory = { context ->
        TextClock(context).apply {
            if (date) {
                val pattern = android.text.format.DateFormat.getBestDateTimePattern(
                    context.resources.configuration.locales[0], "EEEEdMMM",
                )
                format12Hour = pattern
                format24Hour = pattern
                setAllCaps(true)
            } else {
                fun clockPattern(pattern: String): CharSequence =
                    android.text.SpannableString(pattern).apply {
                        setSpan(android.text.style.TypefaceSpan(android.graphics.Typeface.create(
                            "sans-serif-medium", android.graphics.Typeface.NORMAL,
                        )), 0, pattern.indexOf(':'), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                format12Hour = clockPattern("h:mm")
                format24Hour = clockPattern("HH:mm")
            }
            textSize = if (date) 13f else if (compact) 44f else 68f
            letterSpacing = if (date) .12f else -.035f
            maxLines = 1
            typeface = android.graphics.Typeface.create(
                if (date) "sans-serif-medium" else "sans-serif-light",
                android.graphics.Typeface.NORMAL,
            )
            setShadowLayer(5f, 0f, 2f, android.graphics.Color.BLACK)
            includeFontPadding = false
        }
    }, update = {
        it.setTextColor(color.toArgb())
        it.textSize = if (date) 13f else if (compact) 44f else 68f
        it.setOnClickListener(if (open == null) null else android.view.View.OnClickListener { open() })
        it.isClickable = open != null
    })
}

@Composable
private fun Modifier.homeBackgroundGestures(
    occupied: Map<String, LayoutCoordinates>,
    lockOnDoubleTap: Boolean,
    onLongPress: (() -> Unit)?,
    onTap: () -> Unit,
): Modifier {
    val tap by rememberUpdatedState(onTap)
    val lockEnabled by rememberUpdatedState(lockOnDoubleTap)
    val openStudio by rememberUpdatedState(onLongPress)
    val homeCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }

    return onGloballyPositioned { homeCoordinates[0] = it }.pointerInput(occupied) {
        var previousTapTime: Long? = null
        var previousTapPosition = Offset.Zero
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            val earlierTapTime = previousTapTime
            previousTapTime = null
            val rootPosition = homeCoordinates[0]?.takeIf { it.isAttached }?.localToRoot(down.position)
            if (openStudio == null || down.isConsumed || rootPosition == null || occupied.values.any {
                    it.isAttached && it.boundsInRoot().contains(rootPosition)
                }
            ) return@awaitEachGesture

            val release = withTimeoutOrNull(700L) {
                var up: PointerInputChange? = null
                while (up == null) {
                    val change = awaitPointerEvent(PointerEventPass.Final).changes.singleOrNull()
                        ?: return@withTimeoutOrNull HomeTapResult.Cancelled
                    if (change.id != down.id || change.isConsumed ||
                        (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                    ) return@withTimeoutOrNull HomeTapResult.Cancelled
                    if (change.changedToUpIgnoreConsumed()) up = change
                }
                HomeTapResult.Released(up.uptimeMillis)
            }
            if (release == null) {
                openStudio?.invoke()
            } else if (release is HomeTapResult.Released) {
                tap()
                if (!lockEnabled) return@awaitEachGesture
                if (earlierTapTime != null &&
                    down.uptimeMillis - earlierTapTime in
                        viewConfiguration.doubleTapMinTimeMillis..viewConfiguration.doubleTapTimeoutMillis &&
                    (down.position - previousTapPosition).getDistance() <= viewConfiguration.touchSlop * 2
                ) {
                    NavigationService.lockScreen()
                } else {
                    previousTapTime = release.time
                    previousTapPosition = down.position
                }
            }
        }
    }
}


private sealed interface HomeTapResult {
    data object Cancelled : HomeTapResult
    data class Released(val time: Long) : HomeTapResult
}

/** Space between a widget and the edges of its cells. */
/**
 * Lays its content out at [size] and, when the space given is smaller, draws it scaled down to fit, centered, so
 * nothing is cut off.
 */
private fun Modifier.drawnSmallerToFit(size: DpSize): Modifier = layout { measurable, constraints ->
    val width = size.width.roundToPx().coerceAtLeast(1)
    val height = size.height.roundToPx().coerceAtLeast(1)
    val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(width, height))
    val boxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else width
    val boxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else height
    val scale = minOf(1f, boxWidth / width.toFloat(), boxHeight / height.toFloat())
    layout(boxWidth, boxHeight) {
        placeable.placeWithLayer((boxWidth - width) / 2, (boxHeight - height) / 2) {
            scaleX = scale
            scaleY = scale
        }
    }
}

private val WidgetInsetX = 3.dp
private val WidgetInsetY = 4.dp

/** A Summary or Controls widget drawn beside the grid in landscape, with the slot it keeps on the page. */
private data class LiftedHomeWidget(val key: String, val slot: Int, val widget: HomeWidget)
