package com.vendsar.venos.studio

import androidx.compose.ui.platform.LocalContext
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LauncherPalette
import com.vendsar.venos.VenosLanguageSettings
import com.vendsar.venos.home.GestureActionPicker
import com.vendsar.venos.home.SwipeDirection
import com.vendsar.venos.navigation.NavigationDiagnostics
import com.vendsar.venos.navigation.NavigationSettingsState
import com.vendsar.venos.weather.PreviewWeatherEffects
import com.vendsar.venos.weather.previewLabel
import com.vendsar.venos.home.MaxHomeRows
import com.vendsar.venos.home.MinHomeRows
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.studioWidgetItems(
    addWidget: () -> Unit,
    previewTarget: (StudioPreviewTarget) -> Unit,
) {
    item {
        StudioCard {
            Text(stringResource(R.string.studio_widgets_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.studio_widgets_hint))
            Button(onClick = addWidget) { Text(stringResource(R.string.studio_add_widget)) }
            TextButton(onClick = { previewTarget(StudioPreviewTarget.Home) }) { Text(stringResource(R.string.studio_preview_home)) }
        }
    }
}

internal fun LazyListScope.studioBackupItems(settings: StudioBackupSettings) {
    item {
        StudioCard {
            Text(stringResource(R.string.backup_scope), style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = settings::startBackupExport,
                enabled = !settings.backupBusy, modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.backup_export)) }
            OutlinedButton(
                onClick = settings::startBackupImport,
                enabled = !settings.backupBusy, modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.backup_import)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.studioPanelItems(
    settings: StudioPanelSettings,
    /** The palette before the glass style, which the style samples are drawn from. */
    palette: LauncherPalette,
    previewTarget: (StudioPreviewTarget) -> Unit,
) {
    item {
        StudioCard {
            Text(stringResource(R.string.studio_panel_transparency), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { previewTarget(StudioPreviewTarget.Drawer) }) { Text(stringResource(R.string.studio_preview_drawer)) }
                TextButton(onClick = { previewTarget(StudioPreviewTarget.Smart) }) { Text(stringResource(R.string.studio_preview_smart)) }
            }
            SettingSwitch(stringResource(R.string.studio_short_up), settings.closeDrawerOnShortUp,
                settings::setCloseDrawerOnShortUp)
            OpacityControl(stringResource(R.string.studio_opacity_drawer), settings.drawerOpacity, settings::updateDrawerOpacity, settings::saveDrawerOpacity)
            OpacityControl("Smart Space", settings.smartOpacity, settings::updateSmartOpacity, settings::saveSmartOpacity)
        }
    }
    item("adaptive_theme") {
        StudioAdaptiveTheme(
            mode = settings.themeMode,
            custom = settings.customTheme,
            hasReference = settings.wallpaperReference,
            onMode = settings::selectThemeMode,
            onCustom = settings::setCustomTheme,
            onImport = settings::importThemeImage,
            onClear = settings::clearThemeImage,
        )
    }
    item("glass_style") {
        StudioCard {
            Text(stringResource(R.string.glass_style_title), style = MaterialTheme.typography.titleMedium)
            GlassStylePicker(palette, settings.glassStyle, settings::selectGlassStyle)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.studioLayoutItems(
    settings: StudioLayoutSettings,
    previewTarget: (StudioPreviewTarget) -> Unit,
) {
    item {
        StudioCard {
            Text(stringResource(R.string.studio_grid_settings), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { previewTarget(StudioPreviewTarget.Home) }) { Text(stringResource(R.string.studio_preview_home)) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.studio_compact_clock), Modifier.weight(1f))
                Switch(checked = settings.compactHomeClock, onCheckedChange = settings::setCompactHomeClock)
            }
            SettingSwitch(stringResource(R.string.studio_home_search_pill), settings.homeSearchPill,
                settings::setHomeSearchPill)
            Text("Dock", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !settings.autoHideDock,
                    onClick = { settings.updateDockAutoHide(false) },
                    label = { Text(stringResource(R.string.studio_dock_always)) },
                )
                FilterChip(
                    selected = settings.autoHideDock,
                    onClick = { settings.updateDockAutoHide(true) },
                    label = { Text(stringResource(R.string.studio_dock_auto)) },
                )
            }
            Text(stringResource(R.string.studio_grid_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.studio_grid_hint))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (3..5).forEach { columns ->
                    FilterChip(
                        selected = settings.gridColumns == columns,
                        onClick = { settings.changeGridColumns(columns) },
                        label = { Text(stringResource(R.string.studio_columns, columns)) },
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (MinHomeRows..MaxHomeRows).forEach { rows ->
                    FilterChip(
                        selected = settings.gridRows == rows,
                        onClick = { settings.changeGridRows(rows) },
                        label = { Text(stringResource(R.string.studio_rows, rows)) },
                    )
                }
            }
            if (settings.canCleanUpShortcuts) {
                TextButton(onClick = settings::cleanUpShortcuts) { Text(stringResource(R.string.studio_cleanup_shortcuts)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.studioAtmosphereItems(settings: StudioAtmosphereSettings, chooseCity: () -> Unit) {
    item {
        StudioCard {
            val place = settings.effectiveWeatherPlace?.label.orEmpty()
            Text("VenOS Atmosphere", style = MaterialTheme.typography.titleMedium)
            Text(when {
                settings.automaticWeather && !settings.locationAllowed -> stringResource(R.string.studio_location_required)
                settings.automaticWeather && settings.effectiveWeatherPlace == null -> stringResource(R.string.studio_location_unavailable)
                !settings.automaticWeather && settings.weatherPlace == null -> stringResource(R.string.studio_location_enable)
                settings.weatherUnavailable -> stringResource(R.string.weather_status_unavailable, place)
                settings.weather != null -> "${settings.weather?.description(LocalContext.current)} · $place"
                else -> stringResource(R.string.weather_status_loading, place)
            })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = settings::requestAutomaticWeather) { Text(stringResource(R.string.studio_location_use)) }
                TextButton(onClick = chooseCity) { Text(stringResource(R.string.studio_city_choose)) }
                if (settings.automaticWeather) {
                    TextButton(onClick = settings::disableAutomaticWeather) { Text(stringResource(R.string.studio_location_disable)) }
                }
                if (settings.weatherPlace != null) {
                    TextButton(onClick = { settings.updateWeatherPlace(null) }) { Text(stringResource(R.string.studio_city_remove)) }
                }
            }
            Text(stringResource(R.string.studio_weather_source_info))
            Text(stringResource(R.string.atmosphere_preview))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.atmospherePreview == null,
                    onClick = { settings.updateAtmospherePreview(null) },
                    label = { Text(stringResource(R.string.atmosphere_live_weather)) },
                )
                PreviewWeatherEffects.forEach { effect ->
                    FilterChip(
                        selected = settings.atmospherePreview == effect,
                        onClick = { settings.updateAtmospherePreview(effect) },
                        label = { Text(stringResource(effect.previewLabel)) },
                    )
                }
            }
        }
    }
}

internal fun LazyListScope.studioGestureItems(settings: StudioGestureSettings) {
    item {
        StudioCard {
            Text(stringResource(R.string.studio_gestures_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.studio_gesture_hint))
            SwipeDirection.entries.forEach { direction ->
                GestureActionPicker(direction, settings.gestures.getValue(direction)) { action ->
                    settings.setGesture(direction, action)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.studioSystemItems(settings: StudioSystemSettings, navigation: NavigationSettingsState) {
    item { VenosLanguageSettings(settings::applyLanguage) }
    item {
        StudioCard {
            Text(stringResource(R.string.studio_default_launcher, settings.defaultLauncher))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (settings.defaultLauncher != "VenOS") Button(onClick = settings::requestHome) {
                    Text(stringResource(R.string.studio_make_default))
                }
                OutlinedButton(onClick = { settings.openSettings(Settings.ACTION_HOME_SETTINGS) }) {
                    Text(stringResource(R.string.studio_change_launcher))
                }
            }
        }
    }
    item {
        StudioCard {
            val fullScreenLabel = stringResource(R.string.studio_full_screen_description)
            Text(stringResource(R.string.studio_full_screen), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.studio_full_screen_explainer))
            Switch(
                checked = settings.fullscreen,
                onCheckedChange = settings::setFullscreen,
                modifier = Modifier.semantics { contentDescription = fullScreenLabel },
            )
        }
    }
    item {
        StudioCard {
            Text(stringResource(R.string.studio_system_nav), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(if (navigation.active) R.string.studio_gestures_active else R.string.studio_gestures_inactive))
            Text(stringResource(R.string.studio_hyperos_nav_note))
            TextButton(onClick = { settings.openSettings(Settings.ACTION_SETTINGS) }) {
                Text(stringResource(R.string.studio_android_settings))
            }
        }
    }
    item {
        StudioCard {
            Text(stringResource(R.string.studio_nav_diagnostics), style = MaterialTheme.typography.titleMedium)
            NavigationDiagnostics(
                settings, navigation,
                deviceInfo = listOf(
                    "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    stringResource(R.string.studio_device_build, Build.DISPLAY),
                ),
            )
        }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun OpacityControl(label: String, value: Float, update: (Float) -> Unit, save: () -> Unit) {
    Text(stringResource(R.string.studio_opacity_value, label, (value * 100).roundToInt()))
    val description = stringResource(R.string.studio_opacity_description, label)
    Slider(
        value = value, onValueChange = update, onValueChangeFinished = save,
        valueRange = .35f.. .95f, steps = 11,
        modifier = Modifier.semantics { contentDescription = description },
    )
}
