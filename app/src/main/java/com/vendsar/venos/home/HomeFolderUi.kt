package com.vendsar.venos.home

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
    spanSize: androidx.compose.ui.unit.Dp? = null,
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
            .combinedClickable(role = Role.Button, onClick = open, onLongClick = edit, onLongClickLabel = "Edit folder"),
        color = Color.Transparent,
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            Modifier.padding(horizontal = 3.dp, vertical = if (compact) 2.dp else 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 5.dp),
        ) {
            val shape = RoundedCornerShape(16.dp)
            val large = folder.expanded || folder.xxl
            val columns = if (folder.xxl) 3 else 2
            val iconSize = if (spanSize != null) {
                ((spanSize - 16.dp - 3.dp * (columns - 1)) / columns).coerceAtLeast(10.dp)
            } else if (folder.xxl) {
                if (compact) 14.dp else 18.dp
            } else if (large) {
                if (compact) 20.dp else 24.dp
            } else if (compact) 15.dp else 19.dp
            Column(
                Modifier.animateContentSize()
                    .size(spanSize ?: if (large) { if (compact) 52.dp else 66.dp } else { if (compact) 44.dp else 56.dp })
                    .then(surfaceModifier)
                    .background(palette.glass, shape)
                    .border(1.dp, palette.accent.copy(alpha = .45f), shape)
                    .padding(if (compact) 4.dp else 6.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                repeat(columns) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(columns) { column ->
                            val index = row * columns + column
                            val app = apps.getOrNull(index)
                            if (large && index == columns * columns - 1) {
                                Box(
                                    Modifier.size(iconSize).combinedClickable(
                                        role = Role.Button, onClick = open, onLongClick = edit, onLongClickLabel = "Edit folder",
                                    )
                                        .semantics { contentDescription = "Buka folder ${folder.title}" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        repeat(2) { miniRow ->
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                repeat(2) { miniColumn ->
                                                    val mini = apps.getOrNull(index + miniRow * 2 + miniColumn)
                                                    val miniSize = (iconSize / 3).coerceAtLeast(4.dp)
                                                    if (mini != null) SmallFolderIcon(mini, icons, miniSize)
                                                    else Box(Modifier.size(miniSize).background(palette.accent.copy(alpha = .30f), RoundedCornerShape(2.dp)))
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Box(
                                    Modifier.size(iconSize).then(if (large && app != null && launch != null) {
                                        Modifier.combinedClickable(
                                            role = Role.Button, onClick = { launch(app) }, onLongClick = edit, onLongClickLabel = "Edit folder",
                                        ).semantics { contentDescription = app.displayName }
                                    } else Modifier),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (app != null) SmallFolderIcon(app, icons, iconSize)
                                }
                            }
                        }
                    }
                }
            }
            Text(folder.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium)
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
                                                onLongClick("Kelola ikon") { options(); true }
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
    var size by rememberSaveable { mutableStateOf(if (folder.xxl) 2 else if (folder.expanded) 1 else 0) }
    val preview = folder.copy(title = title.ifBlank { folder.title }, expanded = size == 1, xxl = size == 2)
    androidx.compose.material3.AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.ui_folder_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                OutlinedTextField(title, { title = it.take(32) }, label = { Text(stringResource(R.string.ui_folder_name)) }, singleLine = true)
                HomeFolderTile(preview, apps, icons, launch = null, open = {})
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("Ringkas", "Besar", "XXL").forEachIndexed { index, label ->
                        androidx.compose.material3.FilterChip(
                            selected = size == index, onClick = { size = index }, label = { Text(label) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { save(preview.copy(title = title.trim())); close() },
            enabled = title.isNotBlank()) { Text(stringResource(R.string.ui_folder_save)) } },
        dismissButton = { TextButton(onClick = close) { Text("Batal") } },
    )
}
