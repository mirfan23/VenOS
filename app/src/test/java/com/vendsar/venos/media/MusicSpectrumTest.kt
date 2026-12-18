package com.vendsar.venos.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicSpectrumTest {
    @Test
    fun bassAttackRaisesPulseThenItDecaysInSilence() {
        val analyzer = MusicSpectrum()
        val fft = ByteArray(1024)
        val idle = analyzer.read(fft, 48_000)
        fft[2] = 90
        val beat = analyzer.read(fft, 48_000)
        fft[2] = 0
        val decay = analyzer.read(fft, 48_000)
        assertEquals(0f, idle.pulse, .001f)
        assertTrue(beat.pulse > .8f)
        assertTrue(decay.pulse in 0f..beat.pulse && decay.pulse < beat.pulse)
        assertEquals(32, beat.bands.size)
        assertTrue(beat.bands.first() > idle.bands.first())
    }

    @Test
    fun highFrequenciesMoveBarsWithoutTriggeringBassPulse() {
        val fft = ByteArray(1024)
        fft[200] = 90
        val frame = MusicSpectrum().read(fft, 48_000)
        assertEquals(0f, frame.pulse, .001f)
        assertTrue(frame.bands.any { it > 0f })
    }
}
