package com.vendsar.venos.home

import org.json.JSONArray
import org.json.JSONObject

/** How many Home grid cells a folder covers, [width] columns by [height] rows. */
internal data class FolderSpan(val width: Int, val height: Int) {
    val isSingle: Boolean get() = width == 1 && height == 1

    override fun toString() = "${width}×$height"

    companion object {
        val Single = FolderSpan(1, 1)
    }
}

internal data class HomeFolder(val title: String, val apps: List<String>, val span: FolderSpan = FolderSpan.Single) {
    fun reordered(visibleOrder: List<String>): HomeFolder {
        val visible = visibleOrder.toSet()
        if (visible.size != visibleOrder.size || !apps.containsAll(visible)) return this
        val ordered = visibleOrder.iterator()
        return copy(apps = apps.map { if (it in visible) ordered.next() else it })
    }
}

/**
 * Whether [key] in a Home slot draws anything: an app [isApp] knows, a folder or a widget. A key left by an app
 * since removed draws nothing until shortcuts are cleaned up, so its cell is empty to the user.
 */
internal fun shownOnHome(key: String, folders: Map<String, HomeFolder>, isApp: (String) -> Boolean): Boolean =
    key != EmptyHomeSlot && (key in folders || isHomeWidgetKey(key) || isApp(key))

internal data class HomeArrangement(
    val slots: List<String>,
    val folders: Map<String, HomeFolder>,
) {
    /**
     * Puts [app] at [slot]: on another app it makes a folder of the two, on a folder it joins it. [isApp] says which
     * keys still name an app; a cell holding any other key looks empty, so the app simply takes it.
     */
    fun drop(app: String, slot: Int, isApp: (String) -> Boolean = { true }, newFolderKey: () -> String): HomeArrangement {
        if (slot !in 0 until MaxHomeSlots) return this
        val target = slots.getOrNull(slot)?.takeIf { shownOnHome(it, folders, isApp) } ?: EmptyHomeSlot
        // A widget is no place for an app.
        if (isHomeWidgetKey(target)) return this
        val folder = folders[target]
        if (target == app || folder?.apps?.contains(app) == true) return this
        val stripped = withoutApp(app)
        if (target == EmptyHomeSlot) return stripped.copy(slots = stripped.slots.setHomeSlot(slot, app))
        if (folder != null) {
            return stripped.copy(folders = stripped.folders + (target to folder.copy(apps = folder.apps + app)))
        }
        val id = newFolderKey()
        return HomeArrangement(
            stripped.slots.setHomeSlot(slot, id),
            stripped.folders + (id to HomeFolder("Folder", listOf(target, app))),
        )
    }

    fun withoutApp(app: String): HomeArrangement {
        var updatedSlots = slots.map { if (it == app) EmptyHomeSlot else it }.dropLastWhile { it == EmptyHomeSlot }
        val updatedFolders = folders.toMutableMap()
        for ((id, folder) in folders) {
            if (app !in folder.apps) continue
            val remaining = folder.apps - app
            if (remaining.size > 1) {
                updatedFolders[id] = folder.copy(apps = remaining)
            } else {
                updatedFolders.remove(id)
                val folderSlot = updatedSlots.indexOf(id)
                updatedSlots = updatedSlots.setHomeSlot(folderSlot, remaining.firstOrNull() ?: EmptyHomeSlot)
            }
        }
        return HomeArrangement(updatedSlots, updatedFolders)
    }

    fun moveOut(
        app: String, capacity: Int = HomeShortcutLimit, columns: Int? = null, rows: Int = MaxHomeRows,
        widgets: Map<String, HomeWidget> = emptyMap(),
    ): HomeArrangement {
        val placement = columns?.let { slots.gridPlacement(it, rows, folders, widgets) }
        val free = (0 until capacity).firstOrNull { index ->
            placement?.isFree(index) ?: (slots.getOrElse(index) { EmptyHomeSlot } == EmptyHomeSlot)
        } ?: return this
        val stripped = withoutApp(app)
        return stripped.copy(slots = stripped.slots.setHomeSlot(free, app))
    }
}

internal fun parseHomeFolders(raw: String?): Map<String, HomeFolder> {
    if (raw == null) return emptyMap()
    return runCatching {
        val data = JSONObject(raw)
        buildMap {
            for (id in data.keys()) {
                val entry = data.optJSONObject(id) ?: continue
                val list = entry.optJSONArray("apps") ?: continue
                val apps = (0 until list.length()).map { list.optString(it) }.filter(String::isNotBlank).distinct()
                // Layouts before sized folders stored large folders as "expanded" or "xxl", both 2×2.
                val legacyLarge = entry.optBoolean("expanded") || entry.optBoolean("xxl")
                val span = if (entry.has("width") && entry.has("height")) {
                    FolderSpan(entry.optInt("width", 1).coerceAtLeast(1), entry.optInt("height", 1).coerceAtLeast(1))
                } else if (legacyLarge) FolderSpan(2, 2) else FolderSpan.Single
                if (apps.size >= 2) put(id, HomeFolder(entry.optString("title", "Folder"), apps, span))
            }
        }
    }.getOrDefault(emptyMap())
}

internal fun Map<String, HomeFolder>.encodeHomeFolders(): String = JSONObject().apply {
    for ((id, folder) in this@encodeHomeFolders) {
        put(id, JSONObject().put("title", folder.title).put("apps", JSONArray(folder.apps))
            .put("width", folder.span.width).put("height", folder.span.height))
    }
}.toString()
