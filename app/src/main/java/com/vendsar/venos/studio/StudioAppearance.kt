package com.vendsar.venos.studio

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.vendsar.venos.R
import com.vendsar.venos.appearance.AdaptiveMode
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.GlassStyle
import com.vendsar.venos.appearance.card
import com.vendsar.venos.appearance.glassBorder
import com.vendsar.venos.appearance.glassEdge
import com.vendsar.venos.appearance.floatingSheet

@Composable
internal fun StudioCard(content: @Composable () -> Unit) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(21.dp)
    Surface(
        Modifier.fillMaxWidth().glassEdge(shape, BorderStroke(1.dp, palette.accent.copy(alpha = .14f))),
        shape = shape, color = palette.card, contentColor = Color(0xFFF0F7F6),
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
internal fun StudioPreview(columns: Int, occupied: Int, opacity: Float, summary: Boolean, smartOpacity: Float) {
    val palette = LocalLauncherPalette.current
    StudioCard {
        Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val shape = RoundedCornerShape(15.dp)
            Column(
                Modifier.width(89.dp).background(
                    Brush.verticalGradient(listOf(Color(0xFF23565C), Color(0xFF0B1C23))), shape,
                ).border(1.dp, palette.accent.copy(alpha = .42f), shape).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.size(39.dp, 7.dp).background(Color.White.copy(alpha = .85f), RoundedCornerShape(4.dp)))
                Box(Modifier.size(25.dp, 4.dp).background(palette.accent, RoundedCornerShape(4.dp)))
                if (summary) {
                    Box(Modifier.fillMaxWidth().size(9.dp).background(
                        palette.accent.copy(alpha = smartOpacity * .55f), RoundedCornerShape(4.dp),
                    ))
                }
                repeat(3) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(columns) { column ->
                            val used = row * columns + column < occupied
                            Box(Modifier.weight(1f).size(9.dp).background(
                                palette.accent.copy(alpha = if (used) .70f else .20f), RoundedCornerShape(3.dp),
                            ))
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().size(10.dp).background(
                    palette.panel.copy(alpha = opacity), RoundedCornerShape(5.dp),
                ))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(stringResource(R.string.studio_preview_home), style = MaterialTheme.typography.titleLarge, color = palette.accent)
                Text(stringResource(R.string.studio_preview_slots, columns, occupied), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(R.string.studio_opacity_summary, (opacity * 100).toInt(), (smartOpacity * 100).toInt()),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

internal enum class StudioSection(val title: Int, val summary: Int, @param:DrawableRes val icon: Int) {
    Layout(R.string.studio_layout_title, R.string.studio_layout_summary, R.drawable.ss_calendar),
    Widgets(R.string.studio_widgets_title, R.string.studio_widgets_summary, R.drawable.ss_ram),
    Panels(R.string.studio_panels_title, R.string.studio_panels_summary, R.drawable.ss_settings),
    Atmosphere(R.string.studio_atmosphere_title, R.string.studio_atmosphere_summary, R.drawable.ss_cloud),
    Gestures(R.string.studio_gestures_title, R.string.studio_gestures_summary, R.drawable.ss_back),
    System(R.string.studio_system_title, R.string.studio_system_summary, R.drawable.ic_venos),
    Backup(R.string.studio_backup_title, R.string.studio_backup_summary, R.drawable.ss_storage),
}

@Composable
internal fun StudioHeader(section: StudioSection?, overHome: Boolean, back: () -> Unit, close: () -> Unit) {
    val palette = LocalLauncherPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (section != null || !overHome) {
            IconButton(onClick = if (section != null) back else close) {
                Icon(painterResource(R.drawable.ss_back), stringResource(R.string.studio_back), tint = palette.accent, modifier = Modifier.size(22.dp))
            }
        }
        Text(
            section?.let { stringResource(it.title) } ?: stringResource(R.string.studio_title),
            Modifier.weight(1f),
            style = MaterialTheme.typography.headlineSmall,
            color = Color(0xFFF0F7F6),
        )
        if (overHome) TextButton(onClick = close) { Text(stringResource(R.string.launcher_done), color = palette.accent) }
    }
}

@Composable
internal fun StudioSections(select: (StudioSection) -> Unit, compact: Boolean = false) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(if (compact) 16.dp else 22.dp)
    Surface(
        Modifier.fillMaxWidth().glassEdge(
            shape, BorderStroke(1.dp, if (compact) Color.White.copy(alpha = .07f) else palette.accent.copy(alpha = .16f)),
        ),
        shape = shape,
        color = if (compact && palette.style == GlassStyle.Default) Color.White.copy(alpha = .035f) else palette.card,
        contentColor = Color(0xFFF0F7F6),
    ) {
        Column {
            StudioSection.entries.forEachIndexed { index, section ->
                if (index > 0) HorizontalDivider(
                    Modifier.padding(start = 62.dp, end = 14.dp),
                    color = palette.accent.copy(alpha = .11f),
                )
                Row(
                    Modifier.fillMaxWidth().heightIn(min = if (compact) 51.dp else 60.dp)
                        .clickable(role = Role.Button) { select(section) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(if (compact) 26.dp else 36.dp).background(
                            if (compact) Color.Transparent else palette.accent.copy(alpha = .13f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(section.icon), null, Modifier.size(19.dp), tint = palette.accent)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(section.title), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(section.summary), style = MaterialTheme.typography.bodySmall, color = Color(0xFFBBCACB))
                    }
                    Icon(
                        painterResource(R.drawable.ss_back), null,
                        Modifier.size(16.dp).graphicsLayer { rotationZ = 180f },
                        tint = palette.accent.copy(alpha = .67f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun StudioHomePanel(progress: () -> Float, content: @Composable () -> Unit) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val shape = if (landscape) RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
        else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Box(Modifier.fillMaxSize()) {
        val panel = if (landscape) {
            Modifier.align(Alignment.CenterEnd).fillMaxWidth(.49f).fillMaxHeight()
        } else {
            Modifier.align(Alignment.BottomCenter).widthIn(max = 560.dp).fillMaxWidth().fillMaxHeight(.51f)
        }
        Box(
            panel.graphicsLayer {
                val position = progress()
                if (landscape) translationX = size.width * (1f - position)
                else translationY = size.height * (1f - position)
                alpha = .65f + .35f * position
            }.clip(shape).keepStudioSurfaceTouches()
                .glassEdge(shape, BorderStroke(1.dp, Color.White.copy(alpha = .10f))),
        ) { content() }
    }
}

internal enum class StudioPreviewTarget(val title: Int) {
    Home(R.string.studio_preview_home),
    Drawer(R.string.studio_preview_drawer_overlay),
    Smart(R.string.studio_preview_smart),
}

@Composable
internal fun StudioPreviewOverlay(target: StudioPreviewTarget, returnToStudio: () -> Unit) {
    val palette = LocalLauncherPalette.current
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().pointerInput(target) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent().changes.forEach { it.consume() }
            }
        })
        Surface(
            Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(12.dp),
            color = palette.floatingSheet(),
            contentColor = Color.White,
            shape = RoundedCornerShape(22.dp),
            border = glassBorder(),
        ) {
            Row(
                Modifier.padding(start = 16.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(target.title), style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = returnToStudio) { Text(stringResource(R.string.studio_return), color = palette.accent) }
            }
        }
    }
}


// Register a hit target even in blank areas, without consuming gestures from Studio controls.
internal fun Modifier.keepStudioSurfaceTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent()
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
internal fun StudioAdaptiveTheme(
    mode: AdaptiveMode,
    custom: Int?,
    hasReference: Boolean,
    onMode: (AdaptiveMode) -> Unit,
    onCustom: (Int) -> Unit,
    onImport: () -> Unit,
    onClear: () -> Unit,
) {
    var hex by rememberSaveable(custom) { mutableStateOf(custom?.let { "%06X".format(it and 0xFFFFFF) }.orEmpty()) }
    val color = hex.trim().removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)?.takeIf { it >= 0 }
    StudioCard {
        Text(stringResource(R.string.studio_adaptive_theme), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AdaptiveMode.entries.forEach { option ->
                FilterChip(
                    selected = option == mode,
                    enabled = option != AdaptiveMode.Custom || custom != null,
                    onClick = { onMode(option) },
                    label = {
                        Text(stringResource(when (option) {
                            AdaptiveMode.Intelligent -> R.string.studio_adaptive_intelligent
                            AdaptiveMode.Dominant -> R.string.studio_adaptive_dominant
                            AdaptiveMode.Atmospheric -> R.string.studio_adaptive_atmospheric
                            AdaptiveMode.Custom -> R.string.studio_adaptive_custom
                        }))
                    },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = hex,
                onValueChange = { hex = it },
                label = { Text(stringResource(R.string.studio_custom_hex)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(enabled = color != null, onClick = { color?.let { onCustom(it or 0xFF000000.toInt()) } }) {
                Text(stringResource(R.string.studio_apply))
            }
        }
        Text(
            stringResource(if (hasReference) R.string.studio_adaptive_reference else R.string.studio_adaptive_auto),
            style = MaterialTheme.typography.bodySmall,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onImport) { Text(stringResource(R.string.studio_reference_pick)) }
            if (hasReference) TextButton(onClick = onClear) { Text(stringResource(R.string.studio_reference_remove)) }
        }
    }
}
