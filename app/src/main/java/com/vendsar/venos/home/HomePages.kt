package com.vendsar.venos.home

import org.json.JSONArray
import org.json.JSONObject

internal const val MaxHomePages = 6

internal data class HomePage(
    val id: String,
    val slots: List<String> = emptyList(),
    val blocks: List<HomeBlock> = listOf(HomeBlock.Apps),
)

internal fun List<HomePage>.primaryPageId(preferredId: String?): String =
    firstOrNull { it.id == preferredId }?.id ?: first().id

internal fun decodeHomePages(raw: String?, legacy: HomePage): List<HomePage> =
    runCatching {
        val pages = JSONArray(raw ?: return listOf(legacy))
        buildList {
            for (i in 0 until minOf(pages.length(), MaxHomePages)) {
                val page = pages.optJSONObject(i) ?: continue
                val id = page.optString("id").takeIf(String::isNotBlank) ?: continue
                val slots = page.optJSONArray("slots") ?: JSONArray()
                val blocks = page.optJSONArray("blocks") ?: JSONArray()
                add(HomePage(
                    id,
                    (0 until minOf(slots.length(), MaxHomeSlots)).map { slots.optString(it, EmptyHomeSlot) },
                    ((0 until blocks.length()).mapNotNull { index ->
                        HomeBlock.entries.firstOrNull { it.name == blocks.optString(index) }
                    } + HomeBlock.Apps).distinct(),
                ))
            }
        }.distinctBy(HomePage::id).ifEmpty { listOf(legacy) }
    }.getOrDefault(listOf(legacy))

internal fun List<HomePage>.encodeHomePages(): String = JSONArray().apply {
    for (page in this@encodeHomePages) {
        put(JSONObject().put("id", page.id).put("slots", JSONArray(page.slots))
            .put("blocks", JSONArray(page.blocks.map { it.name })))
    }
}.toString()

internal fun List<HomePage>.moveAcrossPages(
    from: Int, to: Int, source: HomeEditTarget, columns: Int, folders: Map<String, HomeFolder> = emptyMap(),
): List<HomePage> {
    if (from == to) return this
    val origin = getOrNull(from) ?: return this
    val destination = getOrNull(to) ?: return this
    return when (source) {
        is HomeEditTarget.Grid -> {
            val item = origin.slots.getOrNull(source.slot)?.takeUnless { it == EmptyHomeSlot } ?: return this
            val free = destination.slots.gridPlacement(columns, folders).firstFree(folders[item]?.span ?: FolderSpan.Single) ?: return this
            mapIndexed { index, page ->
                when (index) {
                    from -> page.copy(slots = page.slots.setHomeSlot(source.slot, EmptyHomeSlot))
                    to -> page.copy(slots = page.slots.setHomeSlot(free, item))
                    else -> page
                }
            }
        }
        is HomeEditTarget.Block -> {
            if (source.block == HomeBlock.Apps || source.block !in origin.blocks) return this
            mapIndexed { index, page ->
                when (index) {
                    from -> page.copy(blocks = page.blocks - source.block)
                    to -> page.copy(blocks = (listOf(source.block) + page.blocks).distinct())
                    else -> page
                }
            }
        }
        else -> this
    }
}


internal fun List<HomePage>.removePage(pageId: String): List<HomePage> {
    if (size <= 1) return this
    val index = indexOfFirst { it.id == pageId }
    if (index < 0) return this
    val removed = get(index)
    val remaining = filterNot { it.id == pageId }
    val neighbor = index.coerceAtMost(remaining.lastIndex)
    return remaining.mapIndexed { i, page ->
        if (i == neighbor) page.copy(blocks = (page.blocks + removed.blocks).distinct()) else page
    }
}
