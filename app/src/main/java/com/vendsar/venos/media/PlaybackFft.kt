package com.vendsar.venos.media

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal class PlaybackFft(private val size: Int) {
    private val real = DoubleArray(size)
    private val imaginary = DoubleArray(size)
    private val bins = ByteArray(size)
    private val window = DoubleArray(size) { .5 - .5 * cos(2 * PI * it / (size - 1)) }
    private val sine = DoubleArray(size / 2) { sin(-2 * PI * it / size) }
    private val cosine = DoubleArray(size / 2) { cos(-2 * PI * it / size) }
    private val shifts = Integer.numberOfTrailingZeros(size)

    fun convert(samples: ShortArray): ByteArray {
        for (i in samples.indices) {
            val index = Integer.reverse(i) ushr (32 - shifts)
            real[index] = samples[i] * window[i] / 32768.0
            imaginary[index] = 0.0
        }
        var width = 2
        while (width <= size) {
            val half = width / 2
            for (start in 0 until size step width) {
                for (i in 0 until half) {
                    val twiddle = i * size / width
                    val a = start + i
                    val b = a + half
                    val r = real[b] * cosine[twiddle] - imaginary[b] * sine[twiddle]
                    val j = real[b] * sine[twiddle] + imaginary[b] * cosine[twiddle]
                    real[b] = real[a] - r
                    imaginary[b] = imaginary[a] - j
                    real[a] += r
                    imaginary[a] += j
                }
            }
            width *= 2
        }
        val gain = 768.0 / size
        for (i in 1 until size / 2) {
            bins[i * 2] = (real[i] * gain).roundToInt().coerceIn(-127, 127).toByte()
            bins[i * 2 + 1] = (imaginary[i] * gain).roundToInt().coerceIn(-127, 127).toByte()
        }
        return bins
    }
}
