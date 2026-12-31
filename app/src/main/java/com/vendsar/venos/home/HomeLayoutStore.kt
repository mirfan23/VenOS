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
    /** Rows of cells under the clock. */
    val rows: Int,
    /** Widgets on the grid, by the key their anchor slot holds. */
    val widgets: Map<String, HomeWidget>,
    /** App keys pinned to the Dock, or null when the user never changed the default Dock. */
    val dock: List<String>?,
    val autoHideDock: Boolean,
)

/** Pages and widgets as they were before a widget was taken off, so Undo can put it back. */
internal data class HomeLayoutSnapshot(val pages: List<HomePage>, val widgets: Map<String, HomeWidget>)

/** Persists each part of [HomeLayout]. Kept apart from [HomeLayoutStore] so the layout rules run in JVM tests. */
internal interface HomeLayoutStorage {
    fun savePages(pages: List<HomePage>, folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget>, primaryPageId: String)
    fun savePrimaryPage(id: String)
    fun saveColumns(columns: Int)
    fun saveRows(rows: Int)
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
    var rows by mutableIntStateOf(initial.rows.coerceIn(MinHomeRows, MaxHomeRows))
        private set
    var widgets by mutableStateOf(initial.widgets)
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
        val migrated = pages.map { page -> page.copy(slots = page.slots.arrangeWideFolders(columns, rows, folders, widgets)) }
        if (migrated != pages) savePages(migrated)
    }

    val capacity: Int get() = homeSlotCount(columns, rows)

    fun placement(page: HomePage): HomeGridPlacement = page.slots.gridPlacement(columns, rows, folders, widgets)

    fun savePages(
        pages: List<HomePage>,
        folders: Map<String, HomeFolder> = this.folders,
        widgets: Map<String, HomeWidget> = this.widgets,
    ) {
        this.pages = pages
        this.folders = folders
        // A widget whose key left every page is gone.
        val placed = pages.flatMap(HomePage::slots).toSet()
        this.widgets = widgets.filterKeys { it in placed }
        primaryPageId = pages.primaryPageId(primaryPageId)
        storage.savePages(pages, folders, this.widgets, primaryPageId)
    }

    /**
     * Puts [widget] on page [pageIndex], or on the next page with room for its size. Returns the page it went
     * to, or null when no page has room.
     */
    fun addWidget(widget: HomeWidget, key: String, pageIndex: Int = this.pageIndex): Int? {
        val fitted = widget.copy(span = FolderSpan(widget.span.width.coerceIn(1, columns), widget.span.height.coerceIn(1, rows)))
        val withWidget = widgets + (key to fitted)
        val order = (pageIndex until pages.size) + (0 until pageIndex)
        for (index in order) {
            val page = pages[index]
            val free = page.slots.gridPlacement(columns, rows, folders, withWidget).firstFree(fitted.span) ?: continue
            savePages(pages.mapIndexed { i, item -> if (i == index) item.copy(slots = item.slots.setHomeSlot(free, key)) else item }, widgets = withWidget)
            return index
        }
        return null
    }

    /** Takes the widget at [slot] of page [pageIndex] off Home. Returns it, or null when there is none. */
    fun removeWidget(pageIndex: Int, slot: Int): HomeWidget? {
        val page = pages.getOrNull(pageIndex) ?: return null
        val key = page.slots.getOrNull(slot) ?: return null
        val widget = widgets[key] ?: return null
        savePages(pages.mapIndexed { i, item -> if (i == pageIndex) item.copy(slots = item.slots.setHomeSlot(slot, EmptyHomeSlot)) else item })
        return widget
    }

    /**
     * Shows [sections] in the Summary widget at [slot] of page [pageIndex], and gives it the rows they need,
     * moving what it covers aside. Returns false, saving nothing, when [sections] is empty or there is no room.
     */
    fun setSummarySections(pageIndex: Int, slot: Int, sections: Set<SummarySection>): Boolean {
        if (sections.isEmpty()) return false
        val page = pages.getOrNull(pageIndex) ?: return false
        val key = page.slots.getOrNull(slot) ?: return false
        val widget = widgets[key]?.takeIf { it.kind == HomeWidgetKind.Summary } ?: return false
        val changed = widgets + (key to widget.copy(sections = sections))
        val span = FolderSpan(widget.span.width, summaryHeight(sections))
        val resized = page.slots.resizeItem(slot, span, columns, rows, folders, changed) ?: return false
        savePages(
            pages.mapIndexed { index, item -> if (index == pageIndex) item.copy(slots = resized.slots) else item },
            resized.folders, resized.widgets,
        )
        return true
    }

    /** The pages and widgets as they are now, for Undo. */
    fun snapshot(): HomeLayoutSnapshot = HomeLayoutSnapshot(pages, widgets)

    fun restore(snapshot: HomeLayoutSnapshot) {
        val ids = pages.map(HomePage::id)
        // Pages added or removed since keep their current state; only known pages go back.
        val restored = pages.map { page -> snapshot.pages.firstOrNull { it.id == page.id } ?: page }
        if (restored.map(HomePage::id) == ids) savePages(restored, widgets = widgets + snapshot.widgets)
    }

    /** Takes off every widget [gone] matches, such as Android widgets no longer bound on this device. */
    fun dropWidgets(gone: (HomeWidget) -> Boolean) {
        val keys = widgets.filterValues(gone).keys
        if (keys.isEmpty()) return
        savePages(pages.map { page -> page.copy(slots = page.slots.map { if (it in keys) EmptyHomeSlot else it }.dropLastWhile { it == EmptyHomeSlot }) })
    }

    /** Ids of the Android widgets on Home, to tell which bound widgets are still used. */
    val appWidgetIds: Set<Int> get() = widgets.values.filter { it.kind == HomeWidgetKind.Android }.map { it.appWidgetId }.toSet()

    /** Changes the number of rows. Returns false, changing nothing, when an item would fall outside the grid. */
    fun changeRows(rows: Int): Boolean {
        val target = rows.coerceIn(MinHomeRows, MaxHomeRows)
        val capacity = homeSlotCount(columns, target)
        val fits = pages.all { page ->
            val placement = page.slots.gridPlacement(columns, this.rows, folders, widgets)
            page.slots.indices.filter { page.slots[it] != EmptyHomeSlot && placement.coveredAnchor(it) == null }
                .all { anchor -> placement.cellsOf(anchor).all { it < capacity } }
        }
        if (!fits) return false
        this.rows = target
        storage.saveRows(target)
        return true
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
        val free = current.slots.gridPlacement(columns, rows, current.folders, widgets).firstFree() ?: return
        saveArrangement(current.copy(slots = current.slots.setHomeSlot(free, key)))
    }

    /**
     * Drops [key] on [target] of the current page, creating a folder when it lands on another app, and removes
     * it from every other page. A cell whose key [isApp] does not know looks empty, so the app just takes it.
     * Returns false when it is already there.
     */
    fun dropApp(key: String, target: Int, isApp: (String) -> Boolean = { true }, newFolderKey: () -> String): Boolean {
        val current = arrangement(pages[pageIndex])
        if (current.slots.getOrNull(target) == key || current.folders[current.slots.getOrNull(target)]?.apps?.contains(key) == true) {
            return false
        }
        val updated = pages.mapIndexed { index, page ->
            val data = arrangement(page)
            if (index == pageIndex) data.drop(key, target, isApp, newFolderKey) else data.withoutApp(key)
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
        val slots = if (!folder.isWide || slot in page.slots.gridPlacement(columns, rows, updatedFolders, widgets).anchors) {
            page.slots
        } else page.slots.relocateWideFolder(slot, columns, rows, updatedFolders, widgets) ?: return false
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
        val moved = current.moveOut(app, capacity, columns, rows, widgets)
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
     * Resizes the folder or widget at [slot] to [span], moving the items it grows over to the nearest free cells.
     * Returns false, saving nothing, when the size leaves the grid or the page has no room for them.
     */
    fun resizeFolder(pageIndex: Int, slot: Int, span: FolderSpan): Boolean {
        val page = pages.getOrNull(pageIndex) ?: return false
        val resized = page.slots.resizeItem(slot, span, columns, rows, folders, widgets) ?: return false
        if (resized.slots == page.slots && resized.folders == folders && resized.widgets == widgets) return true
        savePages(
            pages.mapIndexed { index, item -> if (index == pageIndex) item.copy(slots = resized.slots) else item },
            resized.folders, resized.widgets,
        )
        return true
    }

    /** Removes the folder at [slot], putting its apps on the page. Returns false, saving nothing, without room for them. */
    fun ungroupFolder(pageIndex: Int, slot: Int): Boolean {
        val page = pages.getOrNull(pageIndex) ?: return false
        val ungrouped = page.slots.ungroupFolder(slot, columns, rows, folders, widgets) ?: return false
        savePages(pages.mapIndexed { index, item -> if (index == pageIndex) item.copy(slots = ungrouped.slots) else item }, ungrouped.folders)
        return true
    }

    /** Swaps two grid slots, keeping larger folders whole. */
    fun swapSlots(pageIndex: Int, source: Int, target: Int) {
        val page = pages.getOrNull(pageIndex) ?: return
        val moved = page.slots.swapWithWideFolders(source, target, columns, rows, folders, widgets)
        saveArrangement(arrangement(page).copy(slots = moved), pageIndex)
    }

    /** Moves a grid item to page [to]. Returns false when that page has no room for it. */
    fun moveToPage(from: Int, to: Int, source: HomeEditTarget, preferred: Int? = null): Boolean {
        val moved = pages.moveAcrossPages(from, to, source, columns, rows, folders, widgets, preferred)
        if (moved == pages) return false
        savePages(moved)
        return true
    }

    /** Changes the grid width. Returns false, changing nothing, when a page would lose room for its icons. */
    fun changeColumns(columns: Int): Boolean {
        val target = columns.coerceIn(MinColumns, MaxColumns)
        // Widgets keep their size but never grow wider than the grid.
        val narrowed = widgets.mapValues { (_, widget) ->
            widget.copy(span = widget.span.copy(width = widget.span.width.coerceAtMost(target)))
        }
        val updated = pages.map { page -> page.copy(slots = page.slots.arrangeWideFolders(target, rows, folders, narrowed)) }
        val fits = pages.indices.all { index ->
            val old = pages[index].slots.gridPlacement(this.columns, rows, folders, widgets).anchors.size
            updated[index].slots.gridPlacement(target, rows, folders, narrowed).anchors.size >= old
        }
        if (!fits) return false
        this.columns = target
        savePages(updated, widgets = narrowed)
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
/**
 * Stores the layout in the launcher preferences, under the keys LauncherBackup also reads.
 * [androidWidgetSpan] gives the size the Android widget with that id asks for, used once when the old widget
 * blocks move into the grid.
 */
internal class PreferencesHomeLayoutStorage(
    private val preferences: SharedPreferences,
    private val androidWidgetSpan: (Int, Int) -> FolderSpan? = { _, _ -> null },
) : HomeLayoutStorage {
    fun load(): HomeLayout {
        val legacyBlocks = homeBlocks(
            preferences.getString("home_block_order", null),
            preferences.getBoolean("home_android_widget_first", false),
        )
        val legacySlots = preferences.getString("home_grid", null).orEmpty()
            .split('|').filter(String::isNotEmpty).take(MaxHomeSlots)
        val pages = decodeHomePages(preferences.getString("home_pages", null), HomePage("home", legacySlots, legacyBlocks))
        val folders = parseHomeFolders(preferences.getString("home_folders", null))
        val columns = preferences.getInt("home_grid_columns", HomeLayoutStore.DefaultColumns)
            .coerceIn(HomeLayoutStore.MinColumns, HomeLayoutStore.MaxColumns)
        val rows = preferences.getInt("home_grid_rows", defaultHomeRows(columns)).coerceIn(MinHomeRows, MaxHomeRows)
        val primary = pages.primaryPageId(preferences.getString("primary_home_page", null))
        val storedWidgets = preferences.getString("home_widgets", null)
        val layout = if (storedWidgets != null) MigratedHomeLayout(pages, parseHomeWidgets(storedWidgets)) else {
            val androidId = preferences.getInt("android_widget", NoAppWidget)
            migrateHomeBlocks(
                pages, folders, columns, rows,
                shown = { block ->
                    when (block) {
                        HomeBlock.Summary -> preferences.getBoolean("home_summary", true)
                        HomeBlock.Controls -> preferences.getBoolean("home_quick_controls", true)
                        HomeBlock.Android -> androidId != NoAppWidget
                        HomeBlock.Apps -> false
                    }
                },
                widgetFor = { block ->
                    when (block) {
                        HomeBlock.Summary -> HomeWidget(HomeWidgetKind.Summary, HomeWidgetKind.Summary.defaultSpan(columns))
                        HomeBlock.Controls -> HomeWidget(HomeWidgetKind.Controls, HomeWidgetKind.Controls.defaultSpan(columns))
                        HomeBlock.Android -> HomeWidget(
                            HomeWidgetKind.Android, androidWidgetSpan(androidId, columns) ?: FolderSpan(columns, 1), androidId,
                        )
                        HomeBlock.Apps -> null
                    }
                },
                newKey = ::newHomeWidgetKey,
                newPageId = { java.util.UUID.randomUUID().toString() },
            ).also { migrated ->
                // The single Android widget now lives in the grid; the old key would show it twice. The old values
                // stay under their own keys, so the layout can be put back by hand if the move goes wrong.
                preferences.edit {
                    preferences.getString("home_pages", null)?.let { putString("home_pages_before_grid", it) }
                    if (androidId != NoAppWidget) putInt("android_widget_before_grid", androidId)
                    putString("home_pages", migrated.pages.encodeHomePages())
                    putString("home_widgets", migrated.widgets.encodeHomeWidgets())
                    remove("android_widget")
                }
            }
        }
        return HomeLayout(
            pages = layout.pages,
            folders = folders,
            primaryPageId = layout.pages.primaryPageId(primary),
            columns = columns,
            rows = rows,
            widgets = layout.widgets,
            dock = preferences.getString("favorites", null)?.split('|')?.filter(String::isNotEmpty),
            autoHideDock = preferences.getBoolean("auto_hide_dock", false),
        )
    }

    override fun savePages(
        pages: List<HomePage>, folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget>, primaryPageId: String,
    ) {
        preferences.edit {
            putString("primary_home_page", primaryPageId)
            putString("home_pages", pages.encodeHomePages())
            putString("home_folders", folders.encodeHomeFolders())
            putString("home_widgets", widgets.encodeHomeWidgets())
        }
    }

    override fun savePrimaryPage(id: String) = preferences.edit { putString("primary_home_page", id) }

    override fun saveColumns(columns: Int) = preferences.edit { putInt("home_grid_columns", columns) }

    override fun saveRows(rows: Int) = preferences.edit { putInt("home_grid_rows", rows) }

    override fun saveDock(keys: List<String>) = preferences.edit { putString("favorites", keys.joinToString("|")) }

    override fun saveAutoHideDock(enabled: Boolean) = preferences.edit { putBoolean("auto_hide_dock", enabled) }
}

internal fun newHomeWidgetKey(): String = HomeWidgetKeyPrefix + java.util.UUID.randomUUID()
