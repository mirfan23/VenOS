package com.vendsar.venos.media

import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackFftTest {
    @Test
    fun pcmBeatProducesAnAudibleSpectrumWhileSilenceDoesNot() {
        val size = 2048
        val fft = PlaybackFft(size)
        val processor = MusicSpectrum()
        assertFalse(processor.read(fft.convert(ShortArray(size)), 44_100).audible)
        val bass = ShortArray(size) { (14_000 * sin(2 * PI * it * 5 / size)).toInt().toShort() }
        val frame = processor.read(fft.convert(bass), 44_100)
        assertTrue(frame.audible)
        assertTrue(frame.pulse > .6f)
    }
}
