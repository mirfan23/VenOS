package com.vendsar.venos.studio

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vendsar.venos.R
import com.vendsar.venos.appearance.GlassStyle
import com.vendsar.venos.appearance.LauncherPalette
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.glassEdge
import com.vendsar.venos.appearance.styled

@Composable
internal fun GlassStyle.label(): String = stringResource(
    when (this) {
        GlassStyle.Default -> R.string.glass_style_default
        GlassStyle.Soft -> R.string.glass_style_soft
        GlassStyle.Frosted -> R.string.glass_style_frosted
    },
)

/**
 * The three glass styles side by side, each a small Home drawn in that style over the wallpaper colour of
 * [base], the palette before any style is applied.
 */
@Composable
internal fun GlassStylePicker(base: LauncherPalette, selected: GlassStyle, select: (GlassStyle) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassStyle.entries.forEach { style ->
            val chosen = style == selected
            val accent = LocalLauncherPalette.current.accent
            val ring by animateColorAsState(if (chosen) accent else Color.White.copy(alpha = .12f), label = "Pilihan gaya kaca")
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                    .selectable(chosen, role = Role.RadioButton) { select(style) }
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GlassStyleSample(base.styled(style), Modifier.border(if (chosen) 2.dp else 1.dp, ring, RoundedCornerShape(14.dp)))
                Text(
                    style.label(), Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    color = if (chosen) accent else Color.White, style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun GlassStyleSample(palette: LauncherPalette, modifier: Modifier) {
    val shape = RoundedCornerShape(14.dp)
    val backdrop = when (palette.style) {
        GlassStyle.Default -> listOf(palette.primary.copy(alpha = .55f), palette.scrim)
        GlassStyle.Soft -> listOf(Color.White.copy(alpha = .32f), palette.primary.copy(alpha = .45f))
        GlassStyle.Frosted -> listOf(palette.scrim, palette.primary.copy(alpha = .30f))
    }
    // The tile of a switched-on control: white in Soft glass, a lit blue grey in Frosted glass.
    val activeTile = when (palette.style) {
        GlassStyle.Default -> palette.accent
        GlassStyle.Soft -> Color.White
        GlassStyle.Frosted -> Color(0xFF8FA6C2)
    }
    CompositionLocalProvider(LocalLauncherPalette provides palette) {
        Box(
            modifier.fillMaxWidth().aspectRatio(.82f).clip(shape)
                .background(Brush.verticalGradient(backdrop)).padding(8.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val card = RoundedCornerShape(9.dp)
                Box(Modifier.fillMaxWidth().height(26.dp).background(palette.panel.copy(alpha = .9f), card).glassEdge(card))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(3) { index ->
                        val tile = RoundedCornerShape(7.dp)
                        Box(
                            Modifier.weight(1f).aspectRatio(1f)
                                .background(if (index == 0) activeTile else palette.glass, tile).glassEdge(tile),
                        )
                    }
                }
            }
        }
    }
}
