package com.vendsar.venos.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueueJumpTest {
    private val queue = listOf(56L, 57L, 58L, 59L, 60L, 61L)

    @Test
    fun skipsForwardOncePerRowAfterThePlayingTrack() {
        assertEquals(QueueJump.SkipNext(3), queueJump(queue, 56, 59, canSelect = false, canSkipNext = true))
        assertEquals(QueueJump.SkipNext(1), queueJump(queue, 56, 57, canSelect = false, canSkipNext = true))
        // Counted from the playing track, wherever it sits.
        assertEquals(QueueJump.SkipNext(2), queueJump(queue, 58, 60, canSelect = false, canSkipNext = true))
    }

    @Test
    fun selectsTheRowWhenTheSessionOffersSelection() {
        assertEquals(QueueJump.Select(57), queueJump(queue, 59, 57, canSelect = true, canSkipNext = true))
        assertEquals(QueueJump.Select(57), queueJump(queue, null, 57, canSelect = true, canSkipNext = false))
    }

    @Test
    fun neverGuessesWhichTrackWouldPlay() {
        // The playing row, a row before it, a row gone from the queue, or no way to move.
        assertNull(queueJump(queue, 58, 58, canSelect = false, canSkipNext = true))
        assertNull(queueJump(queue, 58, 57, canSelect = false, canSkipNext = true))
        assertNull(queueJump(queue, 56, 99, canSelect = false, canSkipNext = true))
        assertNull(queueJump(queue, 56, 59, canSelect = false, canSkipNext = false))
        // Without a known playing row, or with repeated IDs, the distance is unknown.
        assertNull(queueJump(queue, null, 59, canSelect = false, canSkipNext = true))
        assertNull(queueJump(queue, 70, 59, canSelect = false, canSkipNext = true))
        assertNull(queueJump(listOf(1L, 2L, 2L), 1, 2, canSelect = false, canSkipNext = true))
        assertNull(queueJump(queue, 56, -1, canSelect = true, canSkipNext = true))
    }

    @Test
    fun limitsHowFarOneTapSkips() {
        val long = (0L..80L).toList()
        assertEquals(QueueJump.SkipNext(MaxQueueSkips), queueJump(long, 0, MaxQueueSkips.toLong(), canSelect = false, canSkipNext = true))
        assertNull(queueJump(long, 0, MaxQueueSkips + 1L, canSelect = false, canSkipNext = true))
    }
}
