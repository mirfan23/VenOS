package com.vendsar.venos.search

import java.util.Locale

/** Something the search can do straight from what was typed, besides opening a result. */
internal sealed interface SearchCommand {
    /** Sets an alarm in the clock app, at [hour] (0–23) and [minute]. */
    data class Alarm(val hour: Int, val minute: Int) : SearchCommand

    /** Starts a timer in the clock app. */
    data class Timer(val seconds: Int) : SearchCommand

    /** Turns the flashlight on or off. */
    data object Torch : SearchCommand
}

private val AlarmPattern = Regex(
    "^(?:alarm|bangunkan|bangunin|wake me up at|wake me up|wake me at|wake me)\\s+(?:jam\\s+|pukul\\s+|at\\s+)?" +
        "(\\d{1,2})(?:[.:](\\d{2}))?\\s*(pagi|siang|sore|malam|am|pm)?$",
)
private val TimerPattern = Regex("^(?:timer|hitung mundur|countdown)\\s+(.+)$")
private val DurationPart = Regex("(\\d+)\\s*([a-z]*)")
private val TorchWords = listOf("senter", "flashlight", "torch")
private const val MaxTimerSeconds = 24 * 60 * 60

/**
 * The commands [query] asks for: "alarm 5.30", "bangunkan 6 sore", "timer 10 menit", "timer 1 jam 30 menit",
 * or the start of "senter". Returns an empty list when it asks for none.
 */
internal fun searchCommands(query: String): List<SearchCommand> {
    val text = query.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
    if (text.isEmpty()) return emptyList()
    return listOfNotNull(alarm(text), timer(text), torch(text))
}

private fun alarm(text: String): SearchCommand.Alarm? {
    val match = AlarmPattern.matchEntire(text) ?: return null
    var hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].ifEmpty { "0" }.toInt()
    if (hour > 23 || minute > 59) return null
    when (match.groupValues[3]) {
        "pagi", "am" -> if (hour == 12) hour = 0 else if (hour > 12) return null
        "siang" -> if (hour in 1..5) hour += 12
        "sore", "pm" -> if (hour in 1..11) hour += 12
        "malam" -> if (hour in 6..11) hour += 12 else if (hour == 12) hour = 0
    }
    return SearchCommand.Alarm(hour, minute)
}

private fun timer(text: String): SearchCommand.Timer? {
    val rest = TimerPattern.matchEntire(text)?.groupValues?.get(1) ?: return null
    var seconds = 0L
    var consumed = 0
    for (part in DurationPart.findAll(rest)) {
        if (rest.substring(consumed, part.range.first).isNotBlank()) return null
        val amount = part.groupValues[1].toLongOrNull() ?: return null
        seconds += amount * when (part.groupValues[2]) {
            "jam", "j", "h", "hr", "hrs", "hour", "hours" -> 3600
            "", "menit", "mnt", "m", "min", "mins", "minute", "minutes" -> 60
            "detik", "dtk", "d", "s", "sec", "secs", "second", "seconds" -> 1
            else -> return null
        }
        consumed = part.range.last + 1
    }
    if (consumed == 0 || rest.substring(consumed).isNotBlank()) return null
    if (seconds !in 1..MaxTimerSeconds) return null
    return SearchCommand.Timer(seconds.toInt())
}

private fun torch(text: String): SearchCommand.Torch? =
    SearchCommand.Torch.takeIf { text.length >= 3 && TorchWords.any { it.startsWith(text) || text == "lampu $it" } }

/** A timer length split for display as hours, minutes and seconds. */
internal data class TimerParts(val hours: Int, val minutes: Int, val seconds: Int)

internal fun timerParts(seconds: Int) = TimerParts(seconds / 3600, seconds % 3600 / 60, seconds % 60)
