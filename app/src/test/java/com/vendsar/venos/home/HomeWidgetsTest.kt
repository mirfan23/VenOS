package com.vendsar.venos.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeWidgetsTest {
    private val summary = HomeWidget(HomeWidgetKind.Summary, FolderSpan(5, 2))
    private val controls = HomeWidget(HomeWidgetKind.Controls, FolderSpan(5, 1))
    private val android = HomeWidget(HomeWidgetKind.Android, FolderSpan(4, 1), appWidgetId = 41)

    private fun migrate(pages: List<HomePage>, shown: Set<HomeBlock>, rows: Int = 7): MigratedHomeLayout {
        var key = 0
        var page = 0
        return migrateHomeBlocks(
            pages, emptyMap(), columns = 5, rows = rows,
            shown = { it in shown },
            widgetFor = { block ->
                when (block) {
                    HomeBlock.Summary -> summary
                    HomeBlock.Controls -> controls
                    HomeBlock.Android -> android
                    HomeBlock.Apps -> null
                }
            },
            newKey = { "widget-${key++}" },
            newPageId = { "new-${page++}" },
        )
    }

    @Test
    fun shownBlocksTakeTheTopRowsAndIconsMoveDown() {
        val icons = List(13) { "app$it" }
        val page = HomePage("home", icons, listOf(HomeBlock.Summary, HomeBlock.Controls, HomeBlock.Android, HomeBlock.Apps))
        val result = migrate(listOf(page), setOf(HomeBlock.Summary, HomeBlock.Controls, HomeBlock.Android))

        val slots = result.pages.single().slots
        assertEquals("widget-0", slots[0])
        assertEquals("widget-1", slots[10])
        assertEquals("widget-2", slots[15])
        // Four rows of widgets: the icons start on the fifth row, in their old order.
        assertEquals(icons, slots.drop(20).take(13))
        assertEquals(listOf(HomeBlock.Apps), result.pages.single().blocks)
        assertEquals(setOf(summary, controls, android), result.widgets.values.toSet())
    }

    @Test
    fun hiddenBlocksAreLeftOut() {
        val page = HomePage("home", listOf("app"), listOf(HomeBlock.Summary, HomeBlock.Controls, HomeBlock.Apps))
        val result = migrate(listOf(page), setOf(HomeBlock.Controls))
        assertEquals(listOf("widget-0", "_", "_", "_", "_", "app"), result.pages.single().slots)
        assertEquals(mapOf("widget-0" to controls), result.widgets)
    }

    @Test
    fun whatNoLongerFitsMovesToANewPage() {
        val icons = List(15) { "app$it" }
        val page = HomePage("home", icons, listOf(HomeBlock.Summary, HomeBlock.Apps))
        val result = migrate(listOf(page), setOf(HomeBlock.Summary), rows = 4)

        assertEquals(2, result.pages.size)
        assertEquals(icons.take(10), result.pages[0].slots.drop(10))
        assertEquals(icons.drop(10), result.pages[1].slots)
    }

    @Test
    fun aWidgetMovesAndWhatItCoversMakesRoom() {
        val widgets = mapOf("w" to controls.copy(span = FolderSpan(2, 1)))
        // w covers cells 0 and 1; moving it one row down covers a and b, which move up to where it was.
        val slots = listOf("w", "_", "_", "_", "_", "a", "b")
        val moved = slots.swapWithWideFolders(0, 5, 5, 7, emptyMap(), widgets)
        assertEquals(5, moved.indexOf("w"))
        assertEquals(setOf(0, 1), setOf(moved.indexOf("a"), moved.indexOf("b")))
    }

    @Test
    fun anAndroidWidgetGrowsToTheFullWidthAndWhatItCoversMovesDown() {
        val widgets = mapOf("w" to android)
        // w covers cells 0..3 of the top row; growing it to five columns and two rows covers e and f.
        val slots = listOf("w", "_", "_", "_", "e", "f", "_", "_", "_", "_", "g")
        val resized = slots.resizeItem(0, FolderSpan(5, 2), 5, 7, emptyMap(), widgets)!!
        assertEquals(FolderSpan(5, 2), resized.widgets.getValue("w").span)
        assertEquals(0, resized.slots.indexOf("w"))
        val placement = resized.slots.gridPlacement(5, 7, emptyMap(), resized.widgets)
        listOf("e", "f", "g").forEach { assertTrue(resized.slots.indexOf(it) >= 10) }
        assertEquals(0, placement.coveredAnchor(9))
    }

    @Test
    fun aWidgetShrinksAndLeavesItsCellsFree() {
        val widgets = mapOf("w" to summary)
        val slots = listOf("w", "_", "_", "_", "_", "_", "_", "_", "_", "_", "a")
        val resized = slots.resizeItem(0, FolderSpan(3, 2), 5, 7, emptyMap(), widgets)!!
        assertEquals(FolderSpan(3, 2), resized.widgets.getValue("w").span)
        assertEquals(slots, resized.slots)
    }

    @Test
    fun aWidgetCannotGrowPastAFullGrid() {
        val widgets = mapOf("w" to controls)
        val slots = listOf("w", "_", "_", "_", "_") + List(20) { "app$it" }
        assertNull(slots.resizeItem(0, FolderSpan(5, 2), 5, 5, emptyMap(), widgets))
    }

    @Test
    fun summarySectionsSetItsHeightAndKeepOnePart() {
        val storage = object : HomeLayoutStorage {
            override fun savePages(pages: List<HomePage>, folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget>, primaryPageId: String) = Unit
            override fun savePrimaryPage(id: String) = Unit
            override fun saveColumns(columns: Int) = Unit
            override fun saveRows(rows: Int) = Unit
            override fun saveDock(keys: List<String>) = Unit
            override fun saveAutoHideDock(enabled: Boolean) = Unit
        }
        // The Summary takes rows 0 and 1; a and b sit in row 2, and the rest of the page is full.
        val slots = listOf("widget-s", "_", "_", "_", "_", "_", "_", "_", "_", "_", "a", "b") + List(8) { "app$it" }
        val page = HomePage("p", slots)
        val store = HomeLayoutStore(
            storage, HomeLayout(listOf(page), emptyMap(), "p", 5, 4, mapOf("widget-s" to summary), null, false),
        )

        // Weather only needs one row, which frees row 1.
        assertTrue(store.setSummarySections(0, 0, setOf(SummarySection.Weather)))
        assertEquals(FolderSpan(5, 1), store.widgets.getValue("widget-s").span)
        assertEquals(setOf(SummarySection.Weather), store.widgets.getValue("widget-s").sections)
        assertEquals(FolderSpan(3, 1), store.widgets.getValue("widget-s").minSpan(5))

        // Fill the freed row, then showing Media again has no room for its second row.
        store.savePages(listOf(store.pages[0].copy(slots = store.pages[0].slots.mapIndexed { i, key -> if (i in 5..9) "fill$i" else key })))
        assertTrue(!store.setSummarySections(0, 0, setOf(SummarySection.Weather, SummarySection.Media)))
        assertEquals(setOf(SummarySection.Weather), store.widgets.getValue("widget-s").sections)

        // A Summary always shows at least one part.
        assertTrue(!store.setSummarySections(0, 0, emptySet()))
    }

    @Test
    fun aWidgetCarriedToAnotherPageLandsUnderTheFinger() {
        val widgets = mapOf("w" to android)
        val pages = listOf(HomePage("a", listOf("w")), HomePage("b", listOf("x")))
        // Under the finger, row 3 of the next page.
        val moved = pages.moveAcrossPages(0, 1, HomeEditTarget.Grid(0), 5, 7, emptyMap(), widgets, preferred = 15)
        assertEquals(15, moved[1].slots.indexOf("w"))
        assertTrue("w" !in moved[0].slots)
        // Without a preferred cell it takes the first place that fits, beside x.
        val first = pages.moveAcrossPages(0, 1, HomeEditTarget.Grid(0), 5, 7, emptyMap(), widgets)
        assertEquals(1, first[1].slots.indexOf("w"))
    }

    @Test
    fun widgetsAreNoPlaceForApps() {
        val arrangement = HomeArrangement(listOf("widget-a"), emptyMap())
        assertEquals(arrangement, arrangement.drop("app", 0) { "folder:new" })
    }

    @Test
    fun storeAddsRemovesAndRestoresWidgets() {
        val storage = object : HomeLayoutStorage {
            override fun savePages(pages: List<HomePage>, folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget>, primaryPageId: String) = Unit
            override fun savePrimaryPage(id: String) = Unit
            override fun saveColumns(columns: Int) = Unit
            override fun saveRows(rows: Int) = Unit
            override fun saveDock(keys: List<String>) = Unit
            override fun saveAutoHideDock(enabled: Boolean) = Unit
        }
        val full = HomePage("full", List(20) { "app$it" })
        val store = HomeLayoutStore(storage, HomeLayout(listOf(full, HomePage("next")), emptyMap(), "full", 5, 4, emptyMap(), null, false))

        // The first page has no room left, so the widget goes to the next one.
        assertEquals(1, store.addWidget(summary, "widget-s"))
        assertEquals(listOf("widget-s"), store.pages[1].slots)

        val before = store.snapshot()
        assertEquals(summary, store.removeWidget(1, 0))
        assertTrue(store.widgets.isEmpty())
        store.restore(before)
        assertEquals(summary, store.widgets["widget-s"])

        // With both pages full there is no room.
        repeat(3) { store.addWidget(summary, "widget-$it") }
        assertNull(store.addWidget(summary, "widget-x"))
    }

    @Test
    fun rowsCannotDropBelowWhatIsUsed() {
        val storage = object : HomeLayoutStorage {
            override fun savePages(pages: List<HomePage>, folders: Map<String, HomeFolder>, widgets: Map<String, HomeWidget>, primaryPageId: String) = Unit
            override fun savePrimaryPage(id: String) = Unit
            override fun saveColumns(columns: Int) = Unit
            override fun saveRows(rows: Int) = Unit
            override fun saveDock(keys: List<String>) = Unit
            override fun saveAutoHideDock(enabled: Boolean) = Unit
        }
        val page = HomePage("home", List(30) { EmptyHomeSlot } + "late")
        val store = HomeLayoutStore(storage, HomeLayout(listOf(page), emptyMap(), "home", 5, 7, emptyMap(), null, false))
        assertTrue(!store.changeRows(6))
        assertEquals(7, store.rows)
        assertTrue(store.changeRows(8))
    }
}
