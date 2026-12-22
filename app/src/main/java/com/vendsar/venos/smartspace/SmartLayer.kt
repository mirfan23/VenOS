package com.vendsar.venos.smartspace

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.media.SmartMediaHost
import com.vendsar.venos.weather.WeatherController

/** What Smart Space needs from the Activity: permissions, system screens and the playback beat. */
internal interface SmartSpaceHost {
    val calendarAllowed: Boolean
    fun requestCalendar()
    fun openEvent(entry: AgendaEntry)
    fun openCalendar()
    fun openBattery()
    fun openStorage()
    fun openUsageAccess()
    fun openDigitalWellbeing()
    val developerMode: Boolean?
    fun openDeveloper()
    val navigationAvailable: Boolean
    fun openRecents()
    val beatPermission: Boolean
    val beatEnabled: Boolean
    fun connectPlayback()
    fun stopPlayback()
    /** Turns the beat on or off, asking for the microphone permission first when needed. */
    fun toggleBeat()
    fun requestMediaAccess()
    fun pickAudio()
    fun openApp(app: LauncherApp)
}

/**
 * Smart Space as a launcher layer. It slides in from the left as [position] goes from 0 to 1, following the
 * finger while a Home swipe reports [onSwipeProgress]. As Studio slides over it, [covered] goes from 0 to 1 and
 * Smart Space steps back to the left and fades, so it does not show through a translucent Studio.
 */
@Composable
internal fun SmartLayer(
    position: () -> Float,
    open: Boolean,
    resumed: Boolean,
    apps: List<LauncherApp>,
    host: SmartSpaceHost,
    weather: WeatherController,
    media: SmartMediaHost,
    settings: SmartSpaceSettings,
    weatherDetailsRequested: Boolean,
    weatherDetailsOpened: () -> Unit,
    chooseWeather: () -> Unit,
    openStudio: () -> Unit,
    openControlCenter: () -> Unit,
    close: () -> Unit,
    onSwipeProgress: (Float?) -> Unit,
    covered: () -> Float = { 0f },
) {
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                val behind = covered().coerceIn(0f, 1f)
                translationX = (position() - 1f) * size.width - behind * size.width / 6f
                alpha = 1f - behind
            }
            .then(if (!open) Modifier.semantics { hideFromAccessibility() } else Modifier),
    ) {
        val localSelected = media.localSelected
        SmartSpace(
            weather = weather.current, location = weather.effectivePlace?.label, apps = apps, resumed = resumed && open,
            weatherUpdatedAt = weather.updatedAt,
            weatherOffline = weather.unavailable,
            weatherRefreshing = weather.refreshing,
            weatherDetailsRequested = weatherDetailsRequested,
            weatherDetailsOpened = weatherDetailsOpened,
            openBattery = host::openBattery,
            openStorage = host::openStorage,
            openUsageAccess = host::openUsageAccess,
            openDigitalWellbeing = host::openDigitalWellbeing,
            refreshWeather = weather::refresh,
            calendarAllowed = host.calendarAllowed,
            requestCalendar = host::requestCalendar,
            openEvent = host::openEvent,
            openCalendar = host::openCalendar,
            chooseWeather = chooseWeather,
            openMusic = { media.openSource() },
            preferredMusicApp = media.preferredApp,
            connectedMusicApp = media.connectedApp,
            selectMusicApp = media::selectApp,
            onMedia = media::sendKey,
            openSettings = openStudio,
            developerMode = host.developerMode,
            openDeveloper = host::openDeveloper,
            navigationAvailable = host.navigationAvailable,
            openNavigationSettings = openStudio,
            openRecents = host::openRecents,
            openControlCenter = openControlCenter,
            mediaTrack = media.track,
            mediaAccess = media.access,
            localMediaSelected = localSelected,
            beatPermission = host.beatPermission,
            beatEnabled = host.beatEnabled,
            connectPlayback = host::connectPlayback,
            stopPlayback = host::stopPlayback,
            audioSessionId = if (localSelected) media.local.audioSessionId else 0,
            requestBeat = host::toggleBeat,
            requestMediaAccess = host::requestMediaAccess,
            pickAudio = host::pickAudio,
            clearAudio = media.local.track?.let { media.local::clear },
            openApp = host::openApp,
            close = close,
            onSwipeProgress = onSwipeProgress,
            opacity = settings.opacity,
            order = settings.order,
            onOrderChanged = settings::changeOrder,
        )
    }
}
