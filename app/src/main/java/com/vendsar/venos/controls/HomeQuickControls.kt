package com.vendsar.venos.controls

import android.view.View
import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import com.vendsar.venos.NavigationService
import com.vendsar.venos.QuickControlsWidget
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.widgets.setHomeWidgetBackground

@Composable
internal fun HomeQuickControls(active: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current
    val navigationConnected = NavigationService.connected != null
    var states by remember(context, navigationConnected) { mutableStateOf(QuickControlsWidget.readStates(context)) }
    val openBluetooth = rememberOpenBluetoothControl { states = QuickControlsWidget.readStates(context) }
    LaunchedEffect(active, navigationConnected) {
        if (!active) return@LaunchedEffect
        while (true) {
            states = QuickControlsWidget.readStates(context)
            delay(1_500)
        }
    }
    AndroidView(
        factory = { QuickControlsWidget.render(it, states).apply(it, null) },
        modifier = modifier,
        update = { view ->
            QuickControlsWidget.render(view.context, states).reapply(view.context, view)
            val stroke = lerp(palette.panel, palette.accent, .26f)
            view.findViewById<View>(R.id.quick_surface)
                .setHomeWidgetBackground(palette.scrim.copy(alpha = .94f), stroke, 22)
            QuickControl.entries.forEachIndexed { index, control ->
                val tile = view.findViewById<ImageView>(control.viewId)
                val state = states[index]
                val activeFill = lerp(palette.panel, palette.accent, .22f)
                val tint = when (state) {
                    true -> palette.accent
                    false -> lerp(palette.panel, palette.accent, .52f)
                    null -> lerp(palette.panel, palette.accent, .73f)
                }
                tile.setHomeWidgetBackground(
                    if (state == true) activeFill else palette.panel,
                    if (state == true) lerp(palette.panel, palette.accent, .53f) else stroke, 15,
                )
                tile.setColorFilter(tint.toArgb())
                tile.setOnClickListener {
                    if (control == QuickControl.Bluetooth) openBluetooth() else control.open(view.context)
                    states = QuickControlsWidget.readStates(view.context)
                }
            }
        },
    )
}
