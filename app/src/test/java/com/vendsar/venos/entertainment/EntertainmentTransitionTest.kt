package com.vendsar.venos.entertainment

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EntertainmentTransitionTest {
    /** Advances 16 ms per frame so animations finish without a real display. */
    private class FakeFrames : MonotonicFrameClock {
        var frames = 0
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            frames++
            return onFrame(frames * 16_000_000L)
        }
    }

    private fun <T> frames(block: suspend () -> T): T = runBlocking(FakeFrames()) { block() }

    @Test
    fun opensFromOutsideAndCoversHomeWhenDone() = frames {
        val transition = EntertainmentTransition(active = false)
        assertEquals(1f, transition.offset.value)
        transition.run(active = true, closing = false) { error("not closing") }
        assertEquals(0f, transition.offset.value)
        assertTrue(transition.coversHome(active = true))
        assertFalse(transition.coversHome(active = false))
    }

    @Test
    fun backGestureIsFollowedButStopsShortOfClosing() = frames {
        val transition = EntertainmentTransition(active = true)
        transition.followBack(.5f)
        transition.run(active = true, closing = false) { }
        assertEquals(.5f, transition.offset.value)

        transition.followBack(1f)
        assertEquals(.96f, transition.backProgress)
        transition.run(active = true, closing = false) { }
        assertEquals(.96f, transition.offset.value)
        assertFalse(transition.coversHome(active = true))
    }

    @Test
    fun closingFinishesTheAnimationBeforeReportingAndIgnoresTheGesture() = frames {
        val transition = EntertainmentTransition(active = true)
        transition.followBack(.4f)
        assertNull(transition.gestureProgress(closing = true))
        var offsetWhenClosed = -1f
        transition.run(active = true, closing = true) { offsetWhenClosed = transition.offset.value }
        assertEquals(1f, offsetWhenClosed)
        assertNull(transition.backProgress)
    }

    @Test
    fun leavingWithoutExitAnimationSnapsAway() = frames {
        val transition = EntertainmentTransition(active = true)
        transition.run(active = false, closing = false) { error("not closing") }
        assertEquals(1f, transition.offset.value)
    }
}
