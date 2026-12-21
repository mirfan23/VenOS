package com.vendsar.venos.launcher

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * State shared by the launcher's layers: the shortcut being dragged, the dialogs and sheets over every screen,
 * and the conditions that decide which gestures Home accepts. The city picker and Control Center survive process
 * death, as before.
 */
@Stable
internal class ShellState(cityPicker: Boolean = false, controlCenterOpen: Boolean = false) {
    var drag by mutableStateOf<ShortcutDrag?>(null)
        private set
    var cityPicker by mutableStateOf(cityPicker)
        private set
    var controlCenterOpen by mutableStateOf(controlCenterOpen)
        private set
    var widgetPicker by mutableStateOf(false)
        private set
    /** The app whose widgets the picker lists, or null for every app. */
    var widgetPickerApp by mutableStateOf<LauncherApp?>(null)
        private set
    /** Smart Space should scroll to the forecast once it opens. */
    var weatherDetailsRequested by mutableStateOf(false)
        private set

    /** Moves or ends a shortcut drag. Returns true when a new drag starts. */
    fun updateDrag(update: ShortcutDrag?): Boolean {
        val started = drag == null && update != null
        drag = update
        return started
    }

    fun cancelDrag() {
        drag = null
    }

    fun chooseCity() {
        cityPicker = true
    }

    fun closeCityPicker() {
        cityPicker = false
    }

    fun openControlCenter() {
        controlCenterOpen = true
    }

    fun closeControlCenter() {
        controlCenterOpen = false
    }

    fun pickWidget(app: LauncherApp? = null) {
        widgetPickerApp = app
        widgetPicker = true
    }

    fun closeWidgetPicker() {
        widgetPicker = false
        widgetPickerApp = null
    }

    fun requestWeatherDetails() {
        weatherDetailsRequested = true
    }

    fun weatherDetailsOpened() {
        weatherDetailsRequested = false
    }

    /** The Home button: drops the drag and Control Center. */
    fun returnHome() {
        drag = null
        controlCenterOpen = false
    }

    /** A picker dialog covers the launcher. */
    val pickerOpen get() = cityPicker || widgetPicker

    /** Whether navigation should treat the launcher as showing Home. */
    fun homeVisible(resumed: Boolean, focused: Boolean, homeOrEntertainment: Boolean) =
        resumed && focused && homeOrEntertainment && !cityPicker

    fun conditions(surface: ShellSurface) = ShellConditions(this, surface)

    companion object {
        val Saver: Saver<ShellState, Any> = listSaver(
            save = { listOf(it.cityPicker, it.controlCenterOpen) },
            restore = { ShellState(it[0], it[1]) },
        )
    }
}

@Composable
internal fun rememberShellState(): ShellState = rememberSaveable(saver = ShellState.Saver) { ShellState() }

/** What the screens are doing right now, as the shell sees it. */
internal data class ShellSurface(
    val resumed: Boolean,
    val focused: Boolean,
    /** Home is the selected screen. */
    val onHome: Boolean,
    val drawerVisible: Boolean,
    val smartVisible: Boolean,
    val studioVisible: Boolean,
    val entertainmentCoversHome: Boolean,
    val autoHideDock: Boolean,
)

/** Which Home gestures and effects are allowed. Reads [shell] when asked, so values are always current. */
internal class ShellConditions(private val shell: ShellState, private val surface: ShellSurface) {
    private val panelsClosed get() = !surface.drawerVisible && !surface.smartVisible && !surface.studioVisible

    /** Long-press on the wallpaper opens the Home editor. */
    val homeLongPress get() = surface.resumed && surface.focused && panelsClosed && !shell.pickerOpen

    /** Pinch opens the Home editor; it also needs Home selected and no shortcut drag. */
    val homePinch get() = surface.onHome && homeLongPress && shell.drag == null

    val homeAtmosphere get() = homeLongPress && !surface.entertainmentCoversHome

    /** Swipe that reveals the auto-hidden Dock, and the Back that hides it. */
    val dockGesture get() = surface.autoHideDock && surface.onHome && panelsClosed && !shell.pickerOpen &&
        !shell.controlCenterOpen && shell.drag == null
}
