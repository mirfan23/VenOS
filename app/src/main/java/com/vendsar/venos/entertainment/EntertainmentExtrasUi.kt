package com.vendsar.venos.entertainment

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vendsar.venos.R
import com.vendsar.venos.appearance.GlassStyle
import com.vendsar.venos.appearance.LauncherPalette
import com.vendsar.venos.appearance.floatingSheet
import com.vendsar.venos.appearance.glassBorder
import com.vendsar.venos.appearance.glassCard
import com.vendsar.venos.appearance.glassInset
import com.vendsar.venos.appearance.LocalLauncherPalette

@Composable
internal fun EntertainmentProfileButton(profile: EntertainmentProfile, enabled: Boolean, open: () -> Unit) {
    val palette = LocalLauncherPalette.current
    val profileName = stringResource(profile.label)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.glassCard(),
        border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .35f))),
    ) {
        IconButton(
            onClick = open,
            enabled = enabled,
            modifier = Modifier.size(38.dp).semantics { stateDescription = profileName },
        ) {
            Icon(
                painterResource(R.drawable.entertainment_profile),
                contentDescription = stringResource(R.string.ent_profiles_short),
                tint = palette.accent,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EntertainmentProfilesSheet(extras: EntertainmentExtras, originalTheme: LauncherPalette, dismiss: () -> Unit) {
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    val palette = LocalLauncherPalette.current
    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.floatingSheet(),
        contentColor = Color.White,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.ent_profiles), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(EntertainmentProfile.entries, key = { it.name }) { profile ->
                    // The colours the mode would take, drawn opaque on the swatch.
                    val preview = entertainmentChromePalette(originalTheme, profile, extras.customColor, palette.style)
                        .copy(style = GlassStyle.Default)
                    val selected = profile == extras.profile
                    val shape = RoundedCornerShape(18.dp)
                    Surface(
                        shape = shape,
                        color = if (selected) preview.panel else palette.glassInset(),
                        border = if (selected) BorderStroke(1.dp, preview.accent.copy(alpha = .65f)) else null,
                        contentColor = Color.White,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().clip(shape)
                                .selectable(selected, role = Role.RadioButton, onClick = {
                                    if (profile == EntertainmentProfile.Custom) pickerOpen = true
                                    else extras.selectProfile(profile)
                                })
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(62.dp, 46.dp).clip(RoundedCornerShape(10.dp)).entertainmentBackground(preview),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(24.dp, 4.dp).clip(CircleShape).background(preview.accent))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(stringResource(profile.label), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(profile.description),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = .78f),
                                )
                            }
                            RadioButton(selected, onClick = null)
                        }
                    }
                }
            }
        }
    }
    if (pickerOpen) {
        EntertainmentColorPicker(originalTheme, extras.customColor, dismiss = { pickerOpen = false }) { color ->
            extras.selectCustomColor(color)
            pickerOpen = false
        }
    }
}

@Composable
private fun EntertainmentColorPicker(
    originalTheme: LauncherPalette,
    initialColor: Color,
    dismiss: () -> Unit,
    apply: (Color) -> Unit,
) {
    val hsv = remember(initialColor) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialColor.toArgb(), it) }
    }
    var hue by rememberSaveable { mutableFloatStateOf(hsv[0]) }
    var saturation by rememberSaveable { mutableFloatStateOf(hsv[1]) }
    var value by rememberSaveable { mutableFloatStateOf(hsv[2]) }
    val color = Color.hsv(hue, saturation, value)
    val preview = entertainmentChromePalette(originalTheme, EntertainmentProfile.Custom, color)
    val hex = color.toArgb().toUInt().toString(16).padStart(8, '0').takeLast(6).uppercase()
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(R.string.ent_profile_pick_color)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(64.dp)
                        .clip(RoundedCornerShape(16.dp)).entertainmentBackground(preview),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("#$hex", color = preview.accent, fontWeight = FontWeight.SemiBold)
                }
                EntertainmentColorSlider(R.string.ent_profile_hue, hue, 0f..360f) { hue = it }
                EntertainmentColorSlider(R.string.ent_profile_saturation, saturation, 0f..1f) { saturation = it }
                EntertainmentColorSlider(R.string.ent_profile_color_value, value, 0f..1f) { value = it }
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(android.R.string.cancel)) } },
        confirmButton = { TextButton(onClick = { apply(color) }) { Text(stringResource(R.string.ent_profile_apply_color)) } },
    )
}

@Composable
private fun EntertainmentColorSlider(labelId: Int, value: Float, range: ClosedFloatingPointRange<Float>, change: (Float) -> Unit) {
    val label = stringResource(labelId)
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Slider(
            value = value,
            onValueChange = change,
            valueRange = range,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}
