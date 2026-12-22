package com.vendsar.venos.studio

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vendsar.venos.R
import com.vendsar.venos.VenosLanguage
import com.vendsar.venos.appearance.AdaptiveMode
import com.vendsar.venos.appearance.LauncherPalette
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.sheet
import com.vendsar.venos.appearance.GlassStyle
import com.vendsar.venos.appearance.WeatherEffect
import com.vendsar.venos.drawer.drawerEdgeSwipe
import com.vendsar.venos.home.HomeAction
import com.vendsar.venos.home.SwipeDirection
import com.vendsar.venos.navigation.NavigationConsentDialog
import com.vendsar.venos.navigation.NavigationSettingsHost
import com.vendsar.venos.navigation.rememberNavigationSettingsState
import com.vendsar.venos.weather.CurrentWeather
import com.vendsar.venos.weather.WeatherPlace

// Each Studio page reads only its own slice. MainActivity implements all of them through one adapter for
// now; the state holders planned in docs/MAINACTIVITY_SPLIT.md take over their slice one by one.

internal interface StudioWidgetSettings {
    val androidWidgetAdded: Boolean
    fun removeAndroidWidget()
    val showQuickControls: Boolean
    fun setShowQuickControls(show: Boolean)
}

internal interface StudioBackupSettings {
    val backupBusy: Boolean
    fun startBackupExport()
    fun startBackupImport()
}

internal interface StudioPanelSettings {
    val closeDrawerOnShortUp: Boolean
    fun setCloseDrawerOnShortUp(enabled: Boolean)
    val drawerOpacity: Float
    fun updateDrawerOpacity(value: Float)
    fun saveDrawerOpacity()
    val smartOpacity: Float
    fun updateSmartOpacity(value: Float)
    fun saveSmartOpacity()
    val themeMode: AdaptiveMode
    val customTheme: Int?
    val wallpaperReference: Boolean
    fun selectThemeMode(mode: AdaptiveMode)
    fun setCustomTheme(color: Int)
    fun importThemeImage()
    fun clearThemeImage()
    val glassStyle: GlassStyle
    fun selectGlassStyle(style: GlassStyle)
}

internal interface StudioLayoutSettings {
    val compactHomeClock: Boolean
    fun setCompactHomeClock(enabled: Boolean)
    val homeSearchPill: Boolean
    fun setHomeSearchPill(show: Boolean)
    val showHomeSummary: Boolean
    fun setShowHomeSummary(show: Boolean)
    val autoHideDock: Boolean
    fun updateDockAutoHide(enabled: Boolean)
    val gridColumns: Int
    fun changeGridColumns(columns: Int)
    val canCleanUpShortcuts: Boolean
    fun cleanUpShortcuts()
}

internal interface StudioAtmosphereSettings {
    val automaticWeather: Boolean
    val locationAllowed: Boolean
    val weatherPlace: WeatherPlace?
    val effectiveWeatherPlace: WeatherPlace?
    val weatherUnavailable: Boolean
    val weather: CurrentWeather?
    val atmospherePreview: WeatherEffect?
    fun requestAutomaticWeather()
    fun disableAutomaticWeather()
    fun updateWeatherPlace(place: WeatherPlace?)
    fun updateAtmospherePreview(effect: WeatherEffect?)
}

internal interface StudioGestureSettings {
    val gestures: Map<SwipeDirection, HomeAction>
    fun setGesture(direction: SwipeDirection, action: HomeAction)
}

internal interface StudioSystemSettings : NavigationSettingsHost {
    fun applyLanguage(language: VenosLanguage)
    val defaultLauncher: String
    fun requestHome()
    val fullscreen: Boolean
    fun setFullscreen(enabled: Boolean)
}

internal interface StudioSettingsHost :
    StudioWidgetSettings, StudioBackupSettings, StudioPanelSettings, StudioLayoutSettings,
    StudioAtmosphereSettings, StudioGestureSettings, StudioSystemSettings {
    val palette: LauncherPalette
    val occupiedHomeSlots: Int
}

@Composable
internal fun StudioSettings(
    host: StudioSettingsHost,
    chooseCity: () -> Unit,
    chooseAndroidWidget: () -> Unit,
    section: StudioSection?,
    selectSection: (StudioSection?) -> Unit,
    previewTarget: (StudioPreviewTarget) -> Unit,
    close: () -> Unit,
    onEdgeProgress: (Float?) -> Unit,
    overHome: Boolean = false,
    homePageControls: (@Composable () -> Unit)? = null,
) {
    BackHandler(enabled = section != null) { selectSection(null) }
    val navigation = rememberNavigationSettingsState()
    val palette = LocalLauncherPalette.current
    Surface(
        modifier = Modifier.fillMaxSize().then(
            if (overHome) Modifier else Modifier.drawerEdgeSwipe(
                { if (section != null) selectSection(null) else close() }, onEdgeProgress = onEdgeProgress,
            ),
        ),
        color = palette.sheet(),
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        val overviewScroll = rememberLazyListState()
        val insets = if (overHome &&
            LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE
        ) {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
        } else WindowInsets.safeDrawing
        Column(Modifier.fillMaxSize().windowInsetsPadding(insets).padding(horizontal = 16.dp, vertical = 4.dp)) {
            StudioHeader(section, overHome, back = { selectSection(null) }, close = close)
            AnimatedContent(
                targetState = section,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    val direction = if (targetState == null) -1 else 1
                    (fadeIn(tween(200)) + slideInHorizontally(tween(240)) { direction * it / 6 })
                        .togetherWith(fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { -direction * it / 9 })
                },
                label = "Halaman Studio",
            ) { page ->
                val sectionScroll = rememberLazyListState()
                Column(Modifier.fillMaxSize()) {
                    if (overHome && page == null) {
                        Text(stringResource(R.string.studio_edit_hint),
                            style = MaterialTheme.typography.bodySmall, color = palette.accent)
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f).then(
                            if (page == null) Modifier.testTag("studio-overview-list") else Modifier,
                        ),
                        state = if (page == null) overviewScroll else sectionScroll,
                        contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (page) {
                            null -> {
                                if (!overHome) item("preview") {
                                    StudioPreview(
                                        host.gridColumns, host.occupiedHomeSlots,
                                        host.drawerOpacity, host.showHomeSummary, host.smartOpacity,
                                    )
                                }
                                item("sections") { StudioSections(selectSection, compact = overHome) }
                                if (homePageControls != null) item("home-pages") { homePageControls() }
                            }
                            StudioSection.Widgets -> studioWidgetItems(host, chooseAndroidWidget, previewTarget)
                            StudioSection.Backup -> studioBackupItems(host)
                            StudioSection.Panels -> studioPanelItems(host, host.palette, previewTarget)
                            StudioSection.Layout -> studioLayoutItems(host, previewTarget)
                            StudioSection.Atmosphere -> studioAtmosphereItems(host, chooseCity)
                            StudioSection.Gestures -> studioGestureItems(host)
                            StudioSection.System -> studioSystemItems(host, navigation)
                        }
                    }
                }
            }
        }
    }
    NavigationConsentDialog(host, navigation)
}
