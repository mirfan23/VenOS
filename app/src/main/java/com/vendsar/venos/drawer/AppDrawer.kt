package com.vendsar.venos.drawer

import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import android.content.pm.ApplicationInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.GlassStyle
import com.vendsar.venos.appearance.card
import com.vendsar.venos.appearance.glassEdge
import com.vendsar.venos.home.HomeFolder
import com.vendsar.venos.home.HomeFolderTile
import com.vendsar.venos.launcher.AppTile
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherContextMenu
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.launcher.LauncherMenuAction
import com.vendsar.venos.launcher.ShortcutDrag
import com.vendsar.venos.launcher.dragShortcut

internal enum class DrawerFilter(@param:StringRes val label: Int) {
    All(R.string.ui_drawer_all), Favorites(R.string.ui_drawer_favorites), Work(R.string.drawer_filter_work),
    Games(R.string.drawer_filter_games), Finance(R.string.drawer_filter_finance),
}

internal fun matchesDrawerCategory(filter: DrawerFilter, packageName: String, category: Int): Boolean {
    fun matchesFamily(prefix: String) = packageName == prefix || packageName.startsWith("$prefix.")
    return when (filter) {
        DrawerFilter.Work -> packageName == "com.example.auto_finance" ||
            matchesFamily("com.kiselindonesia") || matchesFamily("com.rakit")
        DrawerFilter.Games -> category == ApplicationInfo.CATEGORY_GAME
        DrawerFilter.Finance -> packageName.split('.').any {
            it in setOf("finance", "bank", "banking", "wallet", "payment", "fintech", "securities")
        } || listOf(
            "com.bca", "com.bri", "id.dana", "ovo.id", "id.co.bni", "id.co.mandiri", "id.bmri",
            "com.gojek.gopay", "com.gopay", "com.shopee.shopeepay", "com.shopeepay", "com.jago", "com.bibit",
            "com.pluang", "com.stockbit", "com.flip",
        ).any(::matchesFamily)
        else -> true
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppDrawer(
    apps: List<LauncherApp>,
    appsLoaded: Boolean,
    dock: List<LauncherApp>,
    icons: LauncherIcons,
    close: () -> Unit,
    onCloseProgress: (Float?) -> Unit,
    onRelease: (Float, Float) -> Unit,
    onEdgeCloseProgress: (Float?) -> Unit,
    opacity: Float,
    shortUpCloses: Boolean,
    launch: (LauncherApp) -> Unit,
    toggleFavorite: (LauncherApp) -> Unit,
    grid: List<LauncherApp>,
    gridFull: Boolean,
    toggleGrid: (LauncherApp) -> Unit,
    dragging: Boolean,
    updateDrag: (ShortcutDrag?) -> Unit,
    finishDrag: (ShortcutDrag) -> Unit,
    groupAllApps: Boolean = false,
    setGroupAllApps: (Boolean) -> Unit = {},
    folderSettings: DrawerFolders = DrawerFolders(),
    updateFolders: (DrawerFolders) -> Unit = {},
    pickAppWidget: (LauncherApp) -> Unit = {},
    canPickAppWidget: (LauncherApp) -> Boolean = { false },
//    openEntertainment: () -> Unit = {},
) {
    val palette = LocalLauncherPalette.current
    var drawerHeight by remember { mutableIntStateOf(1) }
    val reportPull: (Float?) -> Unit = { distance ->
        onCloseProgress(distance?.let { (it / drawerHeight.coerceAtLeast(1)).coerceIn(0f, 1f) })
    }
    val releasePull: (Float, Float) -> Unit = { distance, velocity ->
        onRelease(1f - (distance / drawerHeight.coerceAtLeast(1)).coerceIn(0f, 1f), velocity)
    }
    var query by rememberSaveable { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<LauncherApp?>(null) }
    val pager = rememberPagerState { DrawerFilter.entries.size }
    var openGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var drawerSettings by rememberSaveable { mutableStateOf(false) }
    var folderToManage by rememberSaveable { mutableStateOf<String?>(null) }
    val drawerContext = LocalContext.current
    val folderNames = remember(folderSettings, LocalConfiguration.current) { folderSettings.names(drawerContext) }
    val activeGroup = openGroup.takeIf { groupAllApps && pager.currentPage == 0 && query.isBlank() }
    val filterScope = rememberCoroutineScope()
    var filterTask by remember { mutableStateOf<Job?>(null) }
    val gridStates = DrawerFilter.entries.map { option -> key(option) { rememberLazyGridState() } }
    val favorites = remember(grid, dock) { (grid + dock).toSet() }
    val search = query.trim()
    var appliedSearch by remember { mutableStateOf(search) }
    LaunchedEffect(search) {
        if (appliedSearch == search) return@LaunchedEffect
        appliedSearch = search
        val activeIndex = pager.currentPage
        gridStates.forEachIndexed { index, state ->
            if (index != activeIndex) state.requestScrollToItem(0)
        }
        gridStates[activeIndex].scrollToItem(0)
    }
    fun showGroup(group: String?) {
        openGroup = group
        gridStates[0].requestScrollToItem(0)
    }
    BackHandler(enabled = activeGroup != null) { showGroup(null) }
    Surface(
        modifier = Modifier.fillMaxSize().onSizeChanged { drawerHeight = it.height }.drawerEdgeSwipe(
            close, onEdgeProgress = onEdgeCloseProgress, releaseDistance = 32.dp,
        )
            .alpha(if (dragging) 0f else 1f)
            .then(if (dragging) Modifier.semantics { hideFromAccessibility() } else Modifier),
        color = palette.panel.copy(alpha = opacity),
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        val chromeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        val ime = WindowInsets.ime
        val imeTarget = WindowInsets.imeAnimationTarget
        val density = LocalDensity.current
        var searchHeight by remember { mutableIntStateOf(0) }
        Box(Modifier.fillMaxSize().windowInsetsPadding(chromeInsets)) {
            // Lay out results for the destination once; move the footer with the animated IME.
            Column(Modifier.fillMaxSize().windowInsetsPadding(imeTarget)) {
                Column(
                    Modifier.fillMaxWidth().drawerSurfaceDrag(close, reportPull, releasePull) { shortUpCloses && !gridStates[pager.currentPage].canScrollBackward }
                        .padding(horizontal = 16.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (activeGroup == null) {
                            Text(
                                stringResource(R.string.ui_drawer_all_apps),
                                modifier = Modifier.weight(1f).padding(start = 4.dp, top = 12.dp, bottom = 3.dp),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        } else {
                            TextButton(onClick = { showGroup(null) }, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.drawer_folder_back, folderNames[activeGroup].orEmpty()))
                            }
                        }
//                        IconButton(onClick = openEntertainment) {
//                            Icon(painterResource(R.drawable.entertainment_badge), contentDescription = stringResource(R.string.ent_open),
//                                modifier = Modifier.size(26.dp), tint = palette.accent)
//                        }
                        IconButton(onClick = {
                            folderToManage = activeGroup
                            drawerSettings = true
                        }) {
                            Icon(
                                painterResource(R.drawable.drawer_gear),
                                contentDescription = stringResource(R.string.ui_drawer_settings),
                                tint = palette.accent,
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth().selectableGroup()) {
                        DrawerFilter.entries.forEachIndexed { index, option ->
                            val active = pager.currentPage == index
                            Box(
                                Modifier.weight(1f).height(44.dp)
                                    .selectable(active, role = Role.Tab, onClick = {
                                        filterTask?.cancel()
                                        filterTask = filterScope.launch { pager.animateScrollToPage(index) }
                                    }),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    stringResource(option.label),
                                    color = if (active) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (active) Box(
                                    Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp)
                                        .fillMaxWidth().height(2.dp).background(palette.accent, RoundedCornerShape(2.dp)),
                                )
                            }
                        }
                    }
                }
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp).testTag("drawer-filters"),
                    verticalAlignment = Alignment.Top,
                ) { index ->
                    val filter = DrawerFilter.entries[index]
                    val gridState = gridStates[index]
                    val categoryApps = remember(apps, filter, favorites) {
                        when (filter) {
                            DrawerFilter.All -> apps
                            DrawerFilter.Favorites -> apps.filter { it in favorites }
                            else -> apps.filter { matchesDrawerCategory(filter, it.component.packageName, it.category) }
                        }
                    }
                    val filtered = remember(categoryApps, search) {
                        if (search.isEmpty()) categoryApps else categoryApps.filter { app ->
                            app.displayName.contains(search, ignoreCase = true) ||
                                app.component.packageName.contains(search, ignoreCase = true)
                        }
                    }
                    val organized = groupAllApps && filter == DrawerFilter.All && query.isBlank()
                    val grouped = remember(filtered, organized, folderSettings) {
                        if (organized) filtered.groupBy(folderSettings::groupOf)
                        else emptyMap()
                    }
                    val folders = if (organized && openGroup == null) {
                        folderNames.keys.mapNotNull { group ->
                            val members = grouped[group].orEmpty()
                            if (members.size >= 2 || group in folderSettings.titles || group in folderSettings.assignments.values) {
                                group to members
                            } else null
                        }
                    } else emptyList()
                    val listed = when {
                        !organized -> filtered
                        openGroup != null -> grouped[openGroup].orEmpty()
                        else -> filtered.filter { app -> folders.none { (_, members) -> app in members } }
                    }
                    val sectionStarts = remember(listed, folders) {
                        buildMap {
                            if (folders.isEmpty()) listed.forEachIndexed { index, app ->
                                putIfAbsent(drawerInitial(app.displayName), index)
                            }
                        }
                    }
                    var activeLetter by remember { mutableStateOf<Char?>(null) }
                    val indexScope = rememberCoroutineScope()
                    var scrollTask by remember { mutableStateOf<Job?>(null) }
                    Box(Modifier.fillMaxSize().then(
                        if (index == pager.settledPage) Modifier
                        else Modifier.clearAndSetSemantics { hideFromAccessibility() },
                    )) {
                        if (listed.isEmpty() && folders.isEmpty()) {
                            Text(
                                when {
                                    !appsLoaded -> stringResource(R.string.drawer_loading)
                                    query.isBlank() && filter != DrawerFilter.All -> stringResource(R.string.drawer_empty_category)
                                    query.isBlank() -> stringResource(R.string.drawer_empty)
                                    else -> stringResource(R.string.drawer_no_match)
                                },
                                modifier = Modifier.fillMaxSize().drawerSurfaceDrag(close, reportPull, releasePull) { shortUpCloses }
                                    .padding(20.dp),
                            )
                        } else {
                            Box(Modifier.fillMaxSize().padding(end = 6.dp)) {
                                LazyVerticalGrid(
                                    state = gridState,
                                    modifier = Modifier.fillMaxSize().padding(end = if (sectionStarts.isEmpty()) 0.dp else 30.dp).testTag("drawer-grid").drawerGridDrag(close, reportPull, releasePull, shortUpCloses) {
                                        !gridState.canScrollBackward
                                    },
                                    columns = GridCells.Adaptive(86.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(folders, key = { (group) -> "group:$group" }) { (group, members) ->
                                        Box(Modifier.fillMaxWidth().animateItem(), contentAlignment = Alignment.Center) {
                                            HomeFolderTile(HomeFolder(folderNames[group].orEmpty(), emptyList()), members, icons,
                                                launch = null, edit = {
                                                    folderToManage = group
                                                    drawerSettings = true
                                                }, open = { showGroup(group) })
                                        }
                                    }
                                    items(listed, key = { it.key }) { app ->
                                        val itemMotion = if (search.isEmpty() && !searchFocused) Modifier.animateItem()
                                            else Modifier.animateItem(placementSpec = null)
                                        Box(itemMotion) {
                                            val options = { selected = app }
                                            val optionsLabel = stringResource(R.string.drawer_app_options)
                                            AppTile(
                                                app, icons, Modifier.fillMaxWidth()
                                                    .dragShortcut(app, updateDrag, finishDrag, options) { launch(app) }
                                                    .semantics {
                                                        onClick { launch(app); true }
                                                        onLongClick(optionsLabel) { options(); true }
                                                    },
                                                launch = { launch(app) },
                                                framed = false,
                                                handleClick = false,
                                            )
                                            LauncherContextMenu(
                                                selected == app, { selected = null },
                                                buildList {
                                                    if (canPickAppWidget(app)) add(LauncherMenuAction(stringResource(R.string.home_pick_widget), R.drawable.launcher_menu_widgets) { pickAppWidget(app) })
                                                    if (app in grid || !gridFull) add(LauncherMenuAction(
                                                        stringResource(if (app in grid) R.string.home_remove_from_home else R.string.drawer_add_to_home),
                                                        if (app in grid) R.drawable.launcher_menu_remove_home else R.drawable.launcher_menu_add_home,
                                                    ) { toggleGrid(app) })
                                                    if (app in dock || dock.size < 4) add(LauncherMenuAction(
                                                        stringResource(if (app in dock) R.string.home_remove_from_dock else R.string.drawer_add_to_dock),
                                                    ) { toggleFavorite(app) })
                                                },
                                                app,
                                                showUninstall = true,
                                            )
                                        }
                                    }
                                }
                                if (sectionStarts.isNotEmpty()) DrawerIndexRail(
                                    selected = activeLetter,
                                    visibleSection = listed.getOrNull(gridState.firstVisibleItemIndex)?.displayName?.let(::drawerInitial),
                                    available = sectionStarts.keys,
                                    onSelect = { letter ->
                                        if (activeLetter != letter) {
                                            activeLetter = letter
                                            closestDrawerIndex(letter, sectionStarts)?.let { index ->
                                                scrollTask?.cancel()
                                                scrollTask = indexScope.launch { gridState.scrollToItem(index) }
                                            }
                                        }
                                    },
                                    onRelease = { activeLetter = null },
                                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp, bottom = 22.dp),
                                )
                                activeLetter?.let { DrawerIndexPreview(it) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(if (searchHeight > 0) with(density) { searchHeight.toDp() } else 76.dp))
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .offset {
                        val lift = (ime.getBottom(this) - chromeInsets.getBottom(this)).coerceAtLeast(0)
                        IntOffset(0, -lift)
                    }
                    .onSizeChanged { searchHeight = it.height }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                val searchShape = RoundedCornerShape(16.dp)
                val searchAppsDescription = stringResource(R.string.ent_search_apps)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().testTag("drawer-search")
                        .onFocusChanged { searchFocused = it.isFocused }
                        .semantics { contentDescription = searchAppsDescription },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    decorationBox = { field ->
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .background(if (palette.style == GlassStyle.Default) palette.glass else palette.card, searchShape)
                                .glassEdge(searchShape, BorderStroke(1.dp, palette.accent.copy(alpha = .20f)))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (query.isEmpty()) {
                                Text(stringResource(R.string.ent_search_apps), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            field()
                        }
                    },
                )
            }
        }
    }
    if (drawerSettings) {
        DrawerFolderEditor(
            folderSettings, apps, folderToManage, icons, updateFolders,
            close = { drawerSettings = false },
            grouped = groupAllApps,
            setGrouped = { grouped ->
                if (groupAllApps != grouped) {
                    showGroup(null)
                    setGroupAllApps(grouped)
                }
            },
        )
    }

}

private val DrawerShortUpMin = 12.dp
private val DrawerShortUpLimit = 56.dp

@Composable
private fun Modifier.drawerSurfaceDrag(
    close: () -> Unit,
    onPull: (Float?) -> Unit,
    onRelease: (Float, Float) -> Unit,
    shortUpAllowed: () -> Boolean,
): Modifier {
    val currentClose by rememberUpdatedState(close)
    val progress by rememberUpdatedState(onPull)
    val release by rememberUpdatedState(onRelease)
    val allowShortUp by rememberUpdatedState(shortUpAllowed)
    val shortUpMin = with(LocalDensity.current) { DrawerShortUpMin.toPx() }
    val shortUpLimit = with(LocalDensity.current) { DrawerShortUpLimit.toPx() }
    return pointerInput(shortUpMin, shortUpLimit) {
        trackSurfaceDrag(
            verticalOnly = true,
            onMove = { distance ->
                val shortUp = allowShortUp() && distance.y in -shortUpLimit..-shortUpMin
                progress(if (shortUp) -distance.y else distance.y.coerceAtLeast(0f))
            },
            onRelease = { distance, velocity ->
                if (allowShortUp() && distance.y in -shortUpLimit..-shortUpMin) {
                    currentClose()
                    progress(null)
                } else release(distance.y.coerceAtLeast(0f), velocity.y)
            },
            onCancel = { progress(null) },
        )
    }
}

@Composable
private fun Modifier.drawerGridDrag(
    close: () -> Unit,
    onPull: (Float?) -> Unit,
    onRelease: (Float, Float) -> Unit,
    shortUpCloses: Boolean,
    isAtTop: () -> Boolean,
): Modifier {
    val shortUpMin = with(LocalDensity.current) { DrawerShortUpMin.toPx() }
    val shortUpLimit = with(LocalDensity.current) { DrawerShortUpLimit.toPx() }
    val currentIsAtTop by rememberUpdatedState(isAtTop)
    val currentClose by rememberUpdatedState(close)
    val progress by rememberUpdatedState(onPull)
    val release by rememberUpdatedState(onRelease)
    val connection = remember {
        object : NestedScrollConnection {
            private var pull = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val consumed = when {
                    available.y > 0f && (pull > 0f || currentIsAtTop()) -> available.y
                    available.y < 0f && pull > 0f -> maxOf(available.y, -pull)
                    else -> return Offset.Zero
                }
                pull += consumed
                progress(pull.takeIf { it > 0f })
                return Offset(0f, consumed)
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                pull += available.y
                progress(pull)
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pull <= 0f) return Velocity.Zero
                val distance = pull
                pull = 0f
                release(distance, available.y)
                return Velocity(0f, available.y)
            }
        }
    }
    return nestedScroll(connection).then(
        if (shortUpCloses) Modifier.pointerInput(shortUpMin, shortUpLimit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!currentIsAtTop()) return@awaitEachGesture
                do {
                    val finger = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull()
                        ?: break
                    val travel = finger.position - down.position
                    if (travel.y < -shortUpLimit || travel.y > shortUpMin) break
                    if (finger.changedToUpIgnoreConsumed() && travel.y <= -shortUpMin &&
                        -travel.y >= kotlin.math.abs(travel.x) * 1.2f
                    ) {
                        finger.consume()
                        currentClose()
                        break
                    }
                } while (finger.pressed)
            }
        } else Modifier,
    )
}

private data class EdgeSwipeIndicator(
    val fingerY: Float,
    val side: Int,
    val progress: Float,
)

@Composable
internal fun Modifier.drawerEdgeSwipe(
    close: () -> Unit,
    allowInnerLeftSwipe: Boolean = false,
    onInnerLeftProgress: (Float?) -> Unit = {},
    onEdgeProgress: (Float?) -> Unit = {},
    allowInnerRightSwipe: Boolean = false,
    onHorizontalCloseProgress: (Float?) -> Unit = {},
    releaseDistance: androidx.compose.ui.unit.Dp = 52.dp,
): Modifier {
    val accent = LocalLauncherPalette.current.accent
    val edge = with(LocalDensity.current) { 52.dp.toPx() }
    val closeThreshold = with(LocalDensity.current) { releaseDistance.toPx() }
    val currentClose by rememberUpdatedState(close)
    val currentProgress by rememberUpdatedState(onInnerLeftProgress)
    val edgeProgress by rememberUpdatedState(onEdgeProgress)
    val horizontalCloseProgress by rememberUpdatedState(onHorizontalCloseProgress)
    var indicator by remember { mutableStateOf<EdgeSwipeIndicator?>(null) }

    return drawWithContent {
        drawContent()
        indicator?.let { swipe ->
            val side = swipe.side.toFloat()
            val origin = if (side > 0) 0f else size.width
            val height = 66.dp.toPx().coerceAtMost(size.height / 2)
            val y = swipe.fingerY.coerceIn(height, size.height - height)
            val width = (8 + 18 * swipe.progress).dp.toPx()
            val bubble = Path().apply {
                moveTo(origin, y - height)
                cubicTo(origin, y - height * .47f, origin + side * width, y - height * .32f,
                    origin + side * width, y)
                cubicTo(origin + side * width, y + height * .32f, origin, y + height * .47f,
                    origin, y + height)
                close()
            }
            val ink = if (swipe.progress >= 1f) Color.White else accent
            drawPath(bubble, Color(0xF2252831))
            val center = origin + side * width * .53f
            val tip = Offset(center - 2.dp.toPx(), y)
            val tail = center + 2.dp.toPx()
            drawLine(ink, Offset(tail, y - 4.dp.toPx()), tip, 1.8.dp.toPx(), StrokeCap.Round)
            drawLine(ink, tip, Offset(tail, y + 4.dp.toPx()), 1.8.dp.toPx(), StrokeCap.Round)
        }
    }.pointerInput(edge, closeThreshold, allowInnerLeftSwipe, allowInnerRightSwipe) {
        var side = 0
        var atEdge = false
        var distance = 0f
        detectHorizontalDragGestures(
            onDragStart = { start ->
                atEdge = start.x <= edge || start.x >= size.width - edge
                side = when {
                    start.x <= edge -> 1
                    start.x >= size.width - edge || allowInnerLeftSwipe -> -1
                    allowInnerRightSwipe -> 1
                    else -> 0
                }
                distance = 0f
            },
            onHorizontalDrag = { change, delta ->
                if (side != 0) {
                    change.consume()
                    distance += delta
                    if (allowInnerLeftSwipe && side < 0) {
                        currentProgress((-distance / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                    }
                    val fraction = distance / size.width.coerceAtLeast(1)
                    horizontalCloseProgress(fraction)
                    if (atEdge) edgeProgress(fraction)
                    if (atEdge) indicator = EdgeSwipeIndicator(
                        fingerY = change.position.y,
                        side = side,
                        progress = (distance * side / closeThreshold).coerceIn(0f, 1f),
                    )
                }
            },
            onDragCancel = {
                indicator = null
                currentProgress(null)
                edgeProgress(null)
                horizontalCloseProgress(null)
            },
            onDragEnd = {
                indicator = null
                if (distance * side >= closeThreshold) currentClose()
                currentProgress(null)
                edgeProgress(null)
                horizontalCloseProgress(null)
            },
        )
    }
}
