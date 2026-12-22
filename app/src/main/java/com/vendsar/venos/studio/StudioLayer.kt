package com.vendsar.venos.studio

import com.vendsar.venos.home.HomeEditDone
import com.vendsar.venos.home.HomeEditPanel
import com.vendsar.venos.appearance.glassBorder
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.floatingSheet
import com.vendsar.venos.R
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.BackHandler
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vendsar.venos.home.HomeEditBoard
import com.vendsar.venos.home.HomeEditRemoveTarget
import com.vendsar.venos.home.HomeEditTools
import com.vendsar.venos.home.HomeLayoutStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Where the user is inside Studio: the open section and preview (kept across process death), where Studio was
 * opened from, the Home editor's panels, and the finger position of a pinch or edge swipe.
 */
@Stable
internal class StudioNavigation(section: StudioSection? = null, preview: StudioPreviewTarget? = null) {
    var section by mutableStateOf(section)
        private set
    var preview by mutableStateOf(preview)
        private set
    /** Studio's position while a gesture moves it: 0 closed, 1 open. Null when no gesture is active. */
    var drag by mutableStateOf<Float?>(null)
        private set
    var fromSmart by mutableStateOf(false)
        private set
    var overHome by mutableStateOf(false)
        private set
    var homeSettingsExpanded by mutableStateOf(false)
        private set
    var homePagesExpanded by mutableStateOf(false)
        private set

    /** Resets Studio for a new opening. The caller switches the screen. */
    fun prepareOpen(fromSmart: Boolean, overHome: Boolean) {
        this.fromSmart = fromSmart
        this.overHome = overHome
        homeSettingsExpanded = false
        homePagesExpanded = false
        section = null
        preview = null
    }

    /** A pinch on Home opens the compact editor over it; [progress] is null when the pinch ends. */
    fun followPinch(progress: Float?) {
        if (progress != null && drag == null) {
            overHome = true
            homeSettingsExpanded = false
            homePagesExpanded = false
        }
        drag = progress
    }

    /** The edge swipe that closes full Studio; [distance] is the share of the width, null when it ends. */
    fun followEdge(distance: Float?) {
        drag = distance?.takeIf { it > 0f }?.let { 1f - it.coerceIn(0f, 1f) }
    }

    fun selectSection(section: StudioSection?) {
        this.section = section
    }

    fun showPreview(target: StudioPreviewTarget?) {
        preview = target
    }

    fun toggleHomePages() {
        homePagesExpanded = !homePagesExpanded
    }

    fun expandHomeSettings() {
        section = null
        homeSettingsExpanded = true
    }

    fun collapseHomeSettings() {
        homeSettingsExpanded = false
    }

    /** Steps back inside open Studio. Returns false when Studio itself should close. */
    fun back(): Boolean = when {
        preview != null -> { preview = null; true }
        overHome && homeSettingsExpanded -> { homeSettingsExpanded = false; true }
        overHome && homePagesExpanded -> { homePagesExpanded = false; true }
        else -> false
    }

    companion object {
        val Saver: Saver<StudioNavigation, Any> = listSaver(
            save = { listOf(it.section?.name, it.preview?.name) },
            restore = { saved ->
                StudioNavigation(
                    saved[0]?.let(StudioSection::valueOf),
                    saved[1]?.let(StudioPreviewTarget::valueOf),
                )
            },
        )
    }
}

@Composable
internal fun rememberStudioNavigation(): StudioNavigation = rememberSaveable(saver = StudioNavigation.Saver) { StudioNavigation() }

/** Home page actions for the editor's page strip. */
internal class StudioPageControls(
    val layout: HomeLayoutStore,
    val pager: PagerState,
    val scope: CoroutineScope,
    val choose: (Int) -> Unit,
    val removed: (String) -> Unit,
)

/**
 * Studio's controls: the Home editor tools and panel when opened over Home, otherwise full-screen Studio that
 * slides in from the side. [position] is read while drawing.
 */
@Composable
internal fun BoxScope.StudioLayer(
    navigation: StudioNavigation,
    position: () -> Float,
    open: Boolean,
    overHome: Boolean,
    visible: Boolean,
    editingHome: Boolean,
    editBoard: HomeEditBoard,
    pages: StudioPageControls,
    host: StudioSettingsHost,
    chooseCity: () -> Unit,
    chooseAndroidWidget: () -> Unit,
    close: () -> Unit,
) {
    if (overHome) {
        var effectsOpen by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(editingHome) { if (!editingHome) effectsOpen = false }
        BackHandler(enabled = effectsOpen) { effectsOpen = false }
        val context = LocalContext.current
        val wallpaperTitle = stringResource(R.string.home_edit_choose_wallpaper)
        val pageTools: @Composable (Boolean) -> Unit = { compact ->
            val layout = pages.layout
            StudioHomePages(
                pages = layout.pages,
                selected = layout.pageIndex,
                primaryPageId = layout.primaryPageId,
                makePrimary = layout::setPrimaryPage,
                columns = layout.columns,
                rows = layout.rows,
                folders = layout.folders,
                widgets = layout.widgets,
                board = editBoard.takeIf { editingHome },
                choose = pages.choose,
                add = {
                    layout.addPage(java.util.UUID.randomUUID().toString())?.let { index ->
                        pages.scope.launch {
                            withFrameNanos { }
                            pages.pager.animateScrollToPage(index)
                        }
                    }
                },
                remove = { id ->
                    layout.removePage(id)?.let { next ->
                        pages.removed(id)
                        pages.pager.requestScrollToPage(next)
                    }
                },
                compact = compact,
                reorder = { offset ->
                    layout.moveCurrentPage(offset)?.let { pages.pager.requestScrollToPage(it) }
                },
            )
        }
        AnimatedVisibility(
            visible = !navigation.homeSettingsExpanded,
            modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(12.dp)
                .graphicsLayer {
                    val progress = position()
                    translationY = (1f - progress) * (size.height + 36.dp.toPx())
                    alpha = progress
                },
            enter = fadeIn(tween(180)), exit = fadeOut(tween(140)),
        ) {
            HomeEditTools(
                modifier = Modifier,
                panel = when {
                    effectsOpen -> HomeEditPanel.Effects
                    navigation.homePagesExpanded -> HomeEditPanel.Pages
                    else -> null
                },
                onWallpaper = {
                    // Opens the system's wallpaper picker, as HyperOS opens its Themes app.
                    runCatching {
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), wallpaperTitle))
                    }
                },
                onEffects = {
                    if (navigation.homePagesExpanded) navigation.toggleHomePages()
                    effectsOpen = !effectsOpen
                },
                onWidgets = chooseAndroidWidget,
                onPages = {
                    effectsOpen = false
                    navigation.toggleHomePages()
                },
                onStudio = {
                    effectsOpen = false
                    navigation.expandHomeSettings()
                },
                pages = { pageTools(true) },
                effects = { HomeEffectsPanel(host) },
            )
        }
        AnimatedVisibility(
            visible = !navigation.homeSettingsExpanded,
            modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(top = 6.dp, end = 16.dp)
                .graphicsLayer { alpha = position() },
            enter = fadeIn(tween(180)), exit = fadeOut(tween(140)),
        ) {
            HomeEditDone(Modifier, onDone = close)
        }
        AnimatedVisibility(
            visible = navigation.homeSettingsExpanded,
            enter = fadeIn(tween(180)), exit = fadeOut(tween(140)),
        ) {
            StudioHomePanel(position) {
                StudioSettings(
                    host = host,
                    chooseCity = chooseCity,
                    chooseAndroidWidget = chooseAndroidWidget,
                    section = navigation.section,
                    selectSection = navigation::selectSection,
                    previewTarget = navigation::showPreview,
                    close = navigation::collapseHomeSettings,
                    onEdgeProgress = {},
                    overHome = true,
                    homePageControls = { pageTools(false) },
                )
            }
        }
        HomeEditRemoveTarget(
            editBoard,
            Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 10.dp),
            ready = editingHome,
        )
    } else if (visible) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val progress = position()
                translationX = (1f - progress) * size.width
                alpha = .6f + .4f * progress
            }.then(if (!open) Modifier.semantics { hideFromAccessibility() } else Modifier),
        ) {
            StudioSettings(
                host = host,
                chooseCity = chooseCity,
                chooseAndroidWidget = chooseAndroidWidget,
                section = navigation.section,
                selectSection = navigation::selectSection,
                previewTarget = navigation::showPreview,
                close = close,
                onEdgeProgress = navigation::followEdge,
            )
        }
    }
}

/** The bar that returns from a Drawer or Smart Space preview to Studio. */
@Composable
internal fun StudioPreviewLayer(preview: StudioPreviewTarget?, navigation: StudioNavigation) {
    AnimatedContent(
        targetState = preview,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
        label = "Overlay pratinjau Studio",
    ) { target ->
        if (target != null) StudioPreviewOverlay(target) { navigation.showPreview(null) }
    }
}

/** The Effects sheet of edit mode: the glass style of VenOS panels. */
@Composable
private fun HomeEffectsPanel(host: StudioSettingsHost) {
    val palette = LocalLauncherPalette.current
    Surface(
        modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth().keepStudioSurfaceTouches(),
        shape = RoundedCornerShape(24.dp),
        color = palette.floatingSheet(palette.panel.copy(alpha = .96f)),
        border = glassBorder(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.glass_style_title), color = Color.White, style = MaterialTheme.typography.titleSmall)
            GlassStylePicker(host.palette, host.glassStyle, host::selectGlassStyle)
        }
    }
}

