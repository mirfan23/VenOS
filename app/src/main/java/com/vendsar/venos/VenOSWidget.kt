package com.vendsar.venos

import android.app.ActivityManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.session.MediaController
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.text.format.Formatter
import android.view.KeyEvent
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.vendsar.venos.appearance.WeatherEffect
import com.vendsar.venos.media.SmartTrack
import com.vendsar.venos.media.activeMediaController
import com.vendsar.venos.media.mediaAccessAllowed
import com.vendsar.venos.media.musicLaunchIntent
import com.vendsar.venos.media.playInactiveMedia
import com.vendsar.venos.media.preferredMediaPackage
import com.vendsar.venos.media.sendTransportKey
import com.vendsar.venos.media.track
import com.vendsar.venos.weather.CurrentWeather
import com.vendsar.venos.weather.WeatherPlace
import com.vendsar.venos.weather.forecastWeather

internal fun Context.widgetPreferences() = getSharedPreferences("venos_widget", Context.MODE_PRIVATE)

internal fun Context.widgetWeatherPlace(): WeatherPlace? = WeatherPlace.decode(
    widgetPreferences().getString("weather_place", null)
        ?: getSharedPreferences("launcher", Context.MODE_PRIVATE).getString("weather_place", null),
)

class VenOSWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        update(context)
        WidgetWeatherRefresh.schedule(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Refresh -> {
                update(context)
                WidgetWeatherRefresh.schedule(context)
            }
            Previous, Toggle, Next -> {
                val session = context.activeMediaController()
                if (session == null) {
                    if (intent.action == Toggle) context.playInactiveMedia()
                    return
                }
                val key = when (intent.action) {
                    Previous -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                    Next -> KeyEvent.KEYCODE_MEDIA_NEXT
                    else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                }
                runCatching { session.sendTransportKey(key) }
                update(context)
            }
        }
    }

    companion object {
        private const val Refresh = "com.vendsar.venos.widget.REFRESH"
        private const val Previous = "com.vendsar.venos.widget.PREVIOUS"
        private const val Toggle = "com.vendsar.venos.widget.TOGGLE"
        private const val Next = "com.vendsar.venos.widget.NEXT"

        fun requestPin(context: Context) {
            context.getSystemService(AppWidgetManager::class.java)
                .requestPinAppWidget(ComponentName(context, VenOSWidget::class.java), null, null)
        }

        fun update(context: Context) {
            val manager = context.getSystemService(AppWidgetManager::class.java)
            val provider = ComponentName(context, VenOSWidget::class.java)
            if (manager.getAppWidgetIds(provider).isEmpty()) return
            manager.updateAppWidget(provider, render(context))
        }

        internal fun render(
            context: Context,
            weather: CurrentWeather? = null,
            location: String? = null,
            session: MediaController? = context.activeMediaController(),
            track: SmartTrack? = session?.track(),
        ): RemoteViews {
            val battery = context.getSystemService(BatteryManager::class.java)
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 }
            val ram = ActivityManager.MemoryInfo().also {
                context.getSystemService(ActivityManager::class.java).getMemoryInfo(it)
            }
            val free = StatFs(Environment.getDataDirectory().absolutePath).availableBytes
            val usedRam = Formatter.formatShortFileSize(context, (ram.totalMem - ram.availMem).coerceAtLeast(0))
            val totalRam = Formatter.formatShortFileSize(context, ram.totalMem)
            val open = activityClick(context, Intent(context, WidgetSettingsActivity::class.java))
            val preferred = context.preferredMediaPackage
            val weatherApp = context.packageManager.getLaunchIntentForPackage("com.miui.weather2")
            val mediaAccess = context.mediaAccessAllowed()
            val musicApp = context.musicLaunchIntent(session)
            val views = RemoteViews(context.packageName, R.layout.venos_widget)
            val weatherSummary = when {
                weather != null -> listOfNotNull("${weather.temperature.roundToInt()}°", weather.description(context), location, weather.source)
                    .joinToString(" · ")
                location != null -> context.getString(R.string.ui_weather_location_unavailable, location)
                else -> context.widgetPreferences().getString("weather_summary", null)
                    ?: context.widgetWeatherPlace()?.let { context.getString(R.string.ui_weather_location_unavailable, it.label) }
                    ?: context.getString(R.string.ui_weather_pick_location)
            }
            views.setTextViewText(R.id.widget_weather, weatherSummary)
            views.setTextViewText(R.id.widget_media, track?.title ?: if (mediaAccess) {
                if (preferred != null && session == null) context.getString(R.string.ui_media_source_inactive) else context.getString(R.string.ui_media_empty)
            } else context.getString(R.string.ui_media_permission))
            val artist = track?.artist?.takeIf(String::isNotBlank)
            views.setTextViewText(R.id.widget_artist, artist.orEmpty())
            views.setViewVisibility(R.id.widget_artist, if (artist == null) View.GONE else View.VISIBLE)
            views.setContentDescription(R.id.widget_toggle, if (track?.playing == true) context.getString(R.string.ui_pause) else context.getString(R.string.ui_play))
            views.setTextViewText(R.id.widget_battery, battery?.let { "$it%" } ?: "—")
            views.setTextViewText(R.id.widget_ram, "$usedRam / $totalRam")
            views.setTextViewText(R.id.widget_storage, Formatter.formatShortFileSize(context, free))
            val weatherCode = context.widgetPreferences().getInt("weather_code", -1)
            val displayWeather = weather ?: CurrentWeather(0.0, weatherCode, true)
            val weatherIcon = when (displayWeather.effect) {
                WeatherEffect.Clear -> if (displayWeather.daylight) R.drawable.ss_sun else R.drawable.ss_cloud
                WeatherEffect.Rain, WeatherEffect.Storm -> R.drawable.ss_rain
                else -> R.drawable.ss_cloud
            }
            views.setImageViewResource(R.id.widget_weather_icon, weatherIcon)
            views.setOnClickPendingIntent(R.id.widget_weather_card, weatherApp?.let { activityClick(context, it) } ?: open)
            views.setOnClickPendingIntent(
                R.id.widget_media_header,
                musicApp?.let { activityClick(context, it) } ?: session?.sessionActivity ?: open,
            )
            for ((id, action) in listOf(
                R.id.widget_battery_card to Settings.ACTION_BATTERY_SAVER_SETTINGS,
                R.id.widget_ram_card to Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,
                R.id.widget_storage_card to Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
            )) {
                val settings = Intent(action)
                val target = if (settings.resolveActivity(context.packageManager) != null) {
                    settings
                } else Intent(Settings.ACTION_SETTINGS)
                views.setOnClickPendingIntent(id, activityClick(context, target))
            }
            for ((index, control) in listOf(
                R.id.widget_refresh to Refresh, R.id.widget_previous to Previous,
                R.id.widget_toggle to Toggle, R.id.widget_next to Next,
            ).withIndex()) {
                val (id, action) = control
                val pending = PendingIntent.getBroadcast(context, index, Intent(context, VenOSWidget::class.java).setAction(action),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                views.setOnClickPendingIntent(id, if (id != R.id.widget_refresh && !mediaAccess) open else pending)
            }
            return views
        }

        private fun activityClick(context: Context, intent: Intent): PendingIntent =
            PendingIntent.getActivity(
                context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}

class WidgetWeatherRefresh : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val place = widgetWeatherPlace() ?: return false
        work = CoroutineScope(Dispatchers.Main).launch {
            val weather = withContext(Dispatchers.IO) { runCatching { forecastWeather(place) } }.getOrNull()
            if (weather != null && widgetWeatherPlace() == place) {
                widgetPreferences().edit().putString("weather_summary",
                    "${weather.temperature.roundToInt()}° · ${weather.description(this@WidgetWeatherRefresh)} · ${place.label} · ${weather.source}").putInt("weather_code", weather.code).apply()
            }
            VenOSWidget.update(this@WidgetWeatherRefresh)
            jobFinished(params, weather == null)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }

    companion object {
        fun schedule(context: Context) {
            if (context.widgetWeatherPlace() == null) return
            context.getSystemService(JobScheduler::class.java).schedule(
                JobInfo.Builder(32, ComponentName(context, WidgetWeatherRefresh::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build(),
            )
        }
    }
}
