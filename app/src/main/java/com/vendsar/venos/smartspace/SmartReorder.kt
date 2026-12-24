package com.vendsar.venos.smartspace

import com.vendsar.venos.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.card

internal data class SmartCardDrag(val section: SmartSection, val top: Float, val height: Int, val direction: Float = 0f)

@Composable
internal fun rememberSmartReorder(list: LazyListState, commit: (List<SmartSection>) -> Unit): SmartReorder {
    val save by rememberUpdatedState(commit)
    val reorder = remember(list) { SmartReorder(list) { save(it) } }
    val margin = with(LocalDensity.current) { 64.dp.toPx() }
    val maxStep = with(LocalDensity.current) { 18.dp.toPx() }
    LaunchedEffect(reorder.drag?.section) {
        while (true) {
            val active = reorder.drag ?: break
            val layout = list.layoutInfo
            val center = active.top + active.height / 2f
            val step = when {
                center > layout.viewportEndOffset - margin ->
                    ((center - layout.viewportEndOffset + margin) / margin).coerceIn(0f, 1f) * maxStep
                center < layout.viewportStartOffset + margin ->
                    -((layout.viewportStartOffset + margin - center) / margin).coerceIn(0f, 1f) * maxStep
                else -> 0f
            }
            if (step != 0f && list.scrollBy(step) != 0f) reorder.updatePreview()
            delay(16)
        }
    }
    return reorder
}

internal class SmartReorder(private val list: LazyListState, private val commit: (List<SmartSection>) -> Unit) {
    var drag: SmartCardDrag? by mutableStateOf(null)
        private set
    var preview: List<SmartSection> by mutableStateOf(emptyList())
        private set

    fun start(section: SmartSection, order: List<SmartSection>) {
        val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == section.name } ?: return
        preview = order
        drag = SmartCardDrag(section, item.offset.toFloat(), item.size)
    }

    fun move(pixels: Float) {
        drag = drag?.let { it.copy(top = it.top + pixels, direction = pixels) }
        updatePreview()
    }

    fun updatePreview() {
        val active = drag ?: return
        val visible = list.layoutInfo.visibleItemsInfo
        val current = visible.firstOrNull { it.key == active.section.name } ?: return
        val center = active.top + active.height / 2f
        val target = if (active.direction < 0f) {
            visible.firstOrNull {
                it.index < current.index && center < it.offset + it.size / 2f && it.key != "smart-header"
            }
        } else {
            visible.lastOrNull { it.index > current.index && center > it.offset + it.size / 2f }
        }
        val section = SmartSection.entries.firstOrNull { it.name == target?.key } ?: return
        preview = preview.moveSmartSection(active.section, section)
    }

    fun offset(): Float {
        val active = drag ?: return 0f
        val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == active.section.name } ?: return 0f
        return active.top - item.offset
    }

    fun finish() {
        if (drag != null) commit(preview)
        drag = null
    }

    fun cancel() { drag = null }
}

@Composable
internal fun SmartReorderHandle(
    section: SmartSection,
    order: List<SmartSection>,
    reorder: SmartReorder,
    onOrderChanged: (List<SmartSection>) -> Unit,
) {
    val latestOrder by rememberUpdatedState(order)
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(12.dp)
    val index = order.indexOf(section)
    val title = stringResource(section.title)
    val dragLabel = stringResource(R.string.smart_reorder_drag, title)
    val earlierLabel = stringResource(R.string.smart_reorder_earlier)
    val laterLabel = stringResource(R.string.smart_reorder_later)
    Box(
        Modifier.fillMaxWidth().padding(bottom = 5.dp)
            .background(palette.card, shape)
            .border(1.dp, palette.accent.copy(alpha = .45f), shape)
            .semantics {
                contentDescription = dragLabel
                customActions = listOfNotNull(
                    order.getOrNull(index - 1)?.let { target ->
                        CustomAccessibilityAction(earlierLabel) {
                            onOrderChanged(order.moveSmartSection(section, target))
                            true
                        }
                    },
                    order.getOrNull(index + 1)?.let { target ->
                        CustomAccessibilityAction(laterLabel) {
                            onOrderChanged(order.moveSmartSection(section, target))
                            true
                        }
                    },
                )
            }
            .pointerInput(section, reorder) {
                detectVerticalDragGestures(
                    onDragStart = { reorder.start(section, latestOrder) },
                    onDragEnd = reorder::finish,
                    onDragCancel = reorder::cancel,
                    onVerticalDrag = { change, delta ->
                        change.consume()
                        reorder.move(delta)
                    },
                )
            }.padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("≡  $title", color = palette.accent)
    }
}

internal fun Modifier.liftSmartCard(section: SmartSection, reorder: SmartReorder): Modifier {
    if (reorder.drag?.section != section) return this
    return zIndex(1f).graphicsLayer {
        translationY = reorder.offset()
        scaleX = 1.025f
        scaleY = 1.025f
        shadowElevation = 14.dp.toPx()
        shape = RoundedCornerShape(18.dp)
    }
}
