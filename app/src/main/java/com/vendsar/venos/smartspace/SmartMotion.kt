package com.vendsar.venos.smartspace

import android.animation.ValueAnimator
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import com.vendsar.venos.appearance.AtmosphereLayer
import com.vendsar.venos.appearance.AtmosphereState
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.WeatherEffect
import com.vendsar.venos.media.MusicBarCount
import com.vendsar.venos.media.SpectrumFrame
import com.vendsar.venos.weather.CurrentWeather

@Composable
private fun motionPhase(enabled: Boolean, duration: Int, label: String): State<Float>? {
    if (!enabled || !ValueAnimator.areAnimatorsEnabled()) return null
    return rememberInfiniteTransition(label = label).animateFloat(
        0f, 1f, infiniteRepeatable(tween(duration, easing = LinearEasing)), label = label,
    )
}

@Composable
internal fun SmartWeatherBackdrop(
    weather: CurrentWeather?,
    active: Boolean,
    modifier: Modifier,
    showParticles: Boolean,
) {
    Box(modifier) {
        val state = AtmosphereState(weather?.effect ?: WeatherEffect.Cloudy, weather?.daylight ?: true)
        val phase = motionPhase(active, 6500, "Cahaya cuaca")
        val tint = when (state.effect) {
            WeatherEffect.Clear -> if (state.daylight) Color(0xFFE8B968) else Color(0xFF7AA3EF)
            WeatherEffect.Storm -> Color(0xFF9B89FE)
            WeatherEffect.Rain -> Color(0xFF59B9EF)
            else -> LocalLauncherPalette.current.accent
        }
        Canvas(Modifier.matchParentSize()) {
            val wave = (.5 + .5 * sin((phase?.value ?: 0f) * 2 * PI)).toFloat()
            val center = Offset(size.width * (.68f + wave * .21f), size.height * .26f)
            drawRect(Brush.radialGradient(listOf(tint.copy(alpha = .35f + .09f * wave), Color.Transparent), center,
                radius = size.width * .56f))
            if (state.effect == WeatherEffect.Cloudy || state.effect == WeatherEffect.None) {
                repeat(3) { index ->
                    val drift = (.5 + .5 * sin((phase?.value ?: 0f) * 2 * PI + index * 1.3)).toFloat()
                    val bank = Offset(size.width * (.62f + drift * .28f), size.height * (.27f + index * .24f))
                    val cloud = Size(size.width * (.32f + index * .07f), size.height * .45f)
                    drawOval(
                        brush = Brush.radialGradient(
                            listOf(tint.copy(alpha = .24f), Color.Transparent), bank, cloud.width / 2f,
                        ),
                        topLeft = bank - Offset(cloud.width / 2f, cloud.height / 2f),
                        size = cloud,
                    )
                }
            }
        }
        Crossfade(
            targetState = state.takeIf { weather != null && showParticles },
            modifier = Modifier.matchParentSize(),
            label = "Efek cuaca",
        ) { atmosphere ->
            if (atmosphere != null) AtmosphereLayer(atmosphere, active, Modifier.fillMaxSize())
        }
    }
}

@Composable
internal fun MusicMotion(
    playing: Boolean,
    spectrum: State<SpectrumFrame>,
    modifier: Modifier = Modifier,
) {
    val accent = LocalLauncherPalette.current.accent
    Canvas(modifier) {
        val frame = spectrum.value
        val cell = size.width / MusicBarCount
        repeat(MusicBarCount) { index ->
            val level = if (playing && frame.available) {
                val band = frame.bands[index].pow(.72f)
                val beat = frame.pulse * (.34f - index * .007f)
                (band + beat).coerceIn(0f, 1f)
            } else 0f
            val height = size.height * (.07f + level * .90f)
            val width = cell * .55f
            drawRoundRect(
                color = accent.copy(alpha = .35f + level * .65f),
                topLeft = Offset(cell * index + (cell - width) / 2f, (size.height - height) / 2),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2f),
            )
        }
    }
}
