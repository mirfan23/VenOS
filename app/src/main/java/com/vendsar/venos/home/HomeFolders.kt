package com.vendsar.venos.home

import org.json.JSONArray
import org.json.JSONObject

internal data class HomeFolder(val title: String, val apps: List<String>, val expanded: Boolean = false, val xxl: Boolean = false) {
    fun reordered(visibleOrder: List<String>): HomeFolder {
        val visible = visibleOrder.toSet()
        if (visible.size != visibleOrder.size || !apps.containsAll(visible)) return this
        val ordered = visibleOrder.iterator()
        return copy(apps = apps.map { if (it in visible) ordered.next() else it })
    }
}

internal data class HomeArrangement(
    val slots: List<String>,
    val folders: Map<String, HomeFolder>,
) {
    fun drop(app: String, slot: Int, newFolderKey: () -> String): HomeArrangement {
        if (slot !in 0 until MaxHomeSlots) return this
        val target = slots.getOrNull(slot) ?: EmptyHomeSlot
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

    fun moveOut(app: String, capacity: Int = HomeShortcutLimit, columns: Int? = null): HomeArrangement {
        val placement = columns?.let { slots.gridPlacement(it, folders) }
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
                if (apps.size >= 2) put(id, HomeFolder(entry.optString("title", "Folder"), apps, entry.optBoolean("expanded"), entry.optBoolean("xxl")))
            }
        }
    }.getOrDefault(emptyMap())
}

internal fun Map<String, HomeFolder>.encodeHomeFolders(): String = JSONObject().apply {
    for ((id, folder) in this@encodeHomeFolders) {
        put(id, JSONObject().put("title", folder.title).put("apps", JSONArray(folder.apps)).put("expanded", folder.expanded).put("xxl", folder.xxl))
    }
}.toString()
