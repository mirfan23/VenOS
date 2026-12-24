package com.vendsar.venos.widgets

import androidx.compose.ui.res.stringResource
import com.vendsar.venos.R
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import android.appwidget.AppWidgetHostView
import kotlinx.coroutines.delay
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.edit
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.floatingSheet
import com.vendsar.venos.appearance.glassBorder
import com.vendsar.venos.appearance.glassInset
import kotlinx.coroutines.launch
import com.vendsar.venos.home.FolderSpan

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

    /**
     * Set by Home: the host then keeps any number of widgets, which Home places itself. Each new widget is
     * handed over once bound and set up, instead of replacing the single one stored under [preferenceKey].
     */
    var onAdded: ((Int) -> Unit)? = null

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
            Toast.makeText(activity, R.string.widget_cannot_add, Toast.LENGTH_SHORT).show()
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
            Toast.makeText(activity, R.string.widget_settings_failed, Toast.LENGTH_SHORT).show()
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
        onAdded?.let { added ->
            preferences.edit { remove(pendingKey) }
            added(widget)
            return
        }
        val old = id
        preferences.edit {
            putInt(preferenceKey, widget)
            remove(pendingKey)
        }
        id = widget
        if (old != InvalidId && old != widget) host.deleteAppWidgetId(old)
    }

    /** Deletes a widget Home no longer shows. */
    fun delete(widget: Int) {
        if (widget != InvalidId) host.deleteAppWidgetId(widget)
    }

    /** Deletes bound widgets that are neither in [used] nor being set up, such as ones left by an Undo cut short. */
    fun keepOnly(used: Set<Int>) {
        val pendingWidget = pending
        host.appWidgetIds.filter { it !in used && it != pendingWidget }.forEach(host::deleteAppWidgetId)
    }

    /** The cells the widget asks for, at most as wide as the grid, or null when it is gone. */
    fun spanOf(widget: Int, columns: Int): Pair<Int, Int>? {
        val info = manager.getAppWidgetInfo(widget) ?: return null
        val (width, height) = info.cellSize(activity.resources.displayMetrics.density)
        return width.coerceAtMost(columns) to height
    }

    /** The name of the app the widget comes from, such as "Muslim Pro", which says more than the widget's own name. */
    fun labelOf(widget: Int): String? {
        val info = manager.getAppWidgetInfo(widget) ?: return null
        val packages = activity.packageManager
        return runCatching {
            packages.getApplicationLabel(packages.getApplicationInfo(info.provider.packageName, 0)).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: info.loadLabel(packages)?.takeIf { it.isNotBlank() }
    }

    /**
     * The smallest cells the widget's own layout allows, from its minimum resize size. Any widget may grow up
     * to the whole grid, as in HyperOS, even when its app declares no resizing.
     */
    fun minSpanOf(widget: Int, columns: Int): FolderSpan? {
        val info = manager.getAppWidgetInfo(widget) ?: return null
        val density = activity.resources.displayMetrics.density
        fun cells(px: Int) = if (px <= 0) 1 else (((px / density) + 30f) / 70f).toInt().coerceIn(1, columns)
        return FolderSpan(cells(info.minResizeWidth), cells(info.minResizeHeight))
    }

    /** One of Home's widgets, sized to its cells. */
    @Composable
    fun View(widget: Int, width: Dp, height: Dp, modifier: Modifier = Modifier) {
        val info = remember(widget) { manager.getAppWidgetInfo(widget) }
        if (info == null) {
            Box(modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = .08f)),
                contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.widget_unavailable), color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.labelMedium)
            }
            return
        }
        key(widget) {
            var hostView by remember { mutableStateOf<AppWidgetHostView?>(null) }
            val w = width.value.toInt()
            val h = height.value.toInt()
            // While a handle is dragged the size changes every frame; the widget's app hears only the size it rests at.
            LaunchedEffect(hostView, w, h) {
                val view = hostView ?: return@LaunchedEffect
                delay(WidgetSizeSettleMillis)
                view.updateAppWidgetSize(null, w, h, w, h)
            }
            AndroidView(
                factory = { context -> host.createView(context, widget, info).also { hostView = it } },
                modifier = modifier.fillMaxSize(),
            )
        }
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

/** A built-in VenOS widget that is hidden from Home and can be added back from the picker. */
internal data class VenOSWidgetChoice(val key: String, val label: String, val description: String, val cells: String)

private sealed interface PickerRow {
    data class Header(val label: String) : PickerRow
    data class VenOS(val choice: VenOSWidgetChoice) : PickerRow
    data class Android(val provider: AppWidgetProviderInfo, val label: String, val columns: Int, val rows: Int) : PickerRow
}

/** Cell size the widget asks for: the Android 12 target cells, otherwise the classic size formula. */
internal fun AppWidgetProviderInfo.cellSize(density: Float): Pair<Int, Int> {
    if (Build.VERSION.SDK_INT >= 31 && targetCellWidth > 0 && targetCellHeight > 0) {
        return targetCellWidth.coerceIn(1, 5) to targetCellHeight.coerceIn(1, 5)
    }
    fun cells(px: Int) = (((px / density) + 30f) / 70f).toInt().coerceIn(1, 5)
    return cells(minWidth) to cells(minHeight)
}

/**
 * The "Add widgets" sheet, after HyperOS: large previews in two columns, grouped by app, with search.
 * Hidden VenOS widgets come first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AndroidWidgetPicker(
    providers: List<AppWidgetProviderInfo>,
    packageManager: android.content.pm.PackageManager,
    close: () -> Unit,
    choose: (AppWidgetProviderInfo) -> Unit,
    venos: List<VenOSWidgetChoice> = emptyList(),
    chooseVenOS: (VenOSWidgetChoice) -> Unit = {},
) {
    val palette = LocalLauncherPalette.current
    val density = LocalContext.current.resources.displayMetrics.density
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    // Hide the sheet first, so it slides away before the widget appears or its setup opens.
    fun finish(action: () -> Unit) {
        scope.launch { sheet.hide() }.invokeOnCompletion { action() }
    }
    val entries = remember(providers, packageManager) {
        providers.map { provider ->
            val (columns, rows) = provider.cellSize(density)
            val app = runCatching {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(provider.provider.packageName, 0)).toString()
            }.getOrDefault(provider.provider.packageName)
            app to PickerRow.Android(provider, provider.loadLabel(packageManager), columns, rows)
        }
    }
    val rows = remember(entries, venos, query) {
        val needle = query.trim().lowercase()
        fun matches(vararg text: String) = needle.isEmpty() || text.any { needle in it.lowercase() }
        buildList {
            val own = venos.filter { matches("VenOS", it.label, it.description) }
            if (own.isNotEmpty()) {
                add(PickerRow.Header("VenOS"))
                own.forEach { add(PickerRow.VenOS(it)) }
            }
            entries.filter { (app, row) -> matches(app, row.label) }
                .groupBy({ it.first }, { it.second })
                .toSortedMap(String.CASE_INSENSITIVE_ORDER)
                .forEach { (app, widgets) ->
                    add(PickerRow.Header(app))
                    addAll(widgets.sortedBy { it.label.lowercase() })
                }
        }
    }
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = sheet,
        containerColor = palette.floatingSheet(),
        contentColor = Color.White,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.92f).padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.studio_add_widget), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                singleLine = true,
                shape = RoundedCornerShape(19.dp),
                placeholder = { Text(stringResource(R.string.widget_picker_search)) },
            )
            if (rows.isEmpty()) {
                Text(
                    stringResource(if (query.isBlank()) R.string.widget_picker_empty else R.string.widget_picker_no_match),
                    Modifier.padding(vertical = 24.dp),
                    color = Color.White.copy(alpha = .7f),
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(
                    rows,
                    key = { row ->
                        when (row) {
                            is PickerRow.Header -> "h:${row.label}"
                            is PickerRow.VenOS -> "v:${row.choice.key}"
                            is PickerRow.Android -> "a:${row.provider.provider.flattenToString()}"
                        }
                    },
                    span = { row ->
                        GridItemSpan(if (row is PickerRow.Header || row is PickerRow.Android && row.columns >= 3) 2 else 1)
                    },
                ) { row ->
                    when (row) {
                        is PickerRow.Header -> Text(
                            row.label, Modifier.padding(top = 10.dp, start = 4.dp),
                            style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = .72f),
                        )
                        is PickerRow.VenOS -> PickerTile(row.choice.label, row.choice.cells, stringResource(R.string.widget_picker_add, row.choice.label),
                            onClick = { finish { chooseVenOS(row.choice) } }) {
                            Column(
                                Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(12.dp))
                                    .background(palette.accent.copy(alpha = .22f)).padding(12.dp),
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text("VenOS", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = .7f))
                                Text(row.choice.description, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is PickerRow.Android -> PickerTile(row.label, "${row.columns} × ${row.rows}", "Tambahkan ${row.label}",
                            onClick = { finish { choose(row.provider) } }) {
                            AndroidWidgetPreview(row.provider, row.label, height = (row.rows * 56).coerceIn(88, 180).dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerTile(
    label: String,
    cells: String,
    action: String,
    onClick: () -> Unit,
    preview: @Composable () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = palette.glassInset(Color.White.copy(alpha = .08f)),
        contentColor = Color.White,
        border = glassBorder(),
    ) {
        Box {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                preview()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 2)
                    Text(cells, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = .62f))
                }
            }
            // The overlay takes the tap, so widget previews that are live views cannot swallow it.
            Box(Modifier.matchParentSize().clickable(onClickLabel = action, onClick = onClick))
        }
    }
}

@Composable
private fun AndroidWidgetPreview(provider: AppWidgetProviderInfo, label: String, height: Dp) {
    val context = LocalContext.current
    val previewLabel = stringResource(R.string.widget_picker_preview, label)
    val iconLabel = stringResource(R.string.widget_picker_icon, label)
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
        Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(12.dp)),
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
                frame.contentDescription = if (preview != null || image != null) previewLabel else iconLabel
                frame
            },
        )
    }
}

private const val WidgetSizeSettleMillis = 180L
