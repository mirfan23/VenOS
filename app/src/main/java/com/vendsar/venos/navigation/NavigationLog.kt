package com.vendsar.venos.navigation

import android.content.Context
import androidx.core.content.edit
import java.text.DateFormat
import java.util.Date

internal object NavigationLog {
    private const val Limit = 80
    private const val Entries = "entries"
    private const val Failures = "failures"
    private const val ActiveProcess = "active_process"
    private val processToken = java.util.UUID.randomUUID().toString()

    private fun preferences(context: Context) =
        context.getSharedPreferences("navigation_diagnostics", Context.MODE_PRIVATE)

    @Synchronized
    fun record(context: Context, message: String, failure: Boolean = false) {
        val prefs = preferences(context)
        val entry = "${System.currentTimeMillis()}|$message"
        fun append(key: String) = prefs.getString(key, "").orEmpty().lineSequence()
            .filter(String::isNotEmpty).plus(entry).toList().takeLast(Limit).joinToString("\n")
        prefs.edit {
            putString(Entries, append(Entries))
            if (failure) putString(Failures, append(Failures))
        }
    }

    @Synchronized
    fun detectUnexpectedStop(context: Context) {
        val prefs = preferences(context)
        val previous = prefs.getString(ActiveProcess, null)
        if (previous != null && previous != processToken) {
            record(context, "Sesi sebelumnya berakhir tanpa laporan berhenti dari layanan. Waktu kejadian tidak diketahui.", failure = true)
            prefs.edit { remove(ActiveProcess) }
        }
    }

    @Synchronized
    fun serviceStarted(context: Context) {
        detectUnexpectedStop(context)
        preferences(context).edit { putString(ActiveProcess, processToken) }
    }

    @Synchronized
    fun serviceStopped(context: Context) {
        preferences(context).edit { remove(ActiveProcess) }
    }

    fun recordStage(context: Context, key: String, message: String) {
        preferences(context).edit { putString(key, "${System.currentTimeMillis()}|$message") }
    }

    fun lastStage(context: Context, key: String): String? =
        preferences(context).getString(key, null)?.let(::formatEntry)

    private fun formatEntry(row: String): String? {
        val time = row.substringBefore('|').toLongOrNull() ?: return null
        val format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM)
        return "${format.format(Date(time))} · ${row.substringAfter('|')}"
    }

    fun read(context: Context, failuresOnly: Boolean = false): List<String> {
        return preferences(context).getString(if (failuresOnly) Failures else Entries, "").orEmpty()
            .lineSequence().mapNotNull(::formatEntry).toList().asReversed()
    }
}
