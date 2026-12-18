package com.vendsar.venos.drawer

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val DrawerFlingSpeed = 1200f
private const val DrawerOpenPosition = .35f

internal fun drawerShouldOpen(position: Float, velocityY: Float): Boolean = when {
    velocityY < -DrawerFlingSpeed -> true
    velocityY > DrawerFlingSpeed -> false
    else -> position > DrawerOpenPosition
}

internal class DrawerMotion(private val scope: CoroutineScope) {
    var position by mutableFloatStateOf(0f)
        private set
    private var target: Float? = 0f
    private var animation: Job? = null

    val dragging: Boolean get() = target == null

    fun dragTo(value: Float) {
        if (!dragging) animation?.cancel()
        target = null
        position = value.coerceIn(0f, 1f)
    }

    fun settle(open: Boolean, velocityY: Float = 0f, height: Int = 1) {
        val next = if (open) 1f else 0f
        if (target == next) return
        target = next
        animation?.cancel()
        if (position == next) return
        animation = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            animate(
                initialValue = position,
                targetValue = next,
                initialVelocity = -velocityY / height.coerceAtLeast(1),
                animationSpec = spring(dampingRatio = .9f, stiffness = Spring.StiffnessMediumLow),
            ) { value, _ -> position = value.coerceIn(0f, 1f) }
            position = next
        }
    }
}

// The scrollable grid has its own tracker. Home and the non-scrolling drawer
// surfaces need a tracker from the initial down, including moves before touch slop.
internal suspend fun PointerInputScope.trackSurfaceDrag(
    verticalOnly: Boolean = false,
    onMove: (Offset) -> Unit,
    onRelease: (Offset, Velocity) -> Unit,
    onCancel: () -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        var lastMotionTime = down.uptimeMillis
        var dragging = false
        try {
            while (true) {
                val finger = awaitPointerEvent().changes.singleOrNull()
                if (finger == null || finger.id != down.id || finger.isConsumed) break
                val distance = finger.position - down.position
                for (sample in finger.historical) {
                    tracker.addPosition(sample.uptimeMillis, sample.position)
                }
                if (finger.position != finger.previousPosition) {
                    lastMotionTime = finger.uptimeMillis
                    tracker.addPosition(finger.uptimeMillis, finger.position)
                }
                if (finger.changedToUpIgnoreConsumed()) {
                    if (dragging) {
                        val velocity = if (finger.uptimeMillis - lastMotionTime <= 80) {
                            tracker.calculateVelocity()
                        } else Velocity.Zero
                        if (finger.position != finger.previousPosition) onMove(distance)
                        finger.consume()
                        dragging = false
                        onRelease(distance, velocity)
                    }
                    break
                }
                if (!dragging && distance.getDistance() < viewConfiguration.touchSlop) continue
                if (!dragging && verticalOnly && abs(distance.x) > abs(distance.y)) break
                dragging = true
                finger.consume()
                onMove(distance)
            }
        } finally {
            if (dragging) onCancel()
        }
    }
}
