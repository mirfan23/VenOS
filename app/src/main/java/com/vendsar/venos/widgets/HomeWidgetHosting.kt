package com.vendsar.venos.widgets

import android.app.Activity
import android.os.Build
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.edit

internal class HomeWidgetHosting(
    private val activity: Activity,
    private val preferences: SharedPreferences,
    hostId: Int = 1041,
    private val preferenceKey: String = "android_widget",
    private val bindRequest: Int = 6103,
    private val configureRequest: Int = 6104,
) {
    private val manager = AppWidgetManager.getInstance(activity)
    private val host = AppWidgetHost(activity, hostId)
    private val pendingKey = "${preferenceKey}_pending"
    private var id by mutableIntStateOf(preferences.getInt(preferenceKey, InvalidId))
    private var pending: Int
        get() = preferences.getInt(pendingKey, InvalidId)
        set(value) = preferences.edit { putInt(pendingKey, value) }

    val added: Boolean get() = id != InvalidId

    fun start() = host.startListening()
    fun stop() = host.stopListening()

    fun providers(): List<AppWidgetProviderInfo> {
        return manager.installedProviders.filter { provider ->
            provider.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 &&
                provider.provider.packageName != activity.packageName
        }.sortedBy { it.loadLabel(activity.packageManager).lowercase() }
    }

    @Suppress("DEPRECATION")
    fun choose(info: AppWidgetProviderInfo) {
        cancel()
        val allocated = host.allocateAppWidgetId()
        pending = allocated
        try {
            if (manager.bindAppWidgetIdIfAllowed(allocated, info.profile, info.provider, null)) {
                configure(allocated)
            } else {
                val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, allocated)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
                activity.startActivityForResult(intent, bindRequest)
            }
        } catch (_: RuntimeException) {
            cancel()
            Toast.makeText(activity, "Widget ini belum dapat ditambahkan.", Toast.LENGTH_SHORT).show()
        }
    }

    fun handleResult(request: Int, result: Int): Boolean {
        if (request != bindRequest && request != configureRequest) return false
        val widget = pending
        if (widget == InvalidId) return true
        if (result != Activity.RESULT_OK) {
            cancel()
        } else if (request == bindRequest) {
            configure(widget)
        } else {
            save(widget)
        }
        return true
    }

    private fun configure(widget: Int) {
        val info = manager.getAppWidgetInfo(widget)
        if (info == null) {
            cancel()
            return
        }
        if (info.configure == null) {
            save(widget)
            return
        }
        try {
            host.startAppWidgetConfigureActivityForResult(activity, widget, 0, configureRequest, null)
        } catch (_: RuntimeException) {
            cancel()
            Toast.makeText(activity, "Pengaturan widget tidak dapat dibuka.", Toast.LENGTH_SHORT).show()
        }
    }

    fun remove() {
        val old = id
        preferences.edit { remove(preferenceKey) }
        id = InvalidId
        if (old != InvalidId) host.deleteAppWidgetId(old)
    }

    private fun cancel() {
        val widget = pending
        pending = InvalidId
        if (widget != InvalidId) host.deleteAppWidgetId(widget)
    }

    private fun save(widget: Int) {
        val old = id
        preferences.edit {
            putInt(preferenceKey, widget)
            remove(pendingKey)
        }
        id = widget
        if (old != InvalidId && old != widget) host.deleteAppWidgetId(old)
    }

    @Composable
    fun Content() {
        val widget = id
        val info = if (widget == InvalidId) null else manager.getAppWidgetInfo(widget)
        if (info != null) {
            key(widget) {
                AndroidView(
                    factory = { context ->
                        host.createView(context, widget, info).also { view ->
                            val density = context.resources.displayMetrics.density
                            val width = context.resources.configuration.screenWidthDp - 44
                            val height = (info.minHeight / density).toInt().coerceIn(56, 148)
                            view.updateAppWidgetSize(null, width, height, width, height)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(
                        min = (info.minHeight / activity.resources.displayMetrics.density).toInt().coerceIn(56, 148).dp,
                        max = 148.dp,
                    ),
                )
            }
        }
    }

    private companion object {
        const val InvalidId = AppWidgetManager.INVALID_APPWIDGET_ID
    }
}

@Composable
internal fun AndroidWidgetPicker(
    providers: List<AppWidgetProviderInfo>,
    packageManager: android.content.pm.PackageManager,
    close: () -> Unit,
    choose: (AppWidgetProviderInfo) -> Unit,
    compact: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (compact) "Pilih widget" else "Widget Android") },
        text = {
            Column {
                if (providers.isEmpty()) Text("Belum ada widget dari aplikasi lain.")
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(providers, key = { it.provider.flattenToString() }) { provider ->
                        val label = remember(provider, packageManager) { provider.loadLabel(packageManager) }
                        if (compact) {
                            Box(Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(label, style = MaterialTheme.typography.titleSmall)
                                    AndroidWidgetPreview(provider, label, compact = true)
                                }
                                Box(Modifier.matchParentSize().clickable(onClickLabel = "Tambahkan $label") {
                                    choose(provider)
                                })
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = .10f))
                        } else {
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Box {
                                    Column(
                                        Modifier.fillMaxWidth().padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        AndroidWidgetPreview(provider, label)
                                        Text(label, style = MaterialTheme.typography.titleSmall)
                                    }
                                    Box(Modifier.matchParentSize().clickable(onClickLabel = "Tambahkan $label") {
                                        choose(provider)
                                    })
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Tutup") } },
    )
}

@Composable
private fun AndroidWidgetPreview(provider: AppWidgetProviderInfo, label: String, compact: Boolean = false) {
    val context = LocalContext.current
    val image = remember(provider, context) {
        runCatching { provider.loadPreviewImage(context, 0) }.getOrNull()
    }
    val generated = remember(provider, context) {
        if (Build.VERSION.SDK_INT >= 35) {
            runCatching {
                AppWidgetManager.getInstance(context).getWidgetPreview(
                    provider.provider, provider.profile, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                )
            }.getOrNull()
        } else null
    }
    Box(
        Modifier.fillMaxWidth().height(if (compact) 72.dp else 92.dp).clip(RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier.matchParentSize(),
            factory = { viewContext ->
                val frame = FrameLayout(viewContext)
                val remote = generated ?: if (Build.VERSION.SDK_INT >= 31 && provider.previewLayout != 0) {
                    RemoteViews(provider.provider.packageName, provider.previewLayout)
                } else null
                val preview = remote?.let { runCatching { it.apply(viewContext, frame) }.getOrNull() }
                val view = preview ?: ImageView(viewContext).apply {
                    scaleType = if (image == null) ImageView.ScaleType.CENTER_INSIDE else ImageView.ScaleType.FIT_CENTER
                    setImageDrawable(image ?: runCatching { provider.loadIcon(viewContext, 0) }.getOrNull())
                }
                frame.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                frame.contentDescription = if (preview != null || image != null) "Pratinjau $label" else "Ikon $label"
                frame
            },
        )
    }
}
