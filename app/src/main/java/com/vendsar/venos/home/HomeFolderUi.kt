package com.vendsar.venos.home

import com.vendsar.venos.appearance.glassEdge
import androidx.compose.foundation.BorderStroke
import android.os.Build
import android.view.WindowManager
import java.util.function.Consumer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.vendsar.venos.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.delay
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.launcher.AppTile
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.launcher.ShortcutDrag
import com.vendsar.venos.launcher.ShortcutDragIcon
import com.vendsar.venos.launcher.dragShortcut

@Composable
internal fun HomeFolderTile(
    folder: HomeFolder,
    apps: List<LauncherApp>,
    icons: LauncherIcons,
    compact: Boolean = false,
    /** The cells a larger folder covers. Null draws the one-cell folder. */
    area: DpSize? = null,
    launch: ((LauncherApp) -> Unit)?,
    edit: (() -> Unit)? = null,
    reportBounds: (Rect) -> Unit = {},
    surfaceModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
    open: () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    Surface(
        modifier = modifier.onGloballyPositioned { reportBounds(it.boundsInRoot()) }
            .combinedClickable(role = Role.Button, onClick = open, onLongClick = edit, onLongClickLabel = stringResource(R.string.ui_folder_edit)),
        color = Color.Transparent,
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            Modifier.padding(horizontal = 3.dp, vertical = if (compact) 2.dp else 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 5.dp),
        ) {
            val shape = RoundedCornerShape(if (area == null) 16.dp else 22.dp)
            val card = area?.let { folderCardSize(it, compact) }
            Box(
                Modifier.size(card ?: DpSize(if (compact) 44.dp else 56.dp, if (compact) 44.dp else 56.dp))
                    .then(surfaceModifier)
                    .background(palette.glass, shape)
                    .glassEdge(shape, BorderStroke(1.dp, palette.accent.copy(alpha = .45f))),
            ) {
                if (card == null) {
                    MiniFolderGrid(apps, icons, if (compact) 15.dp else 19.dp, Modifier.align(Alignment.Center))
                } else {
                    FolderCardIcons(folder, apps, icons, card, compact, launch, edit, open)
                }
            }
            Text(folder.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** The card inside the cells of a larger folder, leaving room for its title. */
internal fun folderCardSize(area: DpSize, compact: Boolean): DpSize = DpSize(
    (area.width - 14.dp).coerceAtLeast(36.dp),
    (area.height - if (compact) 26.dp else 32.dp).coerceAtLeast(36.dp),
)

private val FolderIconGap = 6.dp
private val FolderCardPadding = 9.dp

/** Columns and rows of icons that fit a folder card, and their size. */
internal data class FolderIconGrid(val columns: Int, val rows: Int, val icon: Dp) {
    val slots get() = columns * rows
}

internal fun folderIconGrid(card: DpSize, compact: Boolean): FolderIconGrid {
    val target = if (compact) 38.dp else 46.dp
    val innerWidth = card.width - FolderCardPadding * 2
    val innerHeight = card.height - FolderCardPadding * 2
    val columns = ((innerWidth + FolderIconGap) / (target + FolderIconGap)).toInt().coerceAtLeast(1)
    val rows = ((innerHeight + FolderIconGap) / (target + FolderIconGap)).toInt().coerceAtLeast(1)
    val icon = minOf(
        (innerWidth - FolderIconGap * (columns - 1)) / columns,
        (innerHeight - FolderIconGap * (rows - 1)) / rows,
        if (compact) 48.dp else 56.dp,
    ).coerceAtLeast(12.dp)
    return FolderIconGrid(columns, rows, icon)
}

/** Full icons in a grid that fits the card. Each icon slides to its new place when the card changes size. */
@Composable
private fun BoxScope.FolderCardIcons(
    folder: HomeFolder,
    apps: List<LauncherApp>,
    icons: LauncherIcons,
    card: DpSize,
    compact: Boolean,
    launch: ((LauncherApp) -> Unit)?,
    edit: (() -> Unit)?,
    open: () -> Unit,
) {
    val grid = folderIconGrid(card, compact)
    val openFolderLabel = stringResource(R.string.home_folder_open_named, folder.title)
    val overflow = apps.size > grid.slots
    val shown = if (overflow) grid.slots - 1 else minOf(apps.size, grid.slots)
    val usedWidth = grid.icon * grid.columns + FolderIconGap * (grid.columns - 1)
    val usedHeight = grid.icon * grid.rows + FolderIconGap * (grid.rows - 1)
    val left = (card.width - usedWidth) / 2
    val top = (card.height - usedHeight) / 2
    val motion = tween<Dp>(220, easing = FastOutSlowInEasing)
    fun place(index: Int) = DpOffset(
        left + (grid.icon + FolderIconGap) * (index % grid.columns),
        top + (grid.icon + FolderIconGap) * (index / grid.columns),
    )
    apps.take(shown).forEachIndexed { index, app ->
        key(app.key) {
            val target = place(index)
            val x by animateDpAsState(target.x, motion, label = "Ikon folder x")
            val y by animateDpAsState(target.y, motion, label = "Ikon folder y")
            val size by animateDpAsState(grid.icon, motion, label = "Ikon folder")
            Box(
                Modifier.offset { IntOffset(x.roundToPx(), y.roundToPx()) }.size(size).then(if (launch != null) {
                    Modifier.combinedClickable(
                        role = Role.Button, onClick = { launch(app) }, onLongClick = edit, onLongClickLabel = stringResource(R.string.ui_folder_edit),
                    ).semantics { contentDescription = app.displayName }
                } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                SmallFolderIcon(app, icons, size)
            }
        }
    }
    if (overflow) {
        val target = place(shown)
        val x by animateDpAsState(target.x, motion, label = "Sisa folder x")
        val y by animateDpAsState(target.y, motion, label = "Sisa folder y")
        Box(
            Modifier.offset { IntOffset(x.roundToPx(), y.roundToPx()) }.size(grid.icon).combinedClickable(
                role = Role.Button, onClick = open, onLongClick = edit, onLongClickLabel = stringResource(R.string.ui_folder_edit),
            ).semantics { contentDescription = openFolderLabel },
            contentAlignment = Alignment.Center,
        ) {
            MiniFolderGrid(apps.drop(shown), icons, (grid.icon / 3).coerceAtLeast(4.dp))
        }
    }
}

/** Up to four small icons in a 2×2 grid, for one-cell folders and the overflow slot of larger ones. */
@Composable
private fun MiniFolderGrid(apps: List<LauncherApp>, icons: LauncherIcons, size: Dp, modifier: Modifier = Modifier) {
    val palette = LocalLauncherPalette.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(2) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(2) { column ->
                    val app = apps.getOrNull(row * 2 + column)
                    if (app != null) SmallFolderIcon(app, icons, size)
                    else Box(Modifier.size(size).background(palette.accent.copy(alpha = .18f), RoundedCornerShape(3.dp)))
                }
            }
        }
    }
}

@Composable
private fun SmallFolderIcon(app: LauncherApp, icons: LauncherIcons, size: androidx.compose.ui.unit.Dp = 19.dp) {
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    var bitmap by remember(app, icons, pixels) { mutableStateOf(icons.cached(app, pixels)) }
    LaunchedEffect(app, icons, pixels) {
        if (bitmap == null) bitmap = icons.load(app, pixels)
    }
    bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(size)) }
}

@Composable
internal fun HomeFolderDialog(
    folder: HomeFolder,
    apps: List<LauncherApp>,
    icons: LauncherIcons,
    close: () -> Unit,
    launch: (LauncherApp) -> Unit,
    rename: (String) -> Unit,
    anchor: Rect?,
    moveOut: (LauncherApp) -> Unit,
    reorder: (List<String>) -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val manageIconLabel = stringResource(R.string.home_folder_manage_icon)
    var title by rememberSaveable(folder.title) { mutableStateOf(folder.title) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var selectedApp by remember { mutableStateOf<LauncherApp?>(null) }
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    val dismiss = { visibility.targetState = false }
    LaunchedEffect(visibility.isIdle, visibility.currentState, visibility.targetState) {
        if (visibility.isIdle && !visibility.targetState) close()
    }
    val shape = RoundedCornerShape(26.dp)
    val grid = rememberLazyGridState()
    var bounds by remember { mutableStateOf(Rect.Zero) }
    var panelBounds by remember { mutableStateOf(Rect.Zero) }
    var dragged by remember { mutableStateOf<ShortcutDrag?>(null) }
    var preview by remember { mutableStateOf<List<LauncherApp>?>(null) }
    val edge = with(LocalDensity.current) { 25.dp.toPx() }

    fun previewOrder(drag: ShortcutDrag) {
        if (bounds.width <= 0f || bounds.height <= 0f) return
        val x = drag.position.x - bounds.left
        val y = drag.position.y - bounds.top
        if (x !in 0f..bounds.width) return
        val target = grid.layoutInfo.visibleItemsInfo.minByOrNull { cell ->
            val dx = x - (cell.offset.x + cell.size.width / 2f)
            val dy = y - (cell.offset.y + cell.size.height / 2f)
            dx * dx + dy * dy
        }?.index ?: return
        val original = apps.indexOfFirst { it.key == drag.app.key }
        if (original !in apps.indices || target !in apps.indices) return
        val order = apps.toMutableList()
        order.add(target, order.removeAt(original))
        preview = order
    }

    LaunchedEffect(dragged?.app?.key) {
        while (true) {
            val drag = dragged ?: break
            val localY = drag.position.y - bounds.top
            val scroll = when {
                localY < edge && grid.canScrollBackward -> -edge / 4
                localY > bounds.height - edge && grid.canScrollForward -> edge / 4
                else -> 0f
            }
            if (scroll != 0f) {
                grid.scrollBy(scroll)
                previewOrder(drag)
            }
            delay(16)
        }
    }

    val config = LocalConfiguration.current
    val center = with(LocalDensity.current) { Offset(config.screenWidthDp.dp.toPx() / 2, config.screenHeightDp.dp.toPx() / 2) }
    val from = anchor?.center?.minus(center) ?: Offset.Zero

    Dialog(
        onDismissRequest = { if (editing) editing = false else dismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        FolderBackdrop()
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn(tween(180)) + scaleIn(tween(245), initialScale = .24f) +
                slideInHorizontally(tween(245)) { from.x.toInt() } +
                slideInVertically(tween(245)) { from.y.toInt() },
            exit = fadeOut(tween(145)) + scaleOut(tween(205), targetScale = .24f) +
                slideOutHorizontally(tween(205)) { from.x.toInt() } +
                slideOutVertically(tween(205)) { from.y.toInt() },
            label = "Folder Home",
        ) {
            Surface(
                modifier = Modifier.padding(horizontal = 26.dp).widthIn(max = 390.dp).fillMaxWidth()
                    .onGloballyPositioned { panelBounds = it.boundsInRoot() }
                    .border(1.dp, palette.accent.copy(alpha = .27f), shape),
                shape = shape,
                color = palette.panel.copy(alpha = .96f),
                contentColor = Color.White,
            ) {
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (editing) {
                            OutlinedTextField(
                                title, { title = it.take(32) }, label = { Text(stringResource(R.string.ui_folder_name)) },
                                singleLine = true, modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                rename(title.trim())
                                editing = false
                            }, enabled = title.isNotBlank()) { Text(stringResource(R.string.ui_folder_save)) }
                        } else {
                            Text(
                                folder.title,
                                Modifier.weight(1f).clickable {
                                    title = folder.title
                                    editing = true
                                }.padding(start = 6.dp),
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            TextButton(onClick = {
                                title = folder.title
                                editing = true
                            }) { Text(stringResource(R.string.ui_folder_rename)) }
                        }
                    }
                    Box(Modifier.fillMaxWidth().onGloballyPositioned { bounds = it.boundsInRoot() }) {
                        LazyVerticalGrid(
                            state = grid,
                            columns = GridCells.Adaptive(78.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            items(preview ?: apps, key = LauncherApp::key) { app ->
                                Box(Modifier.animateItem()) {
                                    val openApp = { dismiss(); launch(app) }
                                    val options = { selectedApp = app }
                                    AppTile(
                                        app, icons,
                                        Modifier.fillMaxWidth()
                                            .alpha(if (dragged?.app?.key == app.key) .26f else 1f)
                                            .dragShortcut(
                                                app,
                                                update = { gesture ->
                                                    dragged = gesture
                                                    if (gesture == null) preview = null else previewOrder(gesture)
                                                },
                                                finish = { gesture ->
                                                    if (bounds.contains(gesture.position)) {
                                                        preview?.map(LauncherApp::key)?.let(reorder)
                                                    } else if (!panelBounds.contains(gesture.position)) {
                                                        moveOut(app)
                                                    }
                                                },
                                                options = options,
                                                tap = openApp,
                                            )
                                            .semantics {
                                                onClick { openApp(); true }
                                                onLongClick(manageIconLabel) { options(); true }
                                            },
                                        launch = openApp,
                                        framed = true,
                                        handleClick = false,
                                    )
                                    DropdownMenu(
                                        expanded = selectedApp == app,
                                        onDismissRequest = { selectedApp = null },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.ui_folder_move_out)) },
                                            onClick = { selectedApp = null; moveOut(app) },
                                        )
                                    }
                                }
                            }
                        }
                        dragged?.let { drag ->
                            if (bounds.width > 0f) {
                                ShortcutDragIcon(drag.copy(position = drag.position - Offset(bounds.left, bounds.top)), icons)
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun FolderBackdrop() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    DisposableEffect(window) {
        val manager = window.context.getSystemService(WindowManager::class.java)
        val listener = Consumer<Boolean> { enabled ->
            window.attributes = window.attributes.apply { blurBehindRadius = if (enabled) 36 else 0 }
            window.setDimAmount(if (enabled) .26f else .54f)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND or WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        listener.accept(manager.isCrossWindowBlurEnabled)
        manager.addCrossWindowBlurEnabledListener(listener)
        onDispose { manager.removeCrossWindowBlurEnabledListener(listener) }
    }
}

@Composable
internal fun EditHomeFolder(
    folder: HomeFolder,
    apps: List<LauncherApp>,
    icons: LauncherIcons,
    close: () -> Unit,
    save: (HomeFolder) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(folder.title) }
    val preview = folder.copy(title = title.ifBlank { folder.title })
    androidx.compose.material3.AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.ui_folder_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                OutlinedTextField(title, { title = it.take(32) }, label = { Text(stringResource(R.string.ui_folder_name)) }, singleLine = true)
                HomeFolderTile(preview.copy(span = FolderSpan.Single), apps, icons, launch = null, open = {})
            }
        },
        confirmButton = { TextButton(onClick = { save(preview.copy(title = title.trim())); close() },
            enabled = title.isNotBlank()) { Text(stringResource(R.string.ui_folder_save)) } },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.ent_cancel)) } },
    )
}
