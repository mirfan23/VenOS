package com.vendsar.venos.weather

import android.animation.ValueAnimator
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import kotlin.random.Random
import kotlin.math.ceil
import com.vendsar.venos.appearance.WeatherEffect

private data class RainImpact(val position: Float, val delay: Float)

internal val WeatherEffect.hasRain: Boolean
    get() = this == WeatherEffect.Rain || this == WeatherEffect.Storm

internal class HomeRainSurfaces {
    private class Surface(key: String) {
        var coordinates: LayoutCoordinates? = null
        val impacts = Random(key.hashCode()).let { random ->
            List(MaxImpactsPerEdge) { RainImpact(random.nextFloat(), random.nextFloat()) }
        }
    }

    private val surfaces = mutableMapOf<String, Surface>()

    @Composable
    fun edge(key: String, enabled: Boolean): Modifier {
        if (!enabled) return Modifier
        val surface = remember(key) { Surface(key) }
        DisposableEffect(key, surface) {
            surfaces[key] = surface
            onDispose { if (surfaces[key] === surface) surfaces.remove(key) }
        }
        return Modifier.onGloballyPositioned { surface.coordinates = it }
    }

    @Composable
    fun Overlay(visible: Boolean, modifier: Modifier) {
        if (!visible || !ValueAnimator.areAnimatorsEnabled()) return
        val canvas = remember { arrayOfNulls<LayoutCoordinates>(1) }
        val phase = weatherAnimationPhase(RainCycleMs, 17L)
        // Limit changes in the splash layer to 60 steps per second at Android's 1× animation scale.
        val frame = remember(phase) {
            derivedStateOf(structuralEqualityPolicy()) { (phase.value * RainCycleFrames).toInt() }
        }
        Box(modifier.clipToBounds().onGloballyPositioned { canvas[0] = it }.drawWithCache {
            val anchor = Offset(20.dp.toPx(), 62.dp.toPx())
            val spriteWidth = ceil(40.dp.toPx()).toInt()
            val spriteHeight = ceil(68.dp.toPx()).toInt()
            val spriteSize = Size(spriteWidth.toFloat(), spriteHeight.toFloat())
            // Reuse the existing impact drawing at 60 steps per second for every visible contact.
            val impactFrames = List(ceil((FallMs + SplashMs) * 60f / 1000f).toInt()) { index ->
                val image = ImageBitmap(spriteWidth, spriteHeight)
                val elapsed = ((index + .5f) * 1000f / 60f).coerceAtMost(FallMs + SplashMs)
                CanvasDrawScope().draw(this, layoutDirection, Canvas(image), spriteSize) {
                    drawRainImpact(anchor, elapsed)
                }
                image
            }
            val edgeInset = 28.dp.toPx()
            val impactSpacing = 38.dp.toPx()
            onDrawBehind {
                val time = frame.value.toFloat() / RainCycleFrames
                val coordinates = canvas[0]?.takeIf { it.isAttached } ?: return@onDrawBehind
                for (surface in surfaces.values) {
                    val item = surface.coordinates?.takeIf { it.isAttached } ?: continue
                    val bounds = coordinates.localBoundingBoxOf(item)
                    if (bounds.isEmpty) continue
                    val edge = coordinates.localBoundingBoxOf(item, clipBounds = false)
                    if (edge.top < bounds.top - 1f || edge.top !in 0f..size.height) continue
                    val inset = edgeInset.coerceAtMost(edge.width * .37f)
                    val impactWidth = edge.width - 2f * inset
                    val count = (4 + (impactWidth / impactSpacing).toInt()).coerceAtMost(surface.impacts.size)
                    repeat(count) { index ->
                        val impact = surface.impacts[index]
                        val delay = (index + impact.delay) / count
                        val elapsed = ((time - delay + 1f) % 1f) * RainCycleMs
                        if (elapsed >= FallMs + SplashMs) return@repeat
                        val x = edge.left + inset + impactWidth * impact.position
                        if (x in bounds.left..bounds.right) {
                            val sprite = impactFrames[(elapsed * 60f / 1000f).toInt()]
                            drawImage(sprite, topLeft = Offset(x, edge.top) - anchor)
                        }
                    }
                }
            }
        })
    }
}

private const val MaxImpactsPerEdge = 10
private const val RainCycleMs = 1950
private const val RainCycleFrames = RainCycleMs * 60 / 1000
private const val FallMs = 135f
private const val SplashMs = 300f
private val RainHighlight = Color(0xFFC8EDFF)

private fun DrawScope.drawRainImpact(contact: Offset, elapsed: Float) {
    val fall = elapsed / FallMs
    if (fall < 1f) {
        val head = contact + Offset(10.dp.toPx(), -46.dp.toPx()) * (1f - fall)
        val tail = head + Offset(3.dp.toPx(), -14.dp.toPx())
        val alpha = (fall * 4f).coerceAtMost(1f)
        drawLine(Color(0xFF102841).copy(alpha = .40f * alpha), tail, head,
            strokeWidth = 2.8.dp.toPx(), cap = StrokeCap.Round)
        drawLine(RainHighlight.copy(alpha = .86f * alpha), tail, head,
            strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
        return
    }

    val splash = (elapsed - FallMs) / SplashMs
    val fade = 1f - splash
    val width = (3f + 9f * splash).dp.toPx()
    val height = (1f + 2f * splash).dp.toPx()
    drawOval(
        color = RainHighlight.copy(alpha = .58f * fade),
        topLeft = contact - Offset(width / 2f, height),
        size = Size(width, height),
    )
    val bounce = 4f * splash * fade
    repeat(4) { index ->
        val drift = (index - 1.5f) * (4f + 6f * splash)
        val rise = (if (index == 1 || index == 2) 9f else 5f) * bounce
        val center = contact + Offset(drift.dp.toPx() * splash, -(rise + 1f).dp.toPx())
        drawCircle(RainHighlight.copy(alpha = .90f * fade), (if (index == 1) 1.5f else 1.1f).dp.toPx(), center)
    }
}
