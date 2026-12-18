package com.vendsar.venos.weather

import android.animation.ValueAnimator
import android.graphics.Canvas as BitmapCanvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.sin
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.delay
import com.vendsar.venos.R
import com.vendsar.venos.appearance.AtmosphereLayer
import com.vendsar.venos.appearance.AtmosphereState
import com.vendsar.venos.appearance.WeatherEffect

internal val PreviewWeatherEffects = listOf(
    WeatherEffect.Cloudy, WeatherEffect.Rain, WeatherEffect.Storm, WeatherEffect.Clear,
)

internal val WeatherEffect.previewLabel: Int
    get() = when (this) {
        WeatherEffect.Cloudy -> R.string.atmosphere_cloudy
        WeatherEffect.Rain -> R.string.atmosphere_rain
        WeatherEffect.Storm -> R.string.atmosphere_storm
        WeatherEffect.Clear -> R.string.atmosphere_clear
        else -> R.string.atmosphere_live_weather
    }

@Composable
internal fun HomeAtmosphereBackdrop(state: AtmosphereState, visible: Boolean, modifier: Modifier) {
    if (!visible) return
    Crossfade(state, modifier.clipToBounds(), animationSpec = tween(350), label = "Atmosfer Home") { sky ->
        Box(Modifier.fillMaxSize()) {
            AtmosphereLayer(sky, true, Modifier.matchParentSize(), emphasizeRain = true)
            when (sky.effect) {
                WeatherEffect.Cloudy -> HomeClouds(sky.daylight, Modifier.matchParentSize())
                WeatherEffect.Storm -> HomeLightning(Modifier.matchParentSize())
                WeatherEffect.Clear -> HomeSun(Modifier.matchParentSize())
                else -> Unit
            }
        }
    }
}

private data class CloudPuff(val x: Float, val y: Float, val radius: Float, val opacity: Float)

private val CloudPuffs = listOf(
    CloudPuff(.17f, .48f, .17f, .67f), CloudPuff(.32f, .36f, .23f, .87f),
    CloudPuff(.49f, .25f, .26f, .93f), CloudPuff(.65f, .34f, .22f, .83f),
    CloudPuff(.83f, .48f, .17f, .65f), CloudPuff(.36f, .55f, .22f, .72f),
    CloudPuff(.54f, .50f, .27f, .77f), CloudPuff(.71f, .54f, .20f, .69f),
)

private const val CloudCycleMs = 24_000
private const val CloudFrameIntervalMs = 33L
private const val CloudTextureWidth = 512
private const val CloudTextureTop = -.2f
private const val CloudTextureHeight = .8f

@Composable
internal fun weatherAnimationPhase(cycleMs: Int, frameIntervalMs: Long): State<Float> =
    produceState(0f, cycleMs, frameIntervalMs) {
        val durationScale = coroutineContext[MotionDurationScale]
        var previous = SystemClock.uptimeMillis()
        while (true) {
            val scale = durationScale?.scaleFactor ?: 1f
            delay(if (scale > 0f && ValueAnimator.areAnimatorsEnabled()) frameIntervalMs else 250L)
            val now = SystemClock.uptimeMillis()
            if (scale > 0f && ValueAnimator.areAnimatorsEnabled()) {
                value = (value + (now - previous) / (cycleMs * scale)) % 1f
            }
            previous = now
        }
    }

@Composable
private fun HomeClouds(daylight: Boolean, modifier: Modifier) {
    val phase = weatherAnimationPhase(CloudCycleMs, CloudFrameIntervalMs)
    Box(modifier.drawWithCache {
        val tint = if (daylight) Color(0xFFE4EFFD) else Color(0xFF889DBD)
        val shadow = if (daylight) Color(0xFF738EAD) else Color(0xFF425571)
        val width = size.width.coerceAtMost(size.height * 1.5f)
        // Soft gradients are rasterized once per cache rebuild. Each frame only moves three textures.
        val clouds = List(3) { layer ->
            val bitmap = createBitmap(CloudTextureWidth, (CloudTextureWidth * CloudTextureHeight).toInt())
            val canvas = BitmapCanvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val opacity = 1f - layer * .18f
            for (puff in CloudPuffs) {
                val x = puff.x * CloudTextureWidth
                val y = (puff.y * .46f - CloudTextureTop) * CloudTextureWidth
                val radius = puff.radius * CloudTextureWidth
                paint.shader = RadialGradient(
                    x, y, radius,
                    intArrayOf(
                        tint.copy(alpha = puff.opacity * .68f * opacity).toArgb(),
                        tint.copy(alpha = puff.opacity * .46f * opacity).toArgb(),
                        shadow.copy(alpha = puff.opacity * .19f * opacity).toArgb(),
                        Color.Transparent.toArgb(),
                    ),
                    floatArrayOf(0f, .42f, .72f, 1f), Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius, paint)
            }
            bitmap.asImageBitmap()
        }
        val destination = IntSize(width.toInt(), (width * CloudTextureHeight).toInt())
        onDrawBehind {
            val angle = phase.value * 2 * PI
            repeat(3) { layer ->
                val drift = sin(angle + layer * 1.9).toFloat() * width * (.12f + layer * .025f)
                val x = size.width * (.56f - layer * .27f) + drift - width * .5f
                val y = size.height * (.055f + layer * .125f)
                translate(x, y + CloudTextureTop * width) {
                    drawImage(clouds[layer], dstSize = destination)
                }
            }
        }
    })
}

@Composable
private fun HomeLightning(modifier: Modifier) {
    if (!ValueAnimator.areAnimatorsEnabled()) return
    val flash = remember { Animatable(0f) }
    LaunchedEffect(flash) {
        delay(2200)
        while (true) {
            flash.snapTo(1f)
            flash.animateTo(0f, tween(490))
            delay(9300)
        }
    }
    Box(modifier.drawWithCache {
        fun point(x: Float, y: Float) = Offset(x * size.width, y * size.height)
        val main = Path().apply {
            moveTo(point(.75f, .04f).x, point(.75f, .04f).y)
            listOf(
                point(.64f, .15f), point(.69f, .17f), point(.54f, .30f), point(.59f, .31f),
                point(.47f, .44f), point(.49f, .45f), point(.42f, .54f),
            ).forEach { lineTo(it.x, it.y) }
        }
        val branches = Path().apply {
            listOf(
                listOf(point(.69f, .17f), point(.78f, .26f), point(.75f, .29f), point(.82f, .36f)),
                listOf(point(.54f, .30f), point(.44f, .31f), point(.40f, .38f), point(.34f, .42f)),
            ).forEach { branch ->
                moveTo(branch.first().x, branch.first().y)
                branch.drop(1).forEach { lineTo(it.x, it.y) }
            }
        }
        val glow = Brush.radialGradient(
            listOf(Color(0xFFBACDFF).copy(alpha = .27f), Color.Transparent),
            center = point(.65f, .20f), radius = maxOf(size.width, size.height) * .54f,
        )
        val halo = Stroke(13.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val core = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val branchStroke = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        onDrawBehind {
            val strength = flash.value
            if (strength > 0f) {
                drawRect(glow, alpha = strength)
                drawPath(main, Color(0xFFA8BFFF), alpha = strength * .30f, style = halo)
                drawPath(branches, Color(0xFFD8E8FF), alpha = strength * .74f, style = branchStroke)
                drawPath(main, Color(0xFFF2F6FF), alpha = strength, style = core)
            }
        }
    })
}

// The device clock drives the visual arc. Weather feeds currently supply no sunrise or sunset times.
internal fun homeSunProgress(time: LocalTime): Float? {
    val minute = time.toSecondOfDay() / 60
    return ((minute - 6 * 60) / (12f * 60)).takeIf { it in 0f..1f }
}

@Composable
private fun HomeSun(modifier: Modifier) {
    val progress = produceState(homeSunProgress(LocalTime.now())) {
        while (true) {
            value = homeSunProgress(LocalTime.now())
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    Box(modifier.drawWithCache {
        val position = progress.value
        if (position == null) {
            onDrawBehind {}
        } else {
            val elevation = sin(position * PI).toFloat().coerceAtLeast(0f)
            val center = Offset(size.width * (.12f + position * .76f), size.height * (.16f - elevation * .105f))
            val radius = 32.dp.toPx().coerceAtMost(size.width * .09f)
            val disk = Brush.radialGradient(
                listOf(Color(0xFFFFF6CE), Color(0xFFFFCF72), Color(0xFFF6A050)),
                center = center, radius = radius,
            )
            val glow = Brush.radialGradient(
                listOf(Color(0xFFFFCB69).copy(alpha = .53f), Color(0xFFFFBA5C).copy(alpha = .18f), Color.Transparent),
                center = center, radius = radius * 4.1f,
            )
            onDrawBehind {
                drawCircle(glow, radius * 4.1f, center)
                drawCircle(disk, radius, center, alpha = .92f)
            }
        }
    })
}
