package com.vendsar.venos.entertainment

import android.appwidget.AppWidgetProviderInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vendsar.venos.appearance.LauncherPalette
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.animateLauncherPalette
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIcons
import com.vendsar.venos.media.YouTubeMusicPackage
import com.vendsar.venos.widgets.AndroidWidgetPicker
import com.vendsar.venos.widgets.HomeWidgetHosting

/**
 * Entertainment Mode's entry and exit. [offset] is 0 when the mode covers Home and 1 when it is gone; while the
 * user drags the system Back gesture, it follows [backProgress].
 */
@Stable
internal class EntertainmentTransition(active: Boolean) {
    val offset = Animatable(if (active) 0f else 1f)
    var backProgress by mutableStateOf<Float?>(null)
        private set

    /** The Back gesture stops just short of closing so the mode stays visible until the gesture commits. */
    fun followBack(progress: Float?) {
        backProgress = progress?.coerceAtMost(.96f)
    }

    fun gestureProgress(closing: Boolean): Float? = backProgress.takeUnless { closing }

    fun coversHome(active: Boolean) = active && offset.value <= 0f

    /** Runs the step for the current state. [closed] is called after the exit animation, never during it. */
    suspend fun run(active: Boolean, closing: Boolean, closed: () -> Unit) {
        val gesture = gestureProgress(closing)
        when {
            closing -> {
                offset.animateTo(1f, tween(ExitMillis, easing = FastOutSlowInEasing))
                // Keep Home and device restoration out of the exit animation.
                backProgress = null
                closed()
            }
            !active -> offset.snapTo(1f)
            gesture != null -> offset.snapTo(gesture)
            else -> offset.animateTo(0f, tween(EnterMillis, easing = FastOutSlowInEasing))
        }
    }

    companion object {
        const val EnterMillis = 420
        const val ExitMillis = 320
    }
}

/** Installed apps Entertainment Mode counts in its statistics. */
internal data class EntertainmentApps(
    val primary: Map<String, LauncherApp>,
    val categories: Map<String, EntertainmentCategory>,
)

@Composable
internal fun rememberEntertainmentApps(apps: List<LauncherApp>, extraPackages: Set<String>): EntertainmentApps {
    val primary = remember(apps) { apps.primaryApps() }
    val categories = remember(primary, extraPackages) { primary.entertainmentCategories(extraPackages) }
    return EntertainmentApps(primary, categories)
}

/** Usage, music, and device-setting loops. Games and music background are followed even outside the mode. */
@Composable
internal fun FollowEntertainment(
    host: EntertainmentHost,
    music: EntertainmentMusic,
    extras: EntertainmentExtras,
    apps: List<LauncherApp>,
    stats: EntertainmentApps,
    resumed: Boolean,
    active: Boolean,
    mediaAccess: Boolean,
) {
    val gamePackages = remember(apps) {
        apps.asSequence().filter { it.profileSerial == null && it.isEntertainmentGame() }
            .map { it.component.packageName }.toSet()
    }
    LaunchedEffect(resumed, active, gamePackages) {
        if (resumed) host.followGames(gamePackages, active)
    }
    val musicPackages = remember(stats.categories) {
        stats.categories.filterValues { it == EntertainmentCategory.Music }.keys
    }
    LaunchedEffect(resumed, active, musicPackages) {
        if (resumed) host.followMusicBackground(musicPackages, active)
    }
    LaunchedEffect(resumed, active, stats.categories) {
        if (resumed && active) host.followEntertainmentUsage(stats.categories.keys)
    }
    LaunchedEffect(resumed, active) {
        if (resumed && active) host.followListening()
    }
    LaunchedEffect(active) { extras.setActive(active) }
    LaunchedEffect(resumed) {
        if (resumed) extras.restoreLegacyDeviceSettings()
    }
    LaunchedEffect(active, resumed, mediaAccess) {
        if (active && resumed) music.follow()
    }
}

/** Activity actions Entertainment Mode needs. */
internal interface EntertainmentActions {
    fun openUsageAccess()
    fun openDigitalWellbeing()
    fun requestMediaAccess()
    /** Opens [app] without returning to Home, so the mode is still there afterwards. */
    fun launch(app: LauncherApp)
}

/**
 * Entertainment Mode over Home. Shown while [active]; while [closing] it blocks touches and Back so the exit
 * animation runs to the end.
 */
@Composable
internal fun EntertainmentLayer(
    transition: EntertainmentTransition,
    active: Boolean,
    closing: Boolean,
    host: EntertainmentHost,
    music: EntertainmentMusic,
    extras: EntertainmentExtras,
    stats: EntertainmentApps,
    originalTheme: LauncherPalette,
    resumed: Boolean,
    apps: List<LauncherApp>,
    icons: LauncherIcons,
    mediaAccess: Boolean,
    widgets: HomeWidgetHosting,
    widgetProviders: List<AppWidgetProviderInfo>,
    packageManager: PackageManager,
    actions: EntertainmentActions,
    exit: () -> Unit,
    /** Opens the app search over the mode. */
    openSearch: () -> Unit,
    /** How far the app search has opened over the mode, from 0 to 1; the mode blurs and rests beneath it. */
    underSearch: () -> Float,
    /** True while that search is open, so Back and touches go to it. */
    searchOpen: Boolean,
) {
    var widgetPicker by rememberSaveable { mutableStateOf(false) }
    if (active) {
        val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val progress = transition.offset.value.coerceIn(0f, 1f)
                val scale = 1f - .085f * progress
                scaleX = scale
                scaleY = scale
                translationX = 48.dp.toPx() * progress * direction
                translationY = 18.dp.toPx() * progress
                alpha = 1f - progress
                shape = RoundedCornerShape(28.dp * progress)
                clip = progress > 0f
                val blur = 24.dp.toPx() * underSearch()
                renderEffect = if (blur > .5f) BlurEffect(blur, blur, TileMode.Clamp) else null
            },
        ) {
            val profile = extras.profile
            val customColor = extras.customColor
            val style = LocalLauncherPalette.current.style
            val targetPalette = remember(originalTheme, profile, customColor, style) {
                entertainmentChromePalette(originalTheme, profile, customColor, style)
            }
            val chromePalette = animateLauncherPalette(targetPalette)
            val musicFallback = if (profile == EntertainmentProfile.Original) originalTheme.copy(style = style) else targetPalette
            val musicPalette = entertainmentPalette(music.playback?.artwork, musicFallback)
            MaterialTheme(colorScheme = darkColorScheme(primary = chromePalette.accent)) {
                CompositionLocalProvider(
                    LocalLauncherPalette provides chromePalette,
                    LocalContentColor provides Color.White,
                ) {
                    EntertainmentMode(
                        originalTheme = originalTheme,
                        extras = extras,
                        resumed = resumed,
                        apps = apps,
                        selectedAppKeys = host.appKeys,
                        lastPlayedGameKey = host.lastGameKey,
                        gameUsage = host.gameUsage,
                        entertainmentUsage = host.entertainmentUsage,
                        statsApps = stats.primary,
                        statsCategories = stats.categories,
                        statsExtraPackages = host.statsExtraPackages,
                        saveStatsExtraPackages = host::saveStatsExtraPackages,
                        listening = host.listening,
                        musicBackground = host.musicBackground,
                        openUsageAccess = actions::openUsageAccess,
                        openDigitalWellbeing = actions::openDigitalWellbeing,
                        saveAppKeys = host::saveAppKeys,
                        icons = icons,
                        music = music.playback,
                        musicPalette = musicPalette,
                        mediaAccess = mediaAccess,
                        canResumeMusic = mediaAccess && Build.VERSION.SDK_INT >= 33 &&
                            apps.any { it.component.packageName == YouTubeMusicPackage },
                        requestMediaAccess = actions::requestMediaAccess,
                        onMedia = music::control,
                        onSeek = music::seek,
                        onQueueAction = music::runQueueAction,
                        removeQueueItem = music::removeQueueItem,
                        selectQueueItem = music::selectQueueItem,
                        openMusic = music::openApp,
                        searchMusic = music::search,
                        openLibrary = music::openLibrary,
                        launch = {
                            if (it.isEntertainmentGame()) host.recordGame(it.key)
                            actions.launch(it)
                        },
                        onExitBackProgress = transition::followBack,
                        exitMode = exit,
                        openSearch = openSearch,
                        covered = searchOpen,
                        musicWidget = if (widgets.added) ({ widgets.Content() }) else null,
                        configureWidget = if (widgetProviders.isNotEmpty()) ({ widgetPicker = true }) else null,
                        removeWidget = if (widgets.added) widgets::remove else null,
                    )
                }
            }
        }
    }
    if (closing) {
        Box(Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        })
    }
    BackHandler(enabled = closing) { }
    if (widgetPicker && active) {
        AndroidWidgetPicker(
            providers = widgetProviders,
            packageManager = packageManager,
            close = { widgetPicker = false },
            choose = {
                widgetPicker = false
                widgets.choose(it)
            },
        )
    }
}
