package com.vendsar.venos.home

import androidx.compose.runtime.remember
import androidx.compose.foundation.border
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.MutableTransitionState
import com.vendsar.venos.appearance.glassEdge
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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

/** The panel above the edit tools: the page strip or the glass style picker. */
internal enum class HomeEditPanel { Pages, Effects }

/**
 * The tools along the bottom in edit mode, round glass buttons with labels as in HyperOS, with the page strip
 * or the glass style picker above them.
 */
@Composable
internal fun HomeEditTools(
    modifier: Modifier,
    panel: HomeEditPanel?,
    onWallpaper: () -> Unit,
    onEffects: () -> Unit,
    onWidgets: () -> Unit,
    onPages: () -> Unit,
    onStudio: () -> Unit,
    pages: @Composable () -> Unit,
    effects: @Composable () -> Unit,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AnimatedVisibility(panel == HomeEditPanel.Pages, enter = fadeIn(tween(180)), exit = fadeOut(tween(140))) { pages() }
        AnimatedVisibility(
            panel == HomeEditPanel.Effects,
            enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 4 },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 4 },
        ) { effects() }
        BoxWithConstraints {
            val compact = maxWidth < 340.dp
            Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp)) {
                HomeEditTool(stringResource(R.string.home_edit_wallpaper), R.drawable.home_edit_wallpaper, compact, onWallpaper)
                HomeEditTool(stringResource(R.string.home_edit_effects), R.drawable.home_edit_effects, compact, onEffects,
                    selected = panel == HomeEditPanel.Effects)
                HomeEditTool(stringResource(R.string.home_edit_widgets), R.drawable.launcher_menu_widgets, compact, onWidgets)
                HomeEditTool(stringResource(R.string.home_edit_pages), R.drawable.studio_pages, compact, onPages,
                    selected = panel == HomeEditPanel.Pages)
                HomeEditTool(stringResource(R.string.home_edit_studio), R.drawable.ic_venos_studio, compact, onStudio)
            }
        }
    }
}

@Composable
private fun HomeEditTool(label: String, icon: Int, compact: Boolean, action: () -> Unit, selected: Boolean = false) {
    val palette = LocalLauncherPalette.current
    val content by animateColorAsState(if (selected) palette.accent else Color.White, tween(160), label = "Tombol edit")
    Column(
        Modifier.width(if (compact) 60.dp else 64.dp).clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = action)
            .semantics { this.selected = selected }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            Modifier.size(if (compact) 46.dp else 52.dp).background(palette.glass, CircleShape)
                .glassEdge(CircleShape, BorderStroke(1.dp, if (selected) palette.accent else Color.White.copy(alpha = .14f))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), tint = content)
        }
        Text(label, color = content, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/** The blue Done pill at the top right in edit mode, as in HyperOS. */
@Composable
internal fun HomeEditDone(modifier: Modifier, onDone: () -> Unit) {
    val palette = LocalLauncherPalette.current
    Surface(onClick = onDone, modifier = modifier, shape = RoundedCornerShape(50), color = palette.accent) {
        Text(
            stringResource(R.string.launcher_done), Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
            color = palette.scrim, style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
internal fun HomeEditRemoveTarget(board: HomeEditBoard, modifier: Modifier, ready: Boolean) {
    val palette = LocalLauncherPalette.current
    val dragging = ready && board.drag != null
    val highlighted = dragging && board.drag?.target == HomeEditTarget.Remove
    val removeLabel = stringResource(R.string.home_remove_from_home)
    val alpha by animateFloatAsState(if (dragging) 1f else 0f, tween(140), label = "Zona lepas dari Home")
    Surface(
        modifier.homeEditTarget(board, HomeEditTarget.Remove, showIdleBorder = false)
            .alpha(alpha).semantics {
                if (dragging) contentDescription = removeLabel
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

/** The red ⊖ on a widget or folder in edit mode, growing in as edit mode opens. */
@Composable
internal fun HomeEditRemoveBadge(description: String, modifier: Modifier, onClick: () -> Unit) {
    val shown = remember { MutableTransitionState(false) }.apply { targetState = true }
    AnimatedVisibility(shown, modifier, enter = scaleIn(tween(200)) + fadeIn(tween(160)), exit = fadeOut(tween(120))) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(22.dp).background(Color(0xFFE5484D), CircleShape).border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(width = 10.dp, height = 2.dp).background(Color.White, RoundedCornerShape(1.dp)))
            }
        }
    }
}

