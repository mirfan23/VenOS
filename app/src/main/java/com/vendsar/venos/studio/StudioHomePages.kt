package com.vendsar.venos.studio

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.vendsar.venos.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.dp
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.glassBorder
import com.vendsar.venos.appearance.floatingSheet
import com.vendsar.venos.home.EmptyHomeSlot
import com.vendsar.venos.home.HomeEditBoard
import com.vendsar.venos.home.HomeEditTarget
import com.vendsar.venos.home.HomeFolder
import com.vendsar.venos.home.HomePage
import com.vendsar.venos.home.MaxHomePages
import com.vendsar.venos.home.gridPlacement
import com.vendsar.venos.home.HomeWidget
import com.vendsar.venos.home.isHomeWidgetKey
import com.vendsar.venos.home.itemSpan
import com.vendsar.venos.home.homeEditTarget
import com.vendsar.venos.home.FolderSpan
import com.vendsar.venos.home.primaryPageId
import com.vendsar.venos.home.spanCells

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioHomePages(
    pages: List<HomePage>,
    selected: Int,
    columns: Int,
    rows: Int,
    folders: Map<String, HomeFolder> = emptyMap(),
    widgets: Map<String, HomeWidget> = emptyMap(),
    board: HomeEditBoard?,
    choose: (Int) -> Unit,
    add: () -> Unit,
    reorder: (Int) -> Unit,
    remove: (String) -> Unit,
    compact: Boolean = false,
    primaryPageId: String = pages.first().id,
    makePrimary: (String) -> Unit = {},
) {
    val palette = LocalLauncherPalette.current
    var pendingRemoval by remember { mutableStateOf<String?>(null) }
    val removing = pages.firstOrNull { it.id == pendingRemoval }
    removing?.let { page ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text(stringResource(R.string.studio_page_remove_title, pages.indexOf(page) + 1)) },
            text = {
                Text(stringResource(
                    if (page.slots.any { it != EmptyHomeSlot }) R.string.studio_page_remove_items else R.string.studio_page_remove_empty,
                ))
            },
            confirmButton = { TextButton(onClick = { pendingRemoval = null; remove(page.id) }) { Text(stringResource(R.string.studio_page_remove)) } },
            dismissButton = { TextButton(onClick = { pendingRemoval = null }) { Text(stringResource(R.string.ent_cancel)) } },
        )
    }
    val pageContent: @Composable () -> Unit = {
        Text(stringResource(if (compact) R.string.ui_pages_compact else R.string.ui_pages_title), style = MaterialTheme.typography.titleMedium)
        if (!compact && pages.size > 1) Text(stringResource(R.string.studio_page_drag_hint))
        val previews = rememberLazyListState()
        LaunchedEffect(selected) {
            if (previews.layoutInfo.visibleItemsInfo.none { it.index == selected }) previews.animateScrollToItem(selected)
        }
        LazyRow(state = previews, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(pages, key = { _, page -> page.id }) { index, page ->
                val target = HomeEditTarget.Page(index)
                val arriving = board?.drag?.takeIf { it.target == target }?.source
                val placement = page.slots.gridPlacement(columns, rows, folders, widgets)
                val movingSpan = (arriving as? HomeEditTarget.Grid)
                    ?.let { pages.getOrNull(selected)?.slots?.getOrNull(it.slot) }
                    ?.let { itemSpan(it, folders, widgets) } ?: FolderSpan.Single
                val freeSlot = if (arriving is HomeEditTarget.Grid) placement.firstFree(movingSpan) else null
                Box(Modifier.animateItem().padding(top = 7.dp, end = 7.dp)) {
                    Column(
                        Modifier
                            .homeEditTarget(board.takeIf { index != selected }, target, showIdleBorder = false)
                            .then(if (index == selected) Modifier.border(2.dp, palette.accent, RoundedCornerShape(13.dp)) else Modifier)
                            .clickable(role = Role.Button, onClick = { choose(index) })
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Canvas(Modifier.size(width = 54.dp, height = 64.dp)) {
                            drawRoundRect(
                                if (index == selected) palette.glass.copy(alpha = 1f) else palette.scrim.copy(alpha = .7f),
                                cornerRadius = CornerRadius(7.dp.toPx()),
                            )
                            val ink = if (index == selected) palette.accent.copy(alpha = .9f)
                            else Color.White.copy(alpha = .35f)
                            val cellWidth = size.width * .74f / columns
                            val cellHeight = size.height * .66f / rows
                            fun slotCenter(slot: Int) = Offset(
                                size.width * .13f + (slot % columns + .5f) * cellWidth,
                                size.height * .26f + (slot / columns + .5f) * cellHeight,
                            )
                            page.slots.forEachIndexed { slot, key ->
                                if (key == EmptyHomeSlot) return@forEachIndexed
                                if (isHomeWidgetKey(key) && slot in placement.anchors) {
                                    // A widget shows as a bar over the cells it covers.
                                    val span = placement.spanAt(slot)
                                    val topLeft = slotCenter(slot) - Offset(cellWidth * .42f, cellHeight * .38f)
                                    drawRoundRect(ink, topLeft,
                                        Size(cellWidth * (span.width - .16f), cellHeight * (span.height - .24f)),
                                        CornerRadius(2.dp.toPx()))
                                } else {
                                    val cells = if (slot in placement.anchors) placement.cellsOf(slot) else setOf(slot)
                                    cells.forEach { drawCircle(ink, size.width * .053f, slotCenter(it)) }
                                }
                            }
                            freeSlot?.let { slot ->
                                val cells = spanCells(slot, movingSpan, columns, placement.capacity)
                                cells.forEach { drawCircle(palette.accent, size.width * .082f, slotCenter(it)) }
                            }
                        }
                        Text(stringResource(R.string.ui_pages_number, index + 1), style = MaterialTheme.typography.labelSmall)
                        if (pages.size > 1) {
                            Box(Modifier.height(16.dp), contentAlignment = Alignment.Center) {
                                androidx.compose.animation.AnimatedVisibility(page.id == primaryPageId, enter = fadeIn(), exit = fadeOut()) {
                                    Text(stringResource(R.string.studio_page_primary), color = palette.accent, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    if (pages.size > 1) {
                        val removeLabel = stringResource(R.string.studio_page_remove_description, index + 1)
                        Box(
                            Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = (-7).dp)
                                .size(30.dp).background(palette.scrim, RoundedCornerShape(50))
                                .clickable(role = Role.Button) { pendingRemoval = page.id }
                                .semantics { contentDescription = removeLabel },
                            contentAlignment = Alignment.Center,
                        ) { Text("−", color = palette.accent) }
                    }
                }
            }
            if (pages.size < MaxHomePages) item("add-page") {
                val addLabel = stringResource(R.string.studio_page_add)
                Column(
                    Modifier.animateItem().padding(top = 7.dp).clickable(role = Role.Button, onClick = add)
                        .semantics { contentDescription = addLabel }.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(54.dp, 64.dp).border(1.dp, Color.White.copy(alpha = .16f), RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center) {
                        Text("+", color = palette.accent, style = MaterialTheme.typography.headlineMedium)
                    }
                    Text(stringResource(R.string.ui_pages_add_label), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        val selectedPage = pages.getOrNull(selected)
        if (pages.size > 1 && selectedPage != null) FlowRow {
            TextButton(
                onClick = { makePrimary(selectedPage.id) },
                enabled = selectedPage.id != primaryPageId,
            ) { Text(stringResource(R.string.ui_pages_make_primary)) }
            if (!compact) {
                TextButton(onClick = { reorder(-1) }, enabled = selected > 0) { Text(stringResource(R.string.studio_page_move_left)) }
                TextButton(onClick = { reorder(1) }, enabled = selected < pages.lastIndex) { Text(stringResource(R.string.studio_page_move_right)) }
            }
        }
    }
    if (compact) {
        Surface(
            modifier = Modifier.padding(bottom = 8.dp),
            color = palette.floatingSheet(),
            contentColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            border = glassBorder(),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp), content = { pageContent() })
        }
    } else {
        StudioCard(pageContent)
    }
}
