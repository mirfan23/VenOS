package com.vendsar.venos.appearance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

/**
 * How VenOS panels look, adapted from HyperOS 4. [Default] is the look VenOS had before. [Soft] is milky grey
 * glass that lets the wallpaper colour through; [Frosted] is near black with a shining top edge.
 */
internal enum class GlassStyle { Default, Soft, Frosted }

/** Whether the Drawer and Smart Space blur the wallpaper behind them, so their translucent panels read as glass. */
internal val GlassStyle.blursLayers: Boolean get() = this != GlassStyle.Default

/** The alpha of [LauncherPalette.glass] tiles in each style. */
internal val GlassStyle.glassAlpha: Float
    get() = when (this) {
        GlassStyle.Default -> .74f
        GlassStyle.Soft -> .40f
        GlassStyle.Frosted -> .78f
    }

/**
 * This palette with its panel, glass and base colours in [style], keeping the accent and the wallpaper hue.
 * The colours are plain and translucent: Compose cannot blur what lies behind a single card. Full-screen
 * layers blur the wallpaper behind them instead, see [GlassStyle.blursLayers].
 */
internal fun LauncherPalette.styled(style: GlassStyle): LauncherPalette {
    if (style == GlassStyle.Default) return copy(style = GlassStyle.Default)
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(primary.toArgb(), hsv)
    val hue = hsv[0]
    val saturation = hsv[1].coerceAtMost(.7f)
    fun shade(strength: Float, value: Float) = Color.hsv(hue, saturation * strength, value)
    val (base, surface, glass) = when (style) {
        // Mid greys, so white text stays readable where a card draws the glass colour without transparency.
        GlassStyle.Soft -> Triple(shade(.16f, .26f), shade(.14f, .33f), shade(.10f, .48f))
        else -> Triple(shade(.24f, .05f), shade(.22f, .11f), shade(.18f, .23f))
    }
    return LauncherPalette(
        primary,
        AdaptiveColors(base.toArgb(), surface.toArgb(), glass.toArgb(), primary.toArgb(), accent.toArgb(),
            (atmosphere ?: Color.Transparent).toArgb()),
        atmosphere,
        style,
    )
}

/**
 * The edge of a glass surface: a soft light rim in [GlassStyle.Soft], a top edge that shines and fades down
 * in [GlassStyle.Frosted], and [default] in the default look.
 */
@Composable
internal fun glassBorder(default: BorderStroke? = null): BorderStroke? = when (LocalLauncherPalette.current.style) {
    GlassStyle.Default -> default
    GlassStyle.Soft -> BorderStroke(1.dp, Color.White.copy(alpha = .20f))
    GlassStyle.Frosted -> BorderStroke(
        1.dp,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = .38f), Color.White.copy(alpha = .06f), Color.Transparent)),
    )
}

/** Draws [glassBorder] around [shape]. */
@Composable
internal fun Modifier.glassEdge(shape: Shape, default: BorderStroke? = null): Modifier =
    glassBorder(default)?.let { border(it, shape) } ?: this
