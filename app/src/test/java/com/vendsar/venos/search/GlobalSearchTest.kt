package com.vendsar.venos.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalSearchTest {
    @Test
    fun ranksWholeNameThenStartThenWordThenAnywhereThenKeyword() {
        assertEquals(0, matchRank("maps", "Maps"))
        assertEquals(1, matchRank("whats", "WhatsApp"))
        assertEquals(2, matchRank("store", "Play Store"))
        assertEquals(3, matchRank("tsap", "WhatsApp"))
        assertEquals(4, matchRank("wifi", "Wi-Fi", listOf("wifi", "internet")))
        assertEquals(5, matchRank("ternet", "Wi-Fi", listOf("internet")))
        assertNull(matchRank("zzz", "Maps", listOf("geo")))
    }

    @Test
    fun blankQueryMatchesNothing() {
        assertNull(matchRank("   ", "Maps"))
        assertEquals(emptyList<String>(), rankMatches(" ", listOf("Maps"), { it }))
    }

    @Test
    fun ignoresCaseAndAccents() {
        assertEquals(1, matchRank("KALEN", "Kalendér"))
    }

    @Test
    fun ordersByRankThenShorterLabelThenName() {
        val apps = listOf("Mi Calculator", "Calendar", "Cal", "Pascal", "Calculator")
        assertEquals(listOf("Cal", "Calendar", "Calculator", "Mi Calculator", "Pascal"), rankMatches("cal", apps, { it }))
    }

    @Test
    fun packageKeywordsSkipShortAndCommonWords() {
        assertEquals(listOf("whatsapp"), packageKeywords("com.whatsapp"))
        assertEquals(listOf("youtube"), packageKeywords("com.google.android.youtube"))
    }

    @Test
    fun likePatternEscapesWildcards() {
        assertEquals("%50\\%\\_off\\\\x%", likePattern(" 50%_off\\x "))
    }

    @Test
    fun enterOpensFirstAvailableKind() {
        assertEquals(TopResult.App, topResult(apps = 2, settings = 1, files = 1))
        assertEquals(TopResult.Setting, topResult(apps = 0, settings = 1, files = 1))
        assertEquals(TopResult.File, topResult(apps = 0, settings = 0, files = 3))
        assertEquals(TopResult.Web, topResult(apps = 0, settings = 0, files = 0))
    }

    @Test
    fun settingsShortcutsAreDistinctAndHaveKeywords() {
        assertEquals(SettingsShortcuts.size, SettingsShortcuts.map { it.action }.toSet().size)
        assertEquals(SettingsShortcuts.size, SettingsShortcuts.map { it.label }.toSet().size)
        assertTrue(SettingsShortcuts.all { it.keywords.isNotEmpty() })
    }

    @Test
    fun indonesianKeywordFindsEnglishLabel() {
        val found = rankMatches("baterai", SettingsShortcuts, { "Battery" }, SettingsShortcut::keywords)
        assertTrue(found.any { it.action == "android.intent.action.POWER_USAGE_SUMMARY" })
    }

    @Test
    fun historyKeepsNewestFirstWithoutDuplicates() {
        val storage = FakeStorage()
        val memory = GlobalSearchMemory(storage)
        memory.record(" maps ")
        memory.record("wifi")
        memory.record("MAPS")
        assertEquals(listOf("MAPS", "wifi"), memory.history)
        assertEquals(memory.history, storage.history)
    }

    @Test
    fun historyIgnoresBlankAndKeepsTenEntries() {
        val memory = GlobalSearchMemory(FakeStorage())
        memory.record("  ")
        assertEquals(emptyList<String>(), memory.history)
        repeat(12) { memory.record("q$it") }
        assertEquals(GlobalSearchMemory.MaxEntries, memory.history.size)
        assertEquals("q11", memory.history.first())
    }

    @Test
    fun clearHistoryIsSaved() {
        val storage = FakeStorage(history = listOf("a", "b"))
        val memory = GlobalSearchMemory(storage)
        memory.clearHistory()
        assertEquals(emptyList<String>(), memory.history)
        assertEquals(emptyList<String>(), storage.history)
    }

    @Test
    fun filePromptFlagsPersist() {
        val storage = FakeStorage()
        val memory = GlobalSearchMemory(storage)
        assertFalse(memory.filesPromptHidden)
        assertFalse(memory.filesRequested)
        memory.hideFilesPrompt()
        memory.markFilesRequested()
        val reloaded = GlobalSearchMemory(storage)
        assertTrue(reloaded.filesPromptHidden)
        assertTrue(reloaded.filesRequested)
    }

    private class FakeStorage(var history: List<String> = emptyList()) : GlobalSearchStorage {
        val flags = mutableMapOf<String, Boolean>()
        override fun loadHistory() = history
        override fun saveHistory(entries: List<String>) { history = entries }
        override fun loadFlag(key: String) = flags[key] ?: false
        override fun saveFlag(key: String, value: Boolean) { flags[key] = value }
    }
}
