package com.vendsar.venos.drawer

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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

/** Which part of Home a drawer gesture uncovers: the strip above the drawer, or one side for an edge swipe. */
internal data class HomeExposure(val left: Float, val right: Float, val bottom: Float) {
    val visible get() = right > left && bottom > 0f

    companion object {
        val Hidden = HomeExposure(0f, 0f, 0f)
    }
}

/**
 * The drawer position, from 0 (closed) to 1 (open), while it follows a finger or settles. [side] is 0 when the
 * drawer moves vertically and -1 or 1 when an edge swipe closes it sideways toward that side.
 */
internal class DrawerMotion(private val scope: CoroutineScope) {
    var position by mutableFloatStateOf(0f)
        private set
    var side by mutableIntStateOf(0)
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

    /** Follows a vertical gesture at [openness], 0 closed to 1 open. */
    fun dragVertically(openness: Float) {
        side = 0
        dragTo(openness)
    }

    /** Follows an edge swipe that has moved [distance] of the width; negative closes toward the left. */
    fun dragFromEdge(distance: Float) {
        side = if (distance < 0f) -1 else 1
        dragTo(1f - abs(distance))
    }

    /** Settles a vertical gesture that ended without a release decision, such as a cancelled one. */
    fun endVertical(open: Boolean) {
        if (side == 0 && dragging) settle(open)
    }

    fun endEdge(open: Boolean) {
        if (side != 0 && dragging) settle(open)
    }

    /** Returns to vertical motion once the drawer is hidden or resting open. */
    fun resetSide(visible: Boolean, open: Boolean) {
        if (!visible || (open && position == 1f && !dragging)) side = 0
    }

    /** How far to draw the drawer from its open place, given a Studio preview that also opens it. */
    fun contentOffset(width: Float, height: Float, previewPosition: Float): Offset {
        val distance = 1f - maxOf(position, previewPosition)
        return if (side == 0) Offset(0f, distance * height) else Offset(side * distance * width, 0f)
    }

    /** The fractions of Home left visible beside the drawer and an incoming Smart Space at [smartPosition]. */
    fun homeExposure(smartPosition: Float, previewPosition: Float) = HomeExposure(
        left = maxOf(smartPosition, if (side < 0) position else 0f),
        right = if (side > 0) 1f - position else 1f,
        bottom = if (side == 0) 1f - maxOf(position, previewPosition) else 1f,
    )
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
