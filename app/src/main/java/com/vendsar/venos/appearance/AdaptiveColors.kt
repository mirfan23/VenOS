package com.vendsar.venos.appearance

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class AdaptiveMode { Intelligent, Dominant, Atmospheric, Custom }

internal data class AdaptiveColors(
    val base: Int,
    val surface: Int,
    val glass: Int,
    val primary: Int,
    val accent: Int,
    val atmosphere: Int,
)

internal object AdaptiveColorEngine {
    private const val HueBins = 24
    private const val NeutralChroma = .022
    private val neutral = Lab(.5, 0.0, 0.0)

    // https://bottosson.github.io/posts/oklab/
    private data class Lab(val lightness: Double, val a: Double, val b: Double) {
        val chroma get() = hypot(a, b)
        val hue get() = atan2(b, a)
    }

    private class Cluster {
        var count = 0
            private set
        private var l = 0.0
        private var a = 0.0
        private var b = 0.0
        private var center = 0.0
        private var upper = 0.0
        private var lower = 0.0
        private var regions = 0

        val seed get() = Lab(l / count, a / count, b / count)

        fun add(color: Lab, x: Double, y: Double) {
            count++
            l += color.lightness
            a += color.a
            b += color.b
            center += (1 - 2 * abs(x - .5)) * (1 - 2 * abs(y - .52)).coerceAtLeast(0.0)
            upper += 1 - y
            lower += y
            val region = (x * 3).toInt() + 3 * (y * 3).toInt()
            regions = regions or (1 shl region)
        }

        fun score(total: Int): Double {
            val coverage = count.toDouble() / total
            // Bright sky and small specular highlights should have more influence on atmosphere.
            val midtone = (1 - abs(seed.lightness - .46) * 1.9).coerceAtLeast(.1)
            return coverage.pow(.62) *
                (.64 + 2.1 * center / count + .22 * lower / count + .24 * regions.countOneBits() / 9) *
                midtone * (.45 + min(seed.chroma, .14) * 5.2)
        }

        fun atmosphereScore(total: Int) =
            (count.toDouble() / total).pow(.7) * (.55 + upper / count)
    }

    fun fromPixels(pixels: IntArray, width: Int, height: Int, atmospheric: Boolean = false): AdaptiveColors? {
        require(width > 0 && height > 0 && pixels.size.toLong() == width.toLong() * height)
        val clusters = List(HueBins) { Cluster() }
        var total = 0
        pixels.forEachIndexed { index, pixel ->
            if (pixel ushr 24 < 128) return@forEachIndexed
            total++
            val color = toLab(pixel)
            if (color.chroma < NeutralChroma || color.lightness !in 0.14..0.96) return@forEachIndexed
            val position = color.hue / (2 * PI) * HueBins
            val bin = (position.roundToInt() + HueBins) % HueBins
            val x = (index % width + .5) / width
            val y = (index / width + .5) / height
            // Merge adjacent hue sectors in overlapping windows to avoid boundary artifacts.
            for (offset in -1..1) clusters[(bin + offset + HueBins) % HueBins].add(color, x, y)
        }
        if (total == 0) return null

        val minimumSupport = min(total, max(2, (total * .012).toInt()))
        val ranked = clusters.filter { it.count >= minimumSupport }
            .sortedByDescending { it.score(total) }
        val primary = ranked.firstOrNull()?.seed ?: neutral
        val neutralHeavy = ranked.firstOrNull()?.let { it.count < total * .12 && primary.chroma < .065 } ?: true
        val accent = ranked.drop(1).maxByOrNull { cluster ->
            val distance = hueDistance(primary, cluster.seed)
            if (distance < .38) 0.0 else cluster.score(total) * min(distance, 1.3)
        }?.seed?.takeIf { hueDistance(primary, it) >= .38 } ?: primary
        val atmosphere = ranked.maxByOrNull { it.atmosphereScore(total) }?.seed ?: primary
        return build(primary, accent, atmosphere, neutralHeavy, atmospheric)
    }

    fun fromPopulations(populations: Map<Int, Int>, atmospheric: Boolean): AdaptiveColors? {
        val total = populations.values.sum()
        if (total <= 0) return null
        // Each swatch is quantized already. Combine nearby hues to estimate their coverage.
        val seeds = populations.entries.map { (color, count) -> toLab(color) to count }
            .filter { (seed, count) -> count > 0 && seed.chroma >= NeutralChroma }
        if (seeds.isEmpty()) return build(neutral, neutral, neutral, true, atmospheric)

        fun support(seed: Lab, matchTone: Boolean = false): Double = seeds.sumOf { (other, count) ->
            val proximity = (1 - hueDistance(seed, other) / .50).coerceAtLeast(0.0)
            val tone = if (matchTone) (1 - abs(seed.lightness - other.lightness) / .22).coerceAtLeast(0.0) else 1.0
            proximity * tone * count / total
        }

        val candidates = seeds.filter { (seed, _) -> support(seed) >= .022 }
        if (candidates.isEmpty()) return null
        fun score(seed: Lab): Double {
            val tone = (1 - abs(seed.lightness - .39) * 2.1).coerceAtLeast(.05)
            return support(seed, matchTone = true).pow(.46) * tone * (.5 + 6 * min(seed.chroma, .08))
        }
        val atmosphere = candidates.maxBy { (seed, count) -> support(seed) * (0.5 + count.toDouble() / total) }.first
        val strongest = candidates.maxBy { (seed, _) -> score(seed) }.first
        // A substantial dark midtone can carry the identity while the broadest hue
        // remains in the atmosphere role. Ignore weak alternatives and highlights.
        fun foregroundScore(seed: Lab): Double {
            val brightSupport = seeds.sumOf { (other, count) ->
                val proximity = (1 - hueDistance(seed, other) / 1.20).coerceAtLeast(0.0)
                proximity * ((other.lightness - .57) / .30).coerceIn(0.0, 1.0) * count / total
            }
            return score(seed) / (1 + 32 * brightSupport)
        }
        val primary = if (hueDistance(strongest, atmosphere) < .60) {
            candidates.asSequence().map { it.first }
                .filter { it.lightness in 0.25..0.49 && hueDistance(it, atmosphere) >= .65 && support(it, matchTone = true) >= .022 }
                .maxByOrNull(::foregroundScore)?.takeIf { foregroundScore(it) >= .28 * score(strongest) } ?: strongest
        } else strongest
        val accent = candidates.filter { (seed, _) -> hueDistance(primary, seed) >= .55 }
            .maxByOrNull { (seed, _) -> support(seed).pow(.40) * seed.lightness.pow(3.0) * min(seed.chroma, .16) }
            ?.first ?: primary
        return build(primary, accent, atmosphere, primary.chroma < .04, atmospheric)
    }

    fun fromSystem(colors: List<Int>, atmospheric: Boolean): AdaptiveColors? {
        val seeds = colors.distinct().map(::toLab)
        val atmosphere = seeds.firstOrNull() ?: return null
        val primary = seeds.withIndex()
            .filter { (_, seed) -> seed.chroma >= NeutralChroma }
            .maxByOrNull { (index, seed) ->
                // Android provides order, but no area or population. Use order only as a prior.
                val midtone = (1 - abs(seed.lightness - .46) * 1.9).coerceAtLeast(.1)
                val chroma = min(seed.chroma, .14)
                (.53 + 5.2 * chroma) * midtone / (1 + .19 * index)
            }?.value ?: neutral
        val accent = seeds.firstOrNull { it.chroma >= NeutralChroma && hueDistance(primary, it) >= .38 } ?: primary
        val subduedBase = primary.chroma < .04 || atmosphere.chroma < NeutralChroma
        return build(primary, accent, atmosphere, subduedBase, atmospheric)
    }

    fun fromCustom(color: Int) = toLab(color).let { build(it, it, it, false, false) }

    private fun hueDistance(first: Lab, second: Lab): Double {
        val radians = abs(first.hue - second.hue)
        return min(radians, 2 * PI - radians)
    }

    private fun build(primary: Lab, accent: Lab, atmosphere: Lab, neutralHeavy: Boolean, atmospheric: Boolean): AdaptiveColors {
        val backdrop = if (atmospheric) atmosphere else primary
        val tint = if (neutralHeavy) .23 else if (atmospheric) .59 else .48
        val base = tone(backdrop, .18, tint, .064)
        val surface = tone(backdrop, .27, tint, .076)
        val glass = tone(backdrop, .32, tint, .080)
        val backgrounds = intArrayOf(base, surface, glass)
        return AdaptiveColors(
            base, surface, glass,
            readable(primary, .76, backgrounds),
            readable(accent, .82, backgrounds),
            tone(atmosphere, .59, .74, .13),
        )
    }

    private fun readable(seed: Lab, start: Double, backgrounds: IntArray): Int {
        var lightness = start
        while (lightness < 1.0) {
            val color = tone(seed, lightness, 1.0, .19)
            if (backgrounds.all { contrast(color, it) >= 4.5 }) return color
            lightness += .02
        }
        return -1
    }

    private fun tone(seed: Lab, lightness: Double, strength: Double, limit: Double): Int {
        val requested = if (seed.chroma >= NeutralChroma) min(seed.chroma * strength, limit) else 0.0
        var low = 0.0
        var high = requested
        repeat(15) {
            val mid = (low + high) / 2
            if (linearRgb(lightness, mid, seed.hue).all { it in 0.0..1.0 }) low = mid else high = mid
        }
        val (r, g, b) = linearRgb(lightness, low, seed.hue)
        return (0xff shl 24) or (encode(r) shl 16) or (encode(g) shl 8) or encode(b)
    }

    private fun linearRgb(lightness: Double, chroma: Double, hue: Double): DoubleArray {
        val a = chroma * cos(hue)
        val b = chroma * sin(hue)
        val l = (lightness + .3963377774 * a + .2158037573 * b).pow(3)
        val m = (lightness - .1055613458 * a - .0638541728 * b).pow(3)
        val s = (lightness - .0894841775 * a - 1.2914855480 * b).pow(3)
        return doubleArrayOf(
            4.0767416621 * l - 3.3077115913 * m + .2309699292 * s,
            -1.2684380046 * l + 2.6097574011 * m - .3413193965 * s,
            -.0041960863 * l - .7034186147 * m + 1.7076147010 * s,
        )
    }

    private fun toLab(argb: Int): Lab {
        val r = channel(argb, 16)
        val g = channel(argb, 8)
        val b = channel(argb, 0)
        val l = Math.cbrt(.4122214708 * r + .5363325363 * g + .0514459929 * b)
        val m = Math.cbrt(.2119034982 * r + .6806995451 * g + .1073969566 * b)
        val s = Math.cbrt(.0883024619 * r + .2817188376 * g + .6299787005 * b)
        return Lab(
            .2104542553 * l + .7936177850 * m - .0040720468 * s,
            1.9779984951 * l - 2.4285922050 * m + .4505937099 * s,
            .0259040371 * l + .7827717662 * m - .8086757660 * s,
        )
    }

    private fun channel(color: Int, shift: Int): Double {
        val value = (color ushr shift and 255) / 255.0
        return if (value <= .04045) value / 12.92 else ((value + .055) / 1.055).pow(2.4)
    }

    private fun encode(linear: Double): Int {
        val value = linear.coerceIn(0.0, 1.0)
        return ((if (value <= .0031308) 12.92 * value else 1.055 * value.pow(1 / 2.4) - .055) * 255).roundToInt()
    }

    fun contrast(first: Int, second: Int): Double {
        fun luminance(color: Int) = .2126 * channel(color, 16) + .7152 * channel(color, 8) + .0722 * channel(color, 0)
        val a = luminance(first)
        val b = luminance(second)
        return (max(a, b) + .05) / (min(a, b) + .05)
    }
}
