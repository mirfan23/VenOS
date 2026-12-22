package com.vendsar.venos.home

import android.content.SharedPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** Everything that makes up the Home layout, as stored. */
internal data class HomeLayout(
    val pages: List<HomePage>,
    val folders: Map<String, HomeFolder>,
    val primaryPageId: String,
    val columns: Int,
    /** App keys pinned to the Dock, or null when the user never changed the default Dock. */
    val dock: List<String>?,
    val autoHideDock: Boolean,
)

/** Persists each part of [HomeLayout]. Kept apart from [HomeLayoutStore] so the layout rules run in JVM tests. */
internal interface HomeLayoutStorage {
    fun savePages(pages: List<HomePage>, folders: Map<String, HomeFolder>, primaryPageId: String)
    fun savePrimaryPage(id: String)
    fun saveColumns(columns: Int)
    fun saveDock(keys: List<String>)
    fun saveAutoHideDock(enabled: Boolean)
}

/**
 * Home pages, folders, grid columns and Dock. Every change goes through here so the stored layout and the
 * state Compose reads never drift apart.
 */
@Stable
internal class HomeLayoutStore(private val storage: HomeLayoutStorage, initial: HomeLayout) {
    var pages by mutableStateOf(initial.pages)
        private set
    var folders by mutableStateOf(initial.folders)
        private set
    var primaryPageId by mutableStateOf(initial.pages.primaryPageId(initial.primaryPageId))
        private set
    var columns by mutableIntStateOf(initial.columns.coerceIn(MinColumns, MaxColumns))
        private set
    var dock by mutableStateOf(initial.dock)
        private set
    var autoHideDock by mutableStateOf(initial.autoHideDock)
        private set

    /** The page the Home pager shows. Set by the pager; the store keeps it within [pages]. */
    var pageIndex by mutableIntStateOf(pages.indexOfFirst { it.id == primaryPageId }.coerceAtLeast(0))

    val currentSlots: List<String> get() = pages[pageIndex].slots

    init {
        // Older layouts may place 2×2 folders where they no longer fit the grid.
        val migrated = pages.map { page -> page.copy(slots = page.slots.arrangeWideFolders(columns, folders)) }
        if (migrated != pages) savePages(migrated)
    }

    fun savePages(pages: List<HomePage>, folders: Map<String, HomeFolder> = this.folders) {
        this.pages = pages
        this.folders = folders
        primaryPageId = pages.primaryPageId(primaryPageId)
        storage.savePages(pages, folders, primaryPageId)
    }

    fun arrangement(page: HomePage): HomeArrangement = HomeArrangement(page.slots, folders.filterKeys { it in page.slots })

    fun saveArrangement(updated: HomeArrangement, index: Int = pageIndex) {
        val previous = pages[index]
        val updatedPages = pages.mapIndexed { i, page -> if (i == index) page.copy(slots = updated.slots) else page }
        savePages(updatedPages, (folders - previous.slots.toSet()) + updated.folders)
    }

    /** Apps on Home or inside folders that are no longer installed. */
    fun missingApps(installed: Set<String>): List<String> {
        val standalone = pages.flatMap(HomePage::slots).filter { it != EmptyHomeSlot && it !in folders }
        return (standalone + folders.values.flatMap(HomeFolder::apps)).distinct().filterNot { it in installed }
    }

    fun removeApps(keys: List<String>) {
        val updated = pages.map { page -> keys.fold(arrangement(page)) { state, key -> state.withoutApp(key) } }
        savePages(pages.zip(updated) { page, result -> page.copy(slots = result.slots) }, updated.mergedFolders())
    }

    fun contains(key: String): Boolean = pages.any { key in it.slots } || folders.values.any { key in it.apps }

    /** Removes [key] from Home when present, otherwise puts it in the first free slot of the current page. */
    fun toggleApp(key: String) {
        if (contains(key)) {
            removeApps(listOf(key))
            return
        }
        val current = arrangement(pages[pageIndex])
        val free = current.slots.gridPlacement(columns, current.folders).firstFree() ?: return
        saveArrangement(current.copy(slots = current.slots.setHomeSlot(free, key)))
    }

    /**
     * Drops [key] on [target] of the current page, creating a folder when it lands on another app, and removes
     * it from every other page. Returns false when it is already there.
     */
    fun dropApp(key: String, target: Int, newFolderKey: () -> String): Boolean {
        val current = arrangement(pages[pageIndex])
        if (current.slots.getOrNull(target) == key || current.folders[current.slots.getOrNull(target)]?.apps?.contains(key) == true) {
            return false
        }
        val updated = pages.mapIndexed { index, page ->
            val data = arrangement(page)
            if (index == pageIndex) data.drop(key, target, newFolderKey) else data.withoutApp(key)
        }
        savePages(pages.zip(updated) { page, result -> page.copy(slots = result.slots) }, updated.mergedFolders())
        return true
    }

    fun updateFolder(id: String, folder: HomeFolder) {
        if (id in folders) savePages(pages, folders + (id to folder))
    }

    /**
     * Saves a folder's contents and size, moving it when it no longer fits where it is.
     * Returns false when the page has no free block of its size.
     */
    fun updateFolderLayout(pageIndex: Int, slot: Int, folder: HomeFolder): Boolean {
        val page = pages.getOrNull(pageIndex) ?: return true
        val id = page.slots.getOrNull(slot) ?: return true
        if (id !in folders) return true
        val updatedFolders = folders + (id to folder)
        val slots = if (!folder.isWide || slot in page.slots.gridPlacement(columns, updatedFolders).anchors) {
            page.slots
        } else page.slots.relocateWideFolder(slot, columns, updatedFolders) ?: return false
        savePages(pages.mapIndexed { index, item -> if (index == pageIndex) item.copy(slots = slots) else item }, updatedFolders)
        return true
    }

    private fun folderAt(pageIndex: Int, slot: Int): Pair<String, HomeFolder>? {
        val id = pages.getOrNull(pageIndex)?.slots?.getOrNull(slot) ?: return null
        return folders[id]?.let { id to it }
    }

    fun renameFolder(pageIndex: Int, slot: Int, name: String) {
        val (id, folder) = folderAt(pageIndex, slot) ?: return
        updateFolder(id, folder.copy(title = name))
    }

    /** Saves the order of the folder's apps as shown on screen, saving nothing when it did not change. */
    fun reorderFolder(pageIndex: Int, slot: Int, visibleOrder: List<String>) {
        val (id, folder) = folderAt(pageIndex, slot) ?: return
        val reordered = folder.reordered(visibleOrder)
        if (reordered != folder) updateFolder(id, reordered)
    }

    /** Moves [app] out of its folder into a free slot of the page. Returns false when the page has none. */
    fun moveOutOfFolder(pageIndex: Int, app: String): Boolean {
        val page = pages.getOrNull(pageIndex) ?: return false
        val current = arrangement(page)
        val moved = current.moveOut(app, homeSlotCount(columns, page.slots), columns)
        if (moved == current) return false
        saveArrangement(moved, pageIndex)
        return true
    }

    /** Empties [slot], removing the folder that was there with its apps. */
    fun clearSlot(pageIndex: Int, slot: Int) {
        val page = pages.getOrNull(pageIndex) ?: return
        val key = page.slots.getOrNull(slot)?.takeUnless { it == EmptyHomeSlot } ?: return
        val current = arrangement(page)
        saveArrangement(current.copy(slots = current.slots.setHomeSlot(slot, EmptyHomeSlot), folders = current.folders - key), pageIndex)
    }

    /**
     * Resizes the folder at [slot] to [span], moving the items it grows over to the nearest free cells.
     * Returns false, saving nothing, when the size leaves the grid or the page has no room for them.
     */
    fun resizeFolder(pageIndex: Int, slot: Int, span: FolderSpan): Boolean {
        val page = pages.getOrNull(pageIndex) ?: return false
        val resized = page.slots.resizeFolder(slot, span, columns, folders) ?: return false
        if (resized.slots == page.slots && resized.folders == folders) return true
        savePages(pages.mapIndexed { index, item -> if (index == pageIndex) item.copy(slots = resized.slots) else item }, resized.folders)
        return true
    }

    /** Removes the folder at [slot], putting its apps on the page. Returns false, saving nothing, without room for them. */
    fun ungroupFolder(pageIndex: Int, slot: Int): Boolean {
        val page = pages.getOrNull(pageIndex) ?: return false
        val ungrouped = page.slots.ungroupFolder(slot, columns, folders) ?: return false
        savePages(pages.mapIndexed { index, item -> if (index == pageIndex) item.copy(slots = ungrouped.slots) else item }, ungrouped.folders)
        return true
    }

    /** Swaps two grid slots, keeping larger folders whole. */
    fun swapSlots(pageIndex: Int, source: Int, target: Int) {
        val page = pages.getOrNull(pageIndex) ?: return
        val moved = page.slots.swapWithWideFolders(source, target, columns, folders)
        saveArrangement(arrangement(page).copy(slots = moved), pageIndex)
    }

    fun placeBlock(pageIndex: Int, source: HomeBlock, target: HomeBlock) {
        val id = pages.getOrNull(pageIndex)?.id ?: return
        savePages(pages.map { page -> if (page.id == id) page.copy(blocks = page.blocks.placeBlock(source, target)) else page })
    }

    /** Moves a grid item or block to page [to]. Returns false when that page has no room for it. */
    fun moveToPage(from: Int, to: Int, source: HomeEditTarget): Boolean {
        val moved = pages.moveAcrossPages(from, to, source, columns, folders)
        if (moved == pages) return false
        savePages(moved)
        return true
    }

    /** Changes the grid width. Returns false, changing nothing, when a page would lose room for its icons. */
    fun changeColumns(columns: Int): Boolean {
        val target = columns.coerceIn(MinColumns, MaxColumns)
        val updated = pages.map { page -> page.copy(slots = page.slots.arrangeWideFolders(target, folders)) }
        val fits = pages.indices.all { index ->
            val old = pages[index].slots.gridPlacement(this.columns, folders).anchors.size
            updated[index].slots.gridPlacement(target, folders).anchors.size >= old
        }
        if (!fits) return false
        this.columns = target
        savePages(updated)
        storage.saveColumns(target)
        return true
    }

    fun setPrimaryPage(id: String) {
        primaryPageId = pages.primaryPageId(id)
        storage.savePrimaryPage(primaryPageId)
    }

    /** Adds an empty page at the end. Returns its index, or null when the page limit is reached. */
    fun addPage(id: String): Int? {
        if (pages.size >= MaxHomePages) return null
        val index = pages.size
        savePages(pages + HomePage(id))
        return index
    }

    /**
     * Removes the page [id] and its folders. Returns the index the pager should show afterwards, or null when
     * nothing was removed.
     */
    fun removePage(id: String): Int? {
        val index = pages.indexOfFirst { it.id == id }
        val remaining = pages.removePage(id)
        if (index < 0 || remaining == pages) return null
        val activePageId = pages[pageIndex].id
        val next = remaining.indexOfFirst { it.id == activePageId }.takeIf { it >= 0 } ?: index.coerceAtMost(remaining.lastIndex)
        val removedFolders = pages[index].slots.toSet()
        pageIndex = next
        savePages(remaining, folders - removedFolders)
        return next
    }

    /** Swaps the current page with its neighbour [offset] pages away. Returns the new index, or null. */
    fun moveCurrentPage(offset: Int): Int? {
        val destination = pageIndex + offset
        if (destination !in pages.indices) return null
        val order = pages.toMutableList()
        java.util.Collections.swap(order, pageIndex, destination)
        pageIndex = destination
        savePages(order)
        return destination
    }

    fun saveDock(keys: List<String>) {
        dock = keys
        storage.saveDock(keys)
    }

    fun changeAutoHideDock(enabled: Boolean) {
        autoHideDock = enabled
        storage.saveAutoHideDock(enabled)
    }

    private fun List<HomeArrangement>.mergedFolders(): Map<String, HomeFolder> =
        flatMap { it.folders.entries }.associate { it.toPair() }

    companion object {
        const val MinColumns = 3
        const val MaxColumns = 5
        const val DefaultColumns = 4
    }
}

/** Stores the layout in the launcher preferences, under the keys LauncherBackup also reads. */
internal class PreferencesHomeLayoutStorage(private val preferences: SharedPreferences) : HomeLayoutStorage {
    fun load(): HomeLayout {
        val legacyBlocks = homeBlocks(
            preferences.getString("home_block_order", null),
            preferences.getBoolean("home_android_widget_first", false),
        )
        val legacySlots = preferences.getString("home_grid", null).orEmpty()
            .split('|').filter(String::isNotEmpty).take(MaxHomeSlots)
        val pages = decodeHomePages(preferences.getString("home_pages", null), HomePage("home", legacySlots, legacyBlocks))
        return HomeLayout(
            pages = pages,
            folders = parseHomeFolders(preferences.getString("home_folders", null)),
            primaryPageId = pages.primaryPageId(preferences.getString("primary_home_page", null)),
            columns = preferences.getInt("home_grid_columns", HomeLayoutStore.DefaultColumns)
                .coerceIn(HomeLayoutStore.MinColumns, HomeLayoutStore.MaxColumns),
            dock = preferences.getString("favorites", null)?.split('|')?.filter(String::isNotEmpty),
            autoHideDock = preferences.getBoolean("auto_hide_dock", false),
        )
    }

    override fun savePages(pages: List<HomePage>, folders: Map<String, HomeFolder>, primaryPageId: String) {
        preferences.edit {
            putString("primary_home_page", primaryPageId)
            putString("home_pages", pages.encodeHomePages())
            putString("home_folders", folders.encodeHomeFolders())
        }
    }

    override fun savePrimaryPage(id: String) = preferences.edit { putString("primary_home_page", id) }

    override fun saveColumns(columns: Int) = preferences.edit { putInt("home_grid_columns", columns) }

    override fun saveDock(keys: List<String>) = preferences.edit { putString("favorites", keys.joinToString("|")) }

    override fun saveAutoHideDock(enabled: Boolean) = preferences.edit { putBoolean("auto_hide_dock", enabled) }
}
