package com.vendsar.venos.home

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableIntStateOf
import com.vendsar.venos.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vendsar.venos.appearance.AtmosphereState
import com.vendsar.venos.appearance.WeatherEffect
import com.vendsar.venos.drawer.HomeExposure
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.launcher.LauncherMenuAction
import com.vendsar.venos.launcher.ShortcutDrag
import com.vendsar.venos.launcher.previewSlot
import com.vendsar.venos.media.SmartMediaHost
import com.vendsar.venos.studio.keepStudioSurfaceTouches
import com.vendsar.venos.weather.WeatherController
import com.vendsar.venos.weather.hasRain
import com.vendsar.venos.widgets.HomeWidgetHosting
import kotlin.math.abs

/** Activity actions Home needs. Kept small so the layer does not depend on MainActivity. */
internal interface HomeHost {
    val lockOnDoubleTap: Boolean
    fun launch(app: LauncherApp)
    fun toast(text: String)
    fun openCalendar()
    fun openClockMode()
    fun openClock()
    /** Opens the phone's weather app. Returns false when none is installed. */
    fun openWeatherApp(): Boolean
    fun requestAutomaticWeather()
    fun saveDock(apps: List<LauncherApp>)
}

/** How Home is scaled while Studio edits it. [progress] and [expanded] are read while drawing. */
internal class HomeStudioFrame(val progress: () -> Float, val expanded: () -> Float, val landscape: Boolean)

/** Where Home stands among the other screens: which of its actions are allowed right now. */
internal data class HomeConditions(
    /** Home is the screen in front, with no panel, Smart Space or Studio over it. */
    val inFront: Boolean,
    /** Home is the current screen and Studio is closed, though a panel may still be animating away. */
    val homeScreen: Boolean,
    val studioVisible: Boolean,
    val longPressOpensStudio: Boolean,
    val atmosphereVisible: Boolean,
    val dockGestureEnabled: Boolean,
    val hiddenFromAccessibility: Boolean,
)

/** Widget being dragged on Home, possibly across pages. */
internal class HomeWidgetDrag(
    val board: HomeEditBoard,
    val origin: Int?,
    val edgePage: Int?,
    val moving: Boolean,
    val landedOnPage: () -> Unit,
)

@SuppressLint("ModifierParameter") // [surface] wraps all of Home; [modifier] stays the pager's, as before.
@Composable
internal fun HomeLayer(
    layout: HomeLayoutStore,
    widgets: HomeWidgetSettings,
    androidWidget: HomeWidgetHosting,
    weather: WeatherController,
    media: SmartMediaHost,
    host: HomeHost,
    pager: PagerState,
    appsByKey: Map<String, LauncherApp>,
    dock: List<LauncherApp>,
    icons: LauncherIcons,
    conditions: HomeConditions,
    studio: HomeStudioFrame?,
    exposure: () -> HomeExposure?,
    onWidth: (Int) -> Unit,
    footerHeight: Dp,
    onFooterHeight: (Int) -> Unit,
    drag: ShortcutDrag?,
    gridBounds: MutableMap<String, Rect>,
    editBoard: HomeEditBoard?,
    widgetDrag: HomeWidgetDrag,
    dockRevealed: Boolean,
    onDockReveal: (Boolean) -> Unit,
    goToPage: (Int) -> Unit,
    openStudio: () -> Unit,
    openSmartSpace: () -> Unit,
    openWeatherDetails: () -> Unit,
    chooseCity: () -> Unit,
    openControlCenter: () -> Unit,
    openEntertainment: () -> Unit,
    /** Takes the widget at a slot of a page off Home, with Undo. */
    removeWidget: (Int, Int) -> Unit,
    pickAppWidget: (LauncherApp) -> Unit,
    canPickAppWidget: (LauncherApp) -> Boolean,
    updateDrag: (ShortcutDrag?) -> Unit,
    finishDrag: (ShortcutDrag) -> Unit,
    /** Opens the global search, from the search pill above the Dock. */
    openSearch: () -> Unit,
    /** Applied to all of Home, pages and Dock, such as the blur under the global search. */
    surface: Modifier = Modifier,
    /** Applied to the pager, where Home's swipe gestures attach. */
    modifier: Modifier = Modifier,
) {
    // A drag moves pages with dispatchRawDelta, which isScrollInProgress does not report.
    val pagesMoving by remember(pager) {
        derivedStateOf { pager.isScrollInProgress || abs(pager.currentPageOffsetFraction) > .001f }
    }
    val accessibility = if (conditions.hiddenFromAccessibility) Modifier.semantics { hideFromAccessibility() } else Modifier
    Box(accessibility.then(if (studio != null) Modifier.studioFrame(studio) else Modifier).then(surface).drawWithContent {
        val exposed = exposure()
        if (exposed == null) {
            drawContent()
        } else if (exposed.visible) {
            // Only the exposed part of Home should show during a gesture.
            clipRect(left = size.width * exposed.left, right = size.width * exposed.right, bottom = size.height * exposed.bottom) {
                this@drawWithContent.drawContent()
            }
        }
    }) {
        val folderFocus = remember { HomeFolderFocus() }
        var restFooterPx by remember { mutableIntStateOf(0) }
        val restFooterHeight = with(LocalDensity.current) { restFooterPx.toDp() }
        val atmosphere = AtmosphereState(
            weather.atmospherePreview ?: weather.current?.effect ?: WeatherEffect.None,
            daylight = weather.current?.daylight ?: true,
        )
        HorizontalPager(
            state = pager,
            userScrollEnabled = false,
            beyondViewportPageCount = if (widgetDrag.moving) 1 else 0,
            key = { layout.pages[it].id },
            modifier = Modifier.fillMaxSize().onSizeChanged { onWidth(it.width.coerceAtLeast(1)) }.then(modifier),
        ) { pageIndex ->
            HomePage(
                pageIndex, layout, widgets, androidWidget, weather, media, host, appsByKey, icons, conditions, atmosphere,
                footerHeight, restFooterHeight, drag, gridBounds, editBoard, widgetDrag, onDockReveal, goToPage, openStudio, openSmartSpace,
                openWeatherDetails, chooseCity, openControlCenter, openEntertainment, removeWidget, pickAppWidget, canPickAppWidget,
                updateDrag, finishDrag, folderFocus,
            )
        }
        BackHandler(enabled = conditions.dockGestureEnabled && dockRevealed) { onDockReveal(false) }
        HomeFooter(
            autoHideDock = layout.autoHideDock && !conditions.studioVisible,
            dockRevealed = dockRevealed,
            onDockReveal = onDockReveal,
            dockGestureEnabled = conditions.dockGestureEnabled,
            pickAppWidget = pickAppWidget,
            canPickAppWidget = canPickAppWidget,
            dock = dock,
            pageIndex = layout.pageIndex,
            pageCount = layout.pages.size,
            searchPill = widgets.searchPill,
            pagesMoving = pagesMoving,
            openSearch = openSearch,
            icons = icons,
            editBoard = editBoard,
            widgetBoard = widgetDrag.board,
            rainVisible = conditions.atmosphereVisible && atmosphere.effect.hasRain && drag == null,
            launch = host::launch,
            unpin = { host.saveDock(dock - it) },
            reorderDock = { from, to ->
                val changed = dock.toMutableList()
                java.util.Collections.swap(changed, from, to)
                host.saveDock(changed)
            },
            reportHeight = onFooterHeight,
            reportRestHeight = { restFooterPx = it },
            folderFocus = folderFocus,
            editProgress = { studio?.progress?.invoke() ?: 0f },
        )
    }
}

private fun Modifier.studioFrame(frame: HomeStudioFrame): Modifier = graphicsLayer {
    val progress = frame.progress()
    val expanded = frame.expanded()
    // Edit mode shrinks Home by about 8%, as in HyperOS; landscape keeps room for the tools beside it.
    val compactScale = if (frame.landscape) .81f else .92f
    val panelScale = if (frame.landscape) .47f else .44f
    val targetScale = compactScale + (panelScale - compactScale) * expanded
    val scale = 1f - (1f - targetScale) * progress
    scaleX = scale
    scaleY = scale
    transformOrigin = if (frame.landscape) TransformOrigin(.5f * (1f - expanded), 0f) else TransformOrigin(.5f, 0f)
    translationX = if (frame.landscape) 10.dp.toPx() * progress * expanded else 0f
    translationY = 16.dp.toPx() * progress
    shape = RoundedCornerShape(28.dp * progress)
    clip = progress > 0f
}.keepStudioSurfaceTouches().drawWithContent {
    drawContent()
    val progress = frame.progress()
    if (progress > 0f) {
        drawRoundRect(
            // Only the small Home beside Studio's settings is framed; edit mode shows Home without a frame.
            color = Color.White.copy(alpha = .14f * progress * frame.expanded()),
            cornerRadius = CornerRadius(28.dp.toPx() * progress),
            style = Stroke(2.dp.toPx()),
        )
    }
}

@Composable
private fun HomePage(
    pageIndex: Int,
    layout: HomeLayoutStore,
    widgets: HomeWidgetSettings,
    androidWidget: HomeWidgetHosting,
    weather: WeatherController,
    media: SmartMediaHost,
    host: HomeHost,
    appsByKey: Map<String, LauncherApp>,
    icons: LauncherIcons,
    conditions: HomeConditions,
    atmosphere: AtmosphereState,
    footerHeight: Dp,
    restFooterHeight: Dp,
    drag: ShortcutDrag?,
    gridBounds: MutableMap<String, Rect>,
    editBoard: HomeEditBoard?,
    widgetDrag: HomeWidgetDrag,
    onDockReveal: (Boolean) -> Unit,
    goToPage: (Int) -> Unit,
    openStudio: () -> Unit,
    openSmartSpace: () -> Unit,
    openWeatherDetails: () -> Unit,
    chooseCity: () -> Unit,
    openControlCenter: () -> Unit,
    openEntertainment: () -> Unit,
    /** Takes the widget at a slot of a page off Home, with Undo. */
    removeWidget: (Int, Int) -> Unit,
    pickAppWidget: (LauncherApp) -> Unit,
    canPickAppWidget: (LauncherApp) -> Boolean,
    updateDrag: (ShortcutDrag?) -> Unit,
    finishDrag: (ShortcutDrag) -> Unit,
    folderFocus: HomeFolderFocus,
) {
    val page = layout.pages[pageIndex]
    val currentPage = pageIndex == layout.pageIndex
    val localSelected = media.localSelected
    // While a folder's handle is dragged, the page shows where everything would go at the size under the finger.
    var resizePreview by remember(page.id) { mutableStateOf<FolderResize?>(null) }
    val shownSlots = resizePreview?.slots ?: page.slots
    val shownFolders = resizePreview?.folders ?: layout.folders
    val shownWidgets = resizePreview?.widgets?.takeIf { it.isNotEmpty() } ?: layout.widgets
    // While a widget is dragged over its page, the page shows where everything else would go if it were dropped
    // there, as a folder being resized does. The widget itself stays in its own slot so its gesture goes on.
    var widgetMove by remember(page.id) { mutableStateOf<Pair<Int, Int>?>(null) }
    val movePreview = widgetMove?.let { (from, to) ->
        val key = shownSlots.getOrNull(from)?.takeIf { it in shownWidgets } ?: return@let null
        val moved = shownSlots.swapWithWideFolders(from, to, layout.columns, layout.rows, shownFolders, shownWidgets)
        if (moved.indexOf(key) != to) return@let null
        Triple(from, key, moved)
    }
    val laidSlots = movePreview?.third ?: shownSlots
    val drawnSlots = movePreview?.let { (_, key, moved) -> moved.setHomeSlot(moved.indexOf(key), EmptyHomeSlot) } ?: shownSlots
    val noRoomToUngroup = stringResource(R.string.home_edit_no_room_ungroup)
    val context = LocalContext.current
    // Smallest and largest size of a widget: what a VenOS widget needs, or what an Android widget allows, up to the grid.
    fun widgetLimits(widget: HomeWidget): Pair<FolderSpan, FolderSpan> = when (widget.kind) {
        HomeWidgetKind.Android -> (androidWidget.minSpanOf(widget.appWidgetId, layout.columns) ?: FolderSpan.Single) to
            FolderSpan(layout.columns, layout.rows)
        else -> widget.minSpan(layout.columns) to widget.kind.maxSpan(layout.columns)
    }
    HomeScreen(
        footerHeight = footerHeight,
        restFooterHeight = restFooterHeight,
        slots = drawnSlots.map(appsByKey::get),
        folderSlots = drawnSlots.map(shownFolders::get),
        widgetKeys = drawnSlots.map { key -> key.takeIf { it in shownWidgets } }.let { keys ->
            val (from, key) = movePreview ?: return@let keys
            keys.toMutableList().also { if (from in it.indices) it[from] = key }
        },
        reportWidgetMove = { move -> if (widgetMove != move) widgetMove = move },
        appsByKey = appsByKey,
        renameFolder = { slot, name -> layout.renameFolder(pageIndex, slot, name) },
        saveFolder = { slot, folder ->
            if (!layout.updateFolderLayout(pageIndex, slot, folder)) host.toast(context.getString(R.string.home_folder_no_room))
        },
        incoming = widgetDrag.board.drag?.takeIf { widgetDrag.edgePage == pageIndex }?.let { move ->
            val from = widgetDrag.origin ?: return@let null
            val slot = (move.source as? HomeEditTarget.Grid)?.slot ?: return@let null
            val key = layout.pages.getOrNull(from)?.slots?.getOrNull(slot)?.takeUnless { it == EmptyHomeSlot } ?: return@let null
            move to itemSpan(key, layout.folders, layout.widgets)
        },
        reportIncomingCell = { widgetDrag.board.incomingCell = it },
        widgetLabel = { widget ->
            if (widget.kind == HomeWidgetKind.Android) androidWidget.labelOf(widget.appWidgetId) ?: context.getString(widget.kind.label)
            else context.getString(widget.kind.label)
        },
        reorderFolder = { slot, ordered -> layout.reorderFolder(pageIndex, slot, ordered) },
        moveFromFolder = { app ->
            if (!layout.moveOutOfFolder(pageIndex, app.key)) host.toast(context.getString(R.string.home_folder_free_slot))
        },
        highlightedSlot = drag?.takeIf { currentPage }?.let {
            previewSlot(it, gridBounds[page.id] ?: Rect.Zero, layout.columns, layout.rows, page.slots, layout.folders, layout.widgets,
                appsByKey::containsKey)
        },
        isDragging = drag != null,
        reportGridBounds = { gridBounds[page.id] = it },
        gridColumns = layout.columns,
        slotCount = layout.capacity,
        placement = remember(laidSlots, layout.columns, layout.rows, shownFolders, shownWidgets) {
            laidSlots.gridPlacement(layout.columns, layout.rows, shownFolders, shownWidgets)
        },
        dragPlacement = remember(shownSlots, layout.columns, layout.rows, shownFolders, shownWidgets) {
            shownSlots.gridPlacement(layout.columns, layout.rows, shownFolders, shownWidgets)
        },
        atmosphere = atmosphere,
        atmosphereVisible = currentPage && conditions.atmosphereVisible,
        onBackgroundLongPress = if (currentPage && conditions.longPressOpensStudio) openStudio else null,
        onBackgroundTap = { if (currentPage) onDockReveal(false) },
        lockOnDoubleTap = host.lockOnDoubleTap,
        weather = weather.current,
        weatherCity = weather.effectivePlace?.name,
        weatherOffline = weather.unavailable,
        compactHomeClock = widgets.compactClock,
        widgets = shownWidgets,
        gridRows = layout.rows,
        editBoard = editBoard.takeIf { currentPage },
        directWidgetBoard = widgetDrag.board.takeIf {
            (widgetDrag.origin?.let { it == pageIndex } ?: currentPage) && conditions.inFront
        },
        moveEditItem = { source, target ->
            when {
                target == HomeEditTarget.Remove -> when {
                    source is HomeEditTarget.Grid && page.slots.getOrNull(source.slot) in layout.widgets ->
                        removeWidget(pageIndex, source.slot)
                    source is HomeEditTarget.Grid -> layout.clearSlot(pageIndex, source.slot)
                    else -> Unit
                }
                target is HomeEditTarget.Page -> {
                    val cell = widgetDrag.board.incomingCell.takeIf { widgetDrag.edgePage == target.index }
                    if (layout.moveToPage(pageIndex, target.index, source, cell)) {
                        if (widgetDrag.moving) widgetDrag.landedOnPage()
                        goToPage(target.index)
                    } else host.toast(context.getString(R.string.home_page_full))
                }
                source is HomeEditTarget.Grid && target is HomeEditTarget.Grid ->
                    layout.swapSlots(pageIndex, source.slot, target.slot)
                else -> Unit
            }
        },
        folderFocus = folderFocus,
        ungroupFolder = { slot ->
            if (!layout.ungroupFolder(pageIndex, slot)) host.toast(noRoomToUngroup)
        },
        folderResize = FolderResizeActions(
            maxSpan = { slot ->
                val room = maxSpan(slot, layout.columns, layout.capacity)
                val largest = page.slots.getOrNull(slot)?.let(layout.widgets::get)?.let { widgetLimits(it).second } ?: room
                FolderSpan(minOf(room.width, largest.width), minOf(room.height, largest.height))
            },
            minSpan = { slot ->
                page.slots.getOrNull(slot)?.let(layout.widgets::get)?.let { widgetLimits(it).first } ?: FolderSpan.Single
            },
            preview = { slot, span ->
                if (span == null) {
                    resizePreview = null
                    true
                } else {
                    val resized = page.slots.resizeItem(slot, span, layout.columns, layout.rows, layout.folders, layout.widgets)
                    if (resized != null) resizePreview = resized
                    resized != null
                }
            },
            commit = { slot, span ->
                if (!layout.resizeFolder(pageIndex, slot, span)) host.toast(context.getString(R.string.home_folder_no_room))
                resizePreview = null
            },
        ),
        openCalendar = host::openCalendar,
        openEntertainment = openEntertainment,
        openControlCenter = { if (currentPage && conditions.homeScreen) openControlCenter() },
        openClockMode = { if (currentPage && conditions.homeScreen) host.openClockMode() },
        openClock = host::openClock,
        atmospherePreview = weather.atmospherePreview,
        pickAppWidget = pickAppWidget,
        canPickAppWidget = canPickAppWidget,
        widgetActions = { slot, widget, resizable ->
            buildList {
                if (widget.kind == HomeWidgetKind.Summary) {
                    add(LauncherMenuAction(context.getString(R.string.home_action_smart_space)) { openSmartSpace() })
                    if (SummarySection.Weather in widget.sections) add(LauncherMenuAction(context.getString(R.string.home_widget_refresh_weather)) { weather.refresh() })
                    for (section in SummarySection.entries) {
                        val shown = section in widget.sections
                        // The last shown part stays: a Summary with nothing in it would be an empty frame.
                        if (shown && widget.sections.size == 1) continue
                        val name = context.getString(section.label)
                        val title = if (shown) R.string.home_widget_hide_section else R.string.home_widget_show_section
                        add(LauncherMenuAction(context.getString(title, name)) {
                            val sections = if (shown) widget.sections - section else widget.sections + section
                            if (!layout.setSummarySections(pageIndex, slot, sections)) {
                                host.toast(context.getString(R.string.home_widget_no_room_section, name))
                            }
                        })
                    }
                }
                if (resizable) add(LauncherMenuAction(context.getString(R.string.home_widget_resize)) { openStudio() })
                add(LauncherMenuAction(context.getString(R.string.home_widget_remove)) { removeWidget(pageIndex, slot) })
            }
        },
        androidWidget = { id, size -> androidWidget.View(id, size.width, size.height) },
        summaryTrack = media.track,
        summaryMediaSession = media.session.takeUnless { localSelected },
        openSummaryMedia = { if (localSelected || !media.openSource()) openSmartSpace() },
        refreshSummary = { weather.refresh() },
        controlSummaryMedia = { media.sendKey(it) },
        weatherNeedsLocation = weather.effectivePlace == null && !weather.locationAllowed,
        openWeatherFromHome = {
            if (!host.openWeatherApp()) {
                if (weather.effectivePlace == null) {
                    if (!weather.locationAllowed) host.requestAutomaticWeather() else chooseCity()
                } else openWeatherDetails()
            }
        },
        icons = icons,
        launch = host::launch,
        toggleGrid = { layout.toggleApp(it.key) },
        updateDrag = updateDrag,
        finishDrag = finishDrag,
    )
}
