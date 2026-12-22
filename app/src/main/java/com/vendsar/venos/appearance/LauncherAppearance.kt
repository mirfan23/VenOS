package com.vendsar.venos.appearance

import android.animation.ValueAnimator
import android.app.WallpaperColors
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.vendsar.venos.weather.weatherAnimationPhase
import kotlin.random.Random

internal data class LauncherPalette(
    val tint: Color,
    private val colors: AdaptiveColors? = null,
    private val weatherTint: Color? = colors?.let { Color(it.atmosphere) },
    val style: GlassStyle = GlassStyle.Default,
) {
    private val brightest = maxOf(tint.red, tint.green, tint.blue)
    private val chroma = brightest - minOf(tint.red, tint.green, tint.blue)
    private val saturation = if (brightest > 0f) chroma / brightest else 0f
    private val hue = when {
        chroma == 0f -> 0f
        brightest == tint.red -> 60f * (tint.green - tint.blue) / chroma
        brightest == tint.green -> 60f * ((tint.blue - tint.red) / chroma + 2f)
        else -> 60f * ((tint.red - tint.green) / chroma + 4f)
    }.let { (it + 360f) % 360f }

    val accent = colors?.let { Color(it.accent) } ?: shade(.46f, 1f)
    val primary = colors?.let { Color(it.primary) } ?: accent
    val atmosphere = weatherTint
    val panel = colors?.let { Color(it.surface) } ?: shade(.84f, .21f)
    val glass = (colors?.let { Color(it.glass) } ?: shade(.76f, .26f)).copy(alpha = style.glassAlpha)
    val scrim = colors?.let { Color(it.base) } ?: shade(.88f, .14f)

    private fun shade(strength: Float, brightness: Float): Color =
        Color.hsv(hue, (saturation * strength).coerceIn(0f, 1f), brightness)

    companion object {
        val Default = LauncherPalette(Color(0xFF68A9A1))
        fun adaptive(colors: AdaptiveColors) = LauncherPalette(Color(colors.primary), colors)

        fun from(colors: WallpaperColors?): LauncherPalette =
            colors?.primaryColor?.toArgb()?.let { LauncherPalette(Color(it)) } ?: Default
    }
}

@Composable
internal fun animateLauncherPalette(target: LauncherPalette): LauncherPalette {
    val base by animateColorAsState(target.scrim, label = "Warna dasar")
    val surface by animateColorAsState(target.panel, label = "Warna panel")
    val glass by animateColorAsState(target.glass.copy(alpha = 1f), label = "Warna kaca")
    val primary by animateColorAsState(target.primary, label = "Warna utama")
    val accent by animateColorAsState(target.accent, label = "Warna aksen")
    val atmosphere by animateColorAsState(target.atmosphere ?: Color.Transparent, label = "Warna atmosfer")
    return LauncherPalette(
        primary,
        AdaptiveColors(base.toArgb(), surface.toArgb(), glass.toArgb(), primary.toArgb(), accent.toArgb(), atmosphere.toArgb()),
        atmosphere.takeIf { it.alpha > 0f },
        target.style,
    )
}

internal val LocalLauncherPalette = staticCompositionLocalOf { LauncherPalette.Default }

internal enum class WeatherEffect { None, Clear, Cloudy, Rain, Storm, Snow }

internal data class AtmosphereState(val effect: WeatherEffect, val daylight: Boolean = true)

private val drops = Random(9).let { random ->
    List(80) { Offset(random.nextFloat(), random.nextFloat()) }
}

@Composable
internal fun AtmosphereLayer(
    state: AtmosphereState,
    visible: Boolean,
    modifier: Modifier,
    emphasizeRain: Boolean = false,
) {
    if (!visible || state.effect == WeatherEffect.None) return
    val moving = state.effect in listOf(WeatherEffect.Rain, WeatherEffect.Storm, WeatherEffect.Snow)
    val motion = if (moving && emphasizeRain) {
        weatherAnimationPhase(1650, 17L)
    } else if (moving && ValueAnimator.areAnimatorsEnabled()) {
        rememberInfiniteTransition(label = "Cuaca").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1650, easing = LinearEasing)),
            label = "Gerak partikel",
        )
    } else null
    val atmosphere = LocalLauncherPalette.current.atmosphere
    Box(modifier.drawWithCache {
        val tint = when (state.effect) {
            WeatherEffect.Clear -> if (state.daylight) Color(0xFFFFB35A) else Color(0xFF587BB4)
            WeatherEffect.Cloudy -> Color(0xFF718BA0)
            WeatherEffect.Storm -> Color(0xFF5966B6)
            else -> Color(0xFF4599CF)
        }
        val glow = atmosphere?.let { androidx.compose.ui.graphics.lerp(tint, it.copy(alpha = 1f), .5f * it.alpha) } ?: tint
        val background = Brush.verticalGradient(listOf(glow.copy(alpha = .25f), Color.Transparent))
        val snowy = state.effect == WeatherEffect.Snow
        val rainAlpha = (if (emphasizeRain) .74f else .47f) + if (state.effect == WeatherEffect.Storm) .13f else 0f
        val ends = List(4) { index ->
            val length = ((if (emphasizeRain) 26 else 20) + index * 8).dp.toPx()
            Offset(-length * .24f, length)
        }
        val rainBrushes = if (moving && !snowy) ends.map { end ->
            Brush.linearGradient(listOf(Color.Transparent, Color(0xFFD9F6FF).copy(alpha = rainAlpha)), Offset.Zero, end)
        } else emptyList()
        val strokes = List(4) { index ->
            when {
                emphasizeRain && index == 0 -> 2.5.dp
                emphasizeRain -> 1.6.dp
                index == 0 -> 2.dp
                else -> 1.dp
            }.toPx()
        }
        val shadowWidth = 1.25.dp.toPx()
        val verticalPadding = 36.dp.toPx()
        val ambientDropCount = if (emphasizeRain && !snowy) 44 else drops.size
        onDrawBehind {
            drawRect(background)
            if (moving) {
                val phase = motion?.value ?: 0f
                repeat(ambientDropCount) { index ->
                    val seed = drops[index]
                    val travel = (seed.y + phase * if (snowy) 1f else 2f) % 1f
                    val x = ((seed.x - .13f * travel + 1f) % 1f) * size.width
                    val y = travel * (size.height + 2 * verticalPadding) - verticalPadding
                    if (snowy) {
                        drawCircle(Color.White.copy(alpha = .60f), (1 + index % 3).dp.toPx(), Offset(x, y))
                    } else {
                        val variant = index % ends.size
                        val end = ends[variant]
                        val stroke = strokes[variant]
                        translate(x, y) {
                            if (emphasizeRain) {
                                drawLine(Color(0xFF102841).copy(alpha = .36f), end * .55f, end,
                                    strokeWidth = stroke + shadowWidth, cap = StrokeCap.Round)
                            }
                            drawLine(rainBrushes[variant], Offset.Zero, end, strokeWidth = stroke,
                                cap = if (emphasizeRain) StrokeCap.Round else StrokeCap.Butt)
                        }
                    }
                }
            }
        }
    })
}
