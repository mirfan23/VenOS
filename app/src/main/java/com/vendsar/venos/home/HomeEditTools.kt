package com.vendsar.venos.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette

@Composable
internal fun Modifier.homeEditPinch(
    enabled: Boolean,
    onProgress: (Float?) -> Unit,
    onCommit: () -> Unit,
): Modifier {
    val available by rememberUpdatedState(enabled)
    val update by rememberUpdatedState(onProgress)
    val commit by rememberUpdatedState(onCommit)
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!available) return@awaitEachGesture
            var initialSpan = 0f
            var progress = 0f
            var active = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val fingers = event.changes.filter { it.pressed }
                    if (fingers.size > 2) break
                    if (fingers.size != 2) {
                        if (active) {
                            if (progress >= .55f && event.changes.any {
                                    it.previousPressed && !it.pressed && !it.isConsumed
                                }) commit()
                            event.changes.forEach { it.consume() }
                            break
                        }
                        if (fingers.isEmpty() || initialSpan > 0f || fingers.any { it.isConsumed }) break
                        continue
                    }
                    if (fingers.any { it.isConsumed }) break
                    val span = (fingers[0].position - fingers[1].position).getDistance()
                    if (initialSpan == 0f) initialSpan = span.takeIf { it > 0f } ?: continue
                    val contraction = (initialSpan - span) / initialSpan
                    if (!active && contraction < .045f) continue
                    active = true
                    progress = (contraction / .29f).coerceIn(0f, 1f)
                    event.changes.forEach { it.consume() }
                    update(progress)
                }
            } finally {
                if (active) update(null)
            }
        }
    }
}

@Composable
internal fun HomeEditTools(
    modifier: Modifier,
    showPages: Boolean,
    onPages: () -> Unit,
    onWidgets: () -> Unit,
    onStudio: () -> Unit,
    onDone: () -> Unit,
    pages: @Composable () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(showPages, enter = fadeIn(tween(180)), exit = fadeOut(tween(140))) { pages() }
        BoxWithConstraints {
            val compact = maxWidth < 328.dp
            val buttonWidth = if (compact) 57.dp else 64.dp
            Surface(color = palette.panel, shape = RoundedCornerShape(24.dp)) {
                Row(
                    Modifier.padding(horizontal = if (compact) 4.dp else 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HomeEditTool("Widget", R.drawable.launcher_menu_widgets, buttonWidth, onWidgets)
                    HomeEditTool("Halaman", R.drawable.studio_pages, buttonWidth, onPages, selected = showPages)
                    HomeEditTool("Studio", R.drawable.ic_venos_studio, buttonWidth, onStudio)
                    TextButton(onClick = onDone) { Text(stringResource(R.string.launcher_done), color = palette.accent) }
                }
            }
        }
    }
}

@Composable
private fun HomeEditTool(
    label: String, icon: Int, width: androidx.compose.ui.unit.Dp, action: () -> Unit, selected: Boolean = false,
) {
    val palette = LocalLauncherPalette.current
    TextButton(
        onClick = action,
        modifier = Modifier.width(width).semantics { this.selected = selected },
        contentPadding = PaddingValues(vertical = 6.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val content = if (selected) palette.accent else MaterialTheme.colorScheme.onSurface
            Icon(painterResource(icon), contentDescription = null, Modifier.size(23.dp), tint = content)
            Text(label, color = content, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun HomeEditRemoveTarget(board: HomeEditBoard, modifier: Modifier, ready: Boolean) {
    val palette = LocalLauncherPalette.current
    val dragging = ready && board.drag != null
    val highlighted = dragging && board.drag?.target == HomeEditTarget.Remove
    val alpha by animateFloatAsState(if (dragging) 1f else 0f, tween(140), label = "Zona lepas dari Home")
    Surface(
        modifier.homeEditTarget(board, HomeEditTarget.Remove, showIdleBorder = false)
            .alpha(alpha).semantics {
                if (dragging) contentDescription = "Lepas dari Home"
                else hideFromAccessibility()
            },
        shape = RoundedCornerShape(24.dp),
        color = if (highlighted) palette.accent else palette.panel,
    ) {
        Icon(
            painterResource(R.drawable.launcher_menu_remove_home), null,
            Modifier.padding(12.dp).size(24.dp),
            tint = if (highlighted) palette.panel else palette.accent,
        )
    }
}
