package com.vendsar.venos.widgets

import android.graphics.drawable.GradientDrawable
import android.media.session.MediaController
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import com.vendsar.venos.R
import com.vendsar.venos.VenOSWidget
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.GlassStyle
import com.vendsar.venos.appearance.inset
import com.vendsar.venos.appearance.edgeStops
import com.vendsar.venos.appearance.rim
import com.vendsar.venos.appearance.sheen
import com.vendsar.venos.appearance.widgetSurface
import com.vendsar.venos.home.AllSummarySections
import com.vendsar.venos.home.SummarySection
import com.vendsar.venos.media.SmartTrack
import com.vendsar.venos.media.track
import com.vendsar.venos.weather.CurrentWeather

@Composable
internal fun HomeDeviceWidget(
    weather: CurrentWeather?,
    location: String?,
    track: SmartTrack?,
    session: MediaController?,
    active: Boolean,
    openWeather: () -> Unit,
    openMedia: () -> Unit,
    refresh: () -> Unit,
    mediaControl: (Int) -> Unit,
    modifier: Modifier = Modifier,
    sections: Set<SummarySection> = AllSummarySections,
) {
    val palette = LocalLauncherPalette.current
    var refreshCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            refreshCount++
            delay(30_000)
        }
    }

    AndroidView(
        factory = { context -> VenOSWidget.render(context, weather, location, session, track).apply(context, null) },
        modifier = modifier,
        update = { view ->
            // Reading the counter here refreshes battery and storage without rebuilding the Home layout.
            refreshCount
            VenOSWidget.render(view.context, weather, location, session, track).reapply(view.context, view)
            val glass = palette.style != GlassStyle.Default
            val stroke = palette.style.rim ?: lerp(palette.panel, palette.accent, .26f)
            // In the glass styles the cards are light panes over the translucent widget, tinted when they show news.
            val tinted = if (glass) palette.accent.copy(alpha = .16f) else lerp(palette.panel, palette.accent, .13f)
            view.findViewById<View>(R.id.widget_surface)
                .setHomeWidgetBackground(palette.widgetSurface, stroke, 22, palette.style, pane = true)
            view.findViewById<View>(R.id.widget_weather_card).setHomeWidgetBackground(tinted, stroke, 15, palette.style)
            view.findViewById<View>(R.id.widget_media_card).setHomeWidgetBackground(
                if (track?.playing == true) tinted else palette.inset,
                stroke, 15, palette.style,
            )
            for (card in listOf(R.id.widget_battery_card, R.id.widget_ram_card, R.id.widget_storage_card)) {
                view.findViewById<View>(card).setHomeWidgetBackground(palette.inset, stroke, 15, palette.style)
            }
            for (icon in listOf(R.id.widget_weather_icon, R.id.widget_refresh, R.id.widget_toggle)) {
                view.findViewById<ImageView>(icon).setColorFilter(palette.accent.toArgb())
            }
            // Only the chosen parts show, and the first of them sits at the top without the gap above it.
            val parts = listOf(
                SummarySection.Weather to R.id.widget_weather_card,
                SummarySection.Media to R.id.widget_media_card,
                SummarySection.Device to R.id.widget_stats,
            )
            val first = parts.firstOrNull { it.first in sections }?.first
            for ((section, id) in parts) {
                val part = view.findViewById<View>(id)
                part.visibility = if (section in sections) View.VISIBLE else View.GONE
                (part.layoutParams as? ViewGroup.MarginLayoutParams)?.let { params ->
                    val top = if (section == first) 0 else view.resources.getDimensionPixelSize(R.dimen.venos_summary_section_gap)
                    if (params.topMargin != top) {
                        params.topMargin = top
                        part.layoutParams = params
                    }
                }
            }
            view.findViewById<View>(R.id.widget_weather_card).setOnClickListener { openWeather() }
            view.findViewById<View>(R.id.widget_media_header).setOnClickListener { openMedia() }
            view.findViewById<View>(R.id.widget_refresh).setOnClickListener {
                refreshCount++
                refresh()
            }
            view.findViewById<View>(R.id.widget_previous).setOnClickListener {
                mediaControl(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }
            view.findViewById<View>(R.id.widget_toggle).setOnClickListener {
                mediaControl(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }
            view.findViewById<View>(R.id.widget_next).setOnClickListener {
                mediaControl(KeyEvent.KEYCODE_MEDIA_NEXT)
            }
        },
    )
}


/**
 * A rounded background with a 1 dp edge. In the glass styles of [style] the edge is the gradient of glass
 * instead of [stroke], and a [pane] also gets the light along its top, so the widget reads as glass, not flat.
 */
internal fun View.setHomeWidgetBackground(
    fill: Color,
    stroke: Color,
    radiusDp: Int,
    style: GlassStyle = GlassStyle.Default,
    pane: Boolean = false,
) {
    val density = resources.displayMetrics.density
    val edgeWidth = density.roundToInt().coerceAtLeast(1)
    val edge = style.edgeStops
    val drawable = if (edge != null) {
        GlassPaneDrawable(fill, radiusDp * density, edgeWidth.toFloat(), edge, if (pane) style.sheen else 0f)
    } else GradientDrawable().apply {
        cornerRadius = radiusDp * density
        setColor(fill.toArgb())
        setStroke(edgeWidth, stroke.toArgb())
    }
    // Keep the XML spacing when replacing the background drawable.
    val start = paddingStart
    val top = paddingTop
    val end = paddingEnd
    val bottom = paddingBottom
    background = drawable
    setPaddingRelative(start, top, end, bottom)
}
