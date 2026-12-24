package com.vendsar.venos.search

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchExtrasTest {
    private fun result(text: String) = calculate(text)?.plain

    @Test
    fun calculatesArithmeticWithPrecedenceAndParentheses() {
        assertEquals("375000", result("125000*3"))
        assertEquals("14", result("2 + 3 × 4"))
        assertEquals("20", result("(2 + 3) x 4"))
        assertEquals("2.5", result("10 / 4"))
        assertEquals("1024", result("2^10"))
        assertEquals("-2", result("-5 + 3"))
        assertEquals("0.3", result("0.1 + 0.2"))
    }

    @Test
    fun readsIndonesianNumbersAndAmounts() {
        assertEquals("7500", result("2.500 * 3"))
        assertEquals("5", result("2,5 * 2"))
        assertEquals("1500000", result("1.250.000 + 250.000"))
        assertEquals("200000", result("50rb x 4"))
        assertEquals("3000000", result("1,5jt * 2"))
        assertEquals("2000", result("1k + 1 ribu"))
    }

    @Test
    fun takesPercentagesAsPeopleSayThem() {
        assertEquals("12000", result("15% dari 80000"))
        assertEquals("12000", result("15% of 80000"))
        assertEquals("88000", result("80000 + 10%"))
        assertEquals("72000", result("80.000 - 10%"))
        assertEquals("8000", result("80000 * 10%"))
    }

    @Test
    fun leavesTextThatIsNotACalculation() {
        assertNull(calculate("2026"))
        assertNull(calculate("whatsapp"))
        assertNull(calculate("5 +"))
        assertNull(calculate("1 / 0"))
        assertNull(calculate("0812-3456-7890"))
        assertNull(calculate("alarm 5.30"))
        assertNull(calculate("50%"))
    }

    @Test
    fun formatsTheAnswerForTheAppLanguage() {
        val answer = Calculation(BigDecimal("1234567.5"))
        assertEquals("1.234.567,5", formatCalculation(answer, Locale.forLanguageTag("id")))
        assertEquals("1,234,567.5", formatCalculation(answer, Locale.ENGLISH))
    }

    @Test
    fun readsAlarmCommandsInIndonesianAndEnglish() {
        assertEquals(listOf(SearchCommand.Alarm(5, 30)), searchCommands("alarm 5.30"))
        assertEquals(listOf(SearchCommand.Alarm(6, 0)), searchCommands("Bangunkan jam 6"))
        assertEquals(listOf(SearchCommand.Alarm(17, 15)), searchCommands("alarm 5:15 sore"))
        assertEquals(listOf(SearchCommand.Alarm(20, 0)), searchCommands("alarm 8 malam"))
        assertEquals(listOf(SearchCommand.Alarm(0, 0)), searchCommands("alarm 12 am"))
        assertEquals(listOf(SearchCommand.Alarm(13, 0)), searchCommands("alarm 1 siang"))
        assertEquals(listOf(SearchCommand.Alarm(7, 45)), searchCommands("wake me up at 7:45"))
        assertEquals(emptyList<SearchCommand>(), searchCommands("alarm 25"))
        assertEquals(emptyList<SearchCommand>(), searchCommands("alarm"))
    }

    @Test
    fun readsTimerLengths() {
        assertEquals(listOf(SearchCommand.Timer(600)), searchCommands("timer 10 menit"))
        assertEquals(listOf(SearchCommand.Timer(5400)), searchCommands("timer 1 jam 30 menit"))
        assertEquals(listOf(SearchCommand.Timer(90)), searchCommands("timer 90 detik"))
        assertEquals(listOf(SearchCommand.Timer(300)), searchCommands("timer 5"))
        assertEquals(listOf(SearchCommand.Timer(3930)), searchCommands("countdown 1h5m30s"))
        assertEquals(emptyList<SearchCommand>(), searchCommands("timer 0"))
        assertEquals(emptyList<SearchCommand>(), searchCommands("timer masak"))
        assertEquals(TimerParts(1, 30, 0), timerParts(5400))
    }

    @Test
    fun offersTheFlashlightFromThreeLetters() {
        assertEquals(listOf(SearchCommand.Torch), searchCommands("sen"))
        assertEquals(listOf(SearchCommand.Torch), searchCommands("Flashlight"))
        assertEquals(listOf(SearchCommand.Torch), searchCommands("lampu senter"))
        assertEquals(emptyList<SearchCommand>(), searchCommands("se"))
        assertEquals(emptyList<SearchCommand>(), searchCommands("sensor"))
    }

    private class MemoryStorage(var saved: Map<String, FloatArray> = emptyMap()) : AppLaunchStorage {
        override fun load() = saved.mapValues { it.value.copyOf() }
        override fun save(launches: Map<String, FloatArray>) {
            saved = launches.mapValues { it.value.copyOf() }
        }
    }

    @Test
    fun suggestsTheAppsUsuallyOpenedAroundThisHour() {
        val storage = MemoryStorage()
        val history = AppLaunchHistory(storage)
        repeat(5) { history.record("news", 7) }
        repeat(5) { history.record("games", 21) }
        history.record("bank", 8)
        val all = setOf("news", "games", "bank")
        assertEquals("news", history.suggestions(7, all, 5).first())
        assertEquals("games", history.suggestions(21, all, 5).first())
        // The hour next to a habit counts too, and a removed app is never suggested.
        assertEquals("news", history.suggestions(8, setOf("news", "games"), 5).first())
        assertEquals(2, history.suggestions(12, setOf("news", "games"), 1 + 1).size)
        // What was learned is kept.
        assertEquals("games", AppLaunchHistory(storage).suggestions(21, all, 1).single())
    }

    @Test
    fun keepsOnlyTheMostUsedApps() {
        val storage = MemoryStorage()
        val history = AppLaunchHistory(storage)
        repeat(3) { history.record("kept", 9) }
        repeat(AppLaunchHistory.MaxApps + 5) { history.record("app$it", 9) }
        assertEquals(AppLaunchHistory.MaxApps, storage.saved.size)
        assertTrue("kept" in storage.saved)
        history.forget("kept")
        assertTrue("kept" !in storage.saved)
    }
}
