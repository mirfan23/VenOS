package com.vendsar.venos.home

import androidx.annotation.StringRes
import com.vendsar.venos.R
import org.json.JSONArray
import org.json.JSONObject

/** What a widget on the Home grid shows. */
internal enum class HomeWidgetKind(@param:StringRes val label: Int) {
    Summary(R.string.home_widget_summary),
    Controls(R.string.home_widget_controls),
    Android(R.string.home_widget_android),
}

/** A part of the Summary widget that can be shown or hidden on its own. */
internal enum class SummarySection(@param:StringRes val label: Int) {
    Weather(R.string.smart_section_weather),
    Media(R.string.smart_section_media),
    Device(R.string.smart_section_device),
}

internal val AllSummarySections: Set<SummarySection> = SummarySection.entries.toSet()

/**
 * A widget on the Home grid. [appWidgetId] is the bound Android widget, for [HomeWidgetKind.Android] only.
 * [sections] are the parts a Summary widget shows, never empty.
 */
internal data class HomeWidget(
    val kind: HomeWidgetKind,
    val span: FolderSpan,
    val appWidgetId: Int = NoAppWidget,
    val sections: Set<SummarySection> = AllSummarySections,
)

/** Rows a Summary widget needs for [sections]: one part fits a row, two or three need two. */
internal fun summaryHeight(sections: Set<SummarySection>): Int = if (sections.size <= 1) 1 else 2

/** Smallest size of this widget: what its kind needs, and for Summary what its shown parts need. */
internal fun HomeWidget.minSpan(columns: Int): FolderSpan = when (kind) {
    HomeWidgetKind.Summary -> FolderSpan(minOf(3, columns), summaryHeight(sections))
    else -> kind.minSpan(columns)
}

/** Same value as AppWidgetManager.INVALID_APPWIDGET_ID, kept here so the layout rules run in JVM tests. */
internal const val NoAppWidget = 0

/** Grid keys of widgets start with this, so they never clash with app keys or folder ids. */
internal const val HomeWidgetKeyPrefix = "widget-"

internal fun isHomeWidgetKey(key: String): Boolean = key.startsWith(HomeWidgetKeyPrefix)

/** Smallest size of a VenOS widget, so its content still fits. Android widgets set their own. */
internal fun HomeWidgetKind.minSpan(columns: Int): FolderSpan = when (this) {
    HomeWidgetKind.Summary -> FolderSpan(minOf(3, columns), 2)
    HomeWidgetKind.Controls -> FolderSpan(minOf(3, columns), 1)
    HomeWidgetKind.Android -> FolderSpan.Single
}

/** Largest size of a VenOS widget: as wide as the grid. */
internal fun HomeWidgetKind.maxSpan(columns: Int): FolderSpan = when (this) {
    HomeWidgetKind.Summary -> FolderSpan(columns, 3)
    HomeWidgetKind.Controls -> FolderSpan(columns, 1)
    HomeWidgetKind.Android -> FolderSpan(columns, MaxHomeRows)
}

/** Size a VenOS widget gets when added: the grid's width, as these widgets looked before they joined the grid. */
internal fun HomeWidgetKind.defaultSpan(columns: Int): FolderSpan = when (this) {
    HomeWidgetKind.Summary -> FolderSpan(columns, 2)
    HomeWidgetKind.Controls -> FolderSpan(columns, 1)
    HomeWidgetKind.Android -> FolderSpan.Single
}

internal fun parseHomeWidgets(raw: String?): Map<String, HomeWidget> {
    if (raw == null) return emptyMap()
    return runCatching {
        val data = JSONObject(raw)
        buildMap {
            for (key in data.keys()) {
                if (!isHomeWidgetKey(key)) continue
                val entry = data.optJSONObject(key) ?: continue
                val kind = HomeWidgetKind.entries.firstOrNull { it.name == entry.optString("kind") } ?: continue
                val span = FolderSpan(
                    entry.optInt("width", 1).coerceIn(1, 5),
                    entry.optInt("height", 1).coerceIn(1, MaxHomeRows),
                )
                val id = entry.optInt("id", NoAppWidget)
                if (kind == HomeWidgetKind.Android && id == NoAppWidget) continue
                val names = entry.optJSONArray("sections")
                val sections = names?.let { array ->
                    (0 until array.length()).mapNotNull { index -> SummarySection.entries.firstOrNull { it.name == array.optString(index) } }.toSet()
                }?.takeIf { it.isNotEmpty() } ?: AllSummarySections
                put(key, HomeWidget(kind, span, id, sections))
            }
        }
    }.getOrDefault(emptyMap())
}

internal fun Map<String, HomeWidget>.encodeHomeWidgets(): String = JSONObject().apply {
    for ((key, widget) in this@encodeHomeWidgets) {
        put(key, JSONObject().put("kind", widget.kind.name).put("width", widget.span.width)
            .put("height", widget.span.height).put("id", widget.appWidgetId)
            .apply { if (widget.kind == HomeWidgetKind.Summary) put("sections", JSONArray(widget.sections.map { it.name })) })
    }
}.toString()

/** A layout after the Home widgets moved into the grid. */
internal data class MigratedHomeLayout(val pages: List<HomePage>, val widgets: Map<String, HomeWidget>)

/**
 * Moves the widget blocks that used to sit above the icons into the grid. The shown blocks of each page take
 * its top rows, in their old order and as wide as the grid, and the page's icons and folders move down by as
 * many rows. What no longer fits goes to new pages after it, as long as the page limit allows.
 */
internal fun migrateHomeBlocks(
    pages: List<HomePage>,
    folders: Map<String, HomeFolder>,
    columns: Int,
    rows: Int,
    shown: (HomeBlock) -> Boolean,
    widgetFor: (HomeBlock) -> HomeWidget?,
    newKey: () -> String,
    newPageId: () -> String,
): MigratedHomeLayout {
    val widgets = mutableMapOf<String, HomeWidget>()
    val capacity = homeSlotCount(columns, rows)
    val result = mutableListOf<HomePage>()
    val overflow = mutableListOf<String>()
    for (page in pages) {
        var slots = emptyList<String>()
        for (block in page.blocks) {
            if (block == HomeBlock.Apps || !shown(block)) continue
            val widget = widgetFor(block) ?: continue
            val key = newKey()
            widgets[key] = widget
            val free = slots.gridPlacement(columns, rows, folders, widgets).firstFree(widget.span) ?: continue
            slots = slots.setHomeSlot(free, key)
        }
        val used = slots.gridPlacement(columns, rows, folders, widgets).let { placement ->
            slots.indices.filter { slots[it] != EmptyHomeSlot }.maxOfOrNull { anchor ->
                placement.cellsOf(anchor).maxOf { it / columns } + 1
            } ?: 0
        }
        val shift = used * columns
        val previous = page.slots.gridPlacement(columns, rows, folders, widgets)
        page.slots.forEachIndexed { index, key ->
            if (key == EmptyHomeSlot) return@forEachIndexed
            val target = index + shift
            val cells = spanCells(target, previous.spanAt(index), columns, capacity)
            val placement = slots.gridPlacement(columns, rows, folders, widgets)
            slots = if (cells.isNotEmpty() && cells.all(placement::isFree)) slots.setHomeSlot(target, key)
            else placement.firstFree(itemSpan(key, folders, widgets), preferred = target)?.let { slots.setHomeSlot(it, key) }
                ?: slots.also { overflow += key }
        }
        result += page.copy(slots = slots, blocks = listOf(HomeBlock.Apps))
    }
    // Items with no room left move to new pages, while the page limit allows.
    var pending = overflow.toList()
    while (pending.isNotEmpty() && result.size < MaxHomePages) {
        var slots = emptyList<String>()
        val left = mutableListOf<String>()
        for (key in pending) {
            val free = slots.gridPlacement(columns, rows, folders, widgets).firstFree(itemSpan(key, folders, widgets))
            if (free == null) left += key else slots = slots.setHomeSlot(free, key)
        }
        if (slots.isEmpty()) break
        result += HomePage(newPageId(), slots)
        pending = left
    }
    return MigratedHomeLayout(result, widgets.filterKeys { key -> result.any { key in it.slots } })
}
