package com.vendsar.venos.media

import android.media.audiofx.Visualizer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.delay

internal const val MusicBarCount = 32

internal data class SpectrumFrame(
    val bands: FloatArray = FloatArray(MusicBarCount),
    val pulse: Float = 0f,
    val available: Boolean = false,
    val audible: Boolean = false,
)

internal class MusicSpectrum {
    private val smoothed = FloatArray(MusicBarCount)
    private var bassAverage = 0f
    private var pulse = 0f

    fun read(fft: ByteArray, sampleRate: Int): SpectrumFrame {
        if (fft.size < 8 || sampleRate <= 0) return SpectrumFrame()
        val binWidth = sampleRate / fft.size.toFloat()
        val lastBin = fft.size / 2 - 1
        val highest = minOf(12_000f, sampleRate * .46f)
        val low = max(45f, binWidth)
        val ratio = ln(max(highest / low, 1f))
        for (band in 0 until MusicBarCount) {
            val start = (low * exp(ratio * band / MusicBarCount) / binWidth).roundToInt().coerceIn(1, lastBin)
            val end = (low * exp(ratio * (band + 1) / MusicBarCount) / binWidth).roundToInt().coerceIn(start, lastBin)
            var peak = 0f
            for (bin in start..end) peak = max(peak, magnitude(fft, bin))
            val level = (ln(1f + peak / 6f) / 3.2f).coerceIn(0f, 1f)
            val response = if (level > smoothed[band]) .72f else .29f
            smoothed[band] += (level - smoothed[band]) * response
        }
        val bassEnd = (175f / binWidth).toInt().coerceIn(1, lastBin)
        val bass = (1..bassEnd).maxOf { magnitude(fft, it) }.coerceAtMost(100f)
        val onset = ((bass - bassAverage * 1.3f - 4f) / 33f).coerceIn(0f, 1f)
        bassAverage += (bass - bassAverage) * .16f
        pulse = max(onset, pulse * .64f)
        return SpectrumFrame(smoothed.copyOf(), pulse, available = true, audible = smoothed.any { it > .09f })
    }

    private fun magnitude(fft: ByteArray, bin: Int): Float {
        val real = fft[bin * 2].toFloat()
        val imaginary = fft[bin * 2 + 1].toFloat()
        return sqrt(real * real + imaginary * imaginary)
    }
}

@Composable
internal fun rememberMusicSpectrum(enabled: Boolean, sessionId: Int): State<SpectrumFrame> =
    produceState(SpectrumFrame(), enabled, sessionId) {
        value = SpectrumFrame()
        if (!enabled) return@produceState
        val visualizer = runCatching { Visualizer(sessionId) }.getOrNull() ?: return@produceState
        try {
            val configured = runCatching {
                val range = Visualizer.getCaptureSizeRange()
                val bufferSize = 1024.coerceIn(range.first(), range.last())
                check(visualizer.setCaptureSize(bufferSize) == Visualizer.SUCCESS)
                check(visualizer.setScalingMode(Visualizer.SCALING_MODE_NORMALIZED) == Visualizer.SUCCESS)
                check(visualizer.setEnabled(true) == Visualizer.SUCCESS)
                ByteArray(bufferSize)
            }.getOrNull() ?: return@produceState
            val analyzer = MusicSpectrum()
            while (true) {
                val frame = runCatching {
                    if (visualizer.getFft(configured) == Visualizer.SUCCESS) {
                        analyzer.read(configured, visualizer.samplingRate / 1_000)
                    } else null
                }.getOrNull()
                if (frame == null) {
                    value = SpectrumFrame()
                    break
                }
                value = frame
                delay(42)
            }
        } finally {
            visualizer.release()
        }
    }
