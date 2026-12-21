package com.vendsar.venos.launcher

import android.appwidget.AppWidgetProviderInfo
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import com.vendsar.venos.controls.ControlCenterSheet
import com.vendsar.venos.weather.WeatherCityDialog
import com.vendsar.venos.weather.WeatherPlace
import com.vendsar.venos.widgets.AndroidWidgetPicker

/** Dialogs and sheets that can open over any screen: the widget picker, Control Center, and the city picker. */
@Composable
internal fun ShellOverlays(
    shell: ShellState,
    resumed: Boolean,
    widgetProviders: (LauncherApp?) -> List<AppWidgetProviderInfo>,
    packageManager: PackageManager,
    compactWidgetPicker: Boolean,
    chooseWidget: (AppWidgetProviderInfo) -> Unit,
    useLocation: () -> Unit,
    choosePlace: (WeatherPlace) -> Unit,
) {
    if (shell.widgetPicker) AndroidWidgetPicker(
        widgetProviders(shell.widgetPickerApp), packageManager, compact = compactWidgetPicker,
        close = shell::closeWidgetPicker,
        choose = { info ->
            shell.closeWidgetPicker()
            chooseWidget(info)
        },
    )
    if (shell.controlCenterOpen) {
        ControlCenterSheet(resumed = resumed, dismiss = shell::closeControlCenter)
    }
    if (shell.cityPicker) WeatherCityDialog(
        close = shell::closeCityPicker,
        useLocation = {
            shell.closeCityPicker()
            useLocation()
        },
    ) { place ->
        choosePlace(place)
        shell.closeCityPicker()
    }
}
