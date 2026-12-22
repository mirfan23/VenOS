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

/**
 * A switched-on control tile, as in HyperOS: white in Soft glass and a lit blue grey in Frosted glass. Null in
 * the default look, which keeps its accent tint.
 */
internal val GlassStyle.activeTile: Color?
    get() = when (this) {
        GlassStyle.Default -> null
        GlassStyle.Soft -> Color(0xFFF4F6F8)
        GlassStyle.Frosted -> Color(0xFF56739A)
    }

/** Text and icons on [activeTile]. */
internal val GlassStyle.activeContent: Color
    get() = if (this == GlassStyle.Soft) Color(0xFF1C2127) else Color.White

/** The alpha of [LauncherPalette.glass] tiles in each style. */
internal val GlassStyle.glassAlpha: Float
    get() = when (this) {
        GlassStyle.Default -> .74f
        GlassStyle.Soft -> .40f
        GlassStyle.Frosted -> .78f
    }

/**
 * A card on a full-screen layer such as Smart Space or Studio: opaque in the default look, and translucent in the
 * glass styles, so the wallpaper the layer blurs shows through it.
 */
internal val LauncherPalette.card: Color
    get() = when (style) {
        GlassStyle.Default -> glass.copy(alpha = 1f)
        GlassStyle.Soft -> glass.copy(alpha = .46f)
        GlassStyle.Frosted -> glass.copy(alpha = .52f)
    }

/**
 * A card on a layer whose default look keeps its own tile colour, such as Entertainment Mode: [default] in the
 * default look, and [card] in the glass styles.
 */
internal fun LauncherPalette.glassCard(default: Color = glass): Color = if (style == GlassStyle.Default) default else card

/** A tile inside an opaque sheet or dialog: [default] in the default look, and [inset] in the glass styles. */
internal fun LauncherPalette.glassInset(default: Color = glass): Color = if (style == GlassStyle.Default) default else inset

/**
 * The backdrop of a full-screen layer over the blurred wallpaper, such as Entertainment Mode: 1 in the default
 * look, which hides the wallpaper, and the alpha of the tinted shade over the wallpaper in the glass styles.
 */
internal val GlassStyle.backdropAlpha: Float
    get() = when (this) {
        GlassStyle.Default -> 1f
        GlassStyle.Soft -> .48f
        GlassStyle.Frosted -> .62f
    }

/** A tile inside a card, such as the battery tile of Smart Space or a stat of the VenOS widget. */
internal val LauncherPalette.inset: Color
    get() = when (style) {
        GlassStyle.Default -> panel
        GlassStyle.Soft -> Color.White.copy(alpha = .12f)
        GlassStyle.Frosted -> Color.White.copy(alpha = .07f)
    }

/**
 * The whole of a VenOS widget on Home. Nothing blurs the wallpaper behind it, so the glass styles keep enough
 * shade for white text over a bright wallpaper.
 */
internal val LauncherPalette.widgetSurface: Color
    get() = when (style) {
        GlassStyle.Default -> scrim.copy(alpha = .94f)
        GlassStyle.Soft -> panel.copy(alpha = .62f)
        GlassStyle.Frosted -> scrim.copy(alpha = .60f)
    }

/**
 * A sheet or bar over the wallpaper, such as Studio and the bars of edit mode: [default] in the default look,
 * and tinted glass in the glass styles, over the wallpaper that the layer blurs.
 */
internal fun LauncherPalette.sheet(default: Color = panel): Color = when (style) {
    GlassStyle.Default -> default
    GlassStyle.Soft -> panel.copy(alpha = .80f)
    GlassStyle.Frosted -> scrim.copy(alpha = .76f)
}

/**
 * A sheet over Home content rather than the bare wallpaper, such as the Effects and Pages sheets of edit mode.
 * Nothing blurs the icons and labels behind it, and they show even through a few percent of transparency, so
 * the glass styles make it opaque in the style's colour and leave the glass look to its edge.
 */
internal fun LauncherPalette.floatingSheet(default: Color = panel): Color =
    if (style == GlassStyle.Default) default else sheet().copy(alpha = 1f)

/**
 * A plain light rim for edges that cannot draw [glassBorder]'s gradient, such as text fields and Android views.
 * Null in the default look.
 */
internal val GlassStyle.rim: Color?
    get() = when (this) {
        GlassStyle.Default -> null
        GlassStyle.Soft -> Color.White.copy(alpha = .24f)
        GlassStyle.Frosted -> Color.White.copy(alpha = .20f)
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
 * The edge of a glass surface: [edgeStops] in the glass styles, and [default] in the default look.
 */
@Composable
internal fun glassBorder(default: BorderStroke? = null): BorderStroke? =
    LocalLauncherPalette.current.style.edgeBrush()?.let { BorderStroke(1.dp, it) } ?: default

/**
 * The stops of the edge of glass, top to bottom, shared by [glassBorder] and the Home widgets. Null in the
 * default look. In [GlassStyle.Frosted] the top shines and fades down. On light glass a uniform white rim reads
 * as a plain outline, so [GlassStyle.Soft] starts brighter and ends in a faint shade, like light catching the
 * edge of a thick pane.
 */
internal val GlassStyle.edgeStops: List<Pair<Float, Color>>?
    get() = when (this) {
        GlassStyle.Default -> null
        GlassStyle.Soft -> listOf(
            0f to Color.White.copy(alpha = .85f),
            .25f to Color.White.copy(alpha = .30f),
            .6f to Color.White.copy(alpha = .08f),
            1f to Color.Black.copy(alpha = .14f),
        )
        GlassStyle.Frosted -> listOf(
            0f to Color.White.copy(alpha = .38f),
            .5f to Color.White.copy(alpha = .06f),
            1f to Color.Transparent,
        )
    }

/** [edgeStops] as a vertical brush over the height of what it edges. */
internal fun GlassStyle.edgeBrush(): Brush? = edgeStops?.let { Brush.verticalGradient(*it.toTypedArray()) }

/**
 * The light along the top of a glass pane: the alpha of the white it starts from, fading out by about half its
 * height. 0 in the default look.
 */
internal val GlassStyle.sheen: Float
    get() = when (this) {
        GlassStyle.Default -> 0f
        GlassStyle.Soft -> .16f
        GlassStyle.Frosted -> .07f
    }

/** Draws [glassBorder] around [shape]. */
@Composable
internal fun Modifier.glassEdge(shape: Shape, default: BorderStroke? = null): Modifier =
    glassBorder(default)?.let { border(it, shape) } ?: this
