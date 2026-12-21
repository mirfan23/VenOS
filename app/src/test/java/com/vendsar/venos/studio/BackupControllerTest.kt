package com.vendsar.venos.studio

import com.vendsar.venos.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupControllerTest {
    private class FakeDocuments : BackupDocuments<String> {
        val files = mutableMapOf<String, Map<String, *>>()
        var failWrite = false
        var restoreResult = true
        var restoredValues: Map<String, Any>? = null
        var whileWorking: () -> Unit = {}

        override fun write(document: String, values: Map<String, *>) {
            whileWorking()
            if (failWrite) error("disk full")
            files[document] = values
        }

        @Suppress("UNCHECKED_CAST")
        override fun read(document: String): Map<String, Any> {
            whileWorking()
            return requireNotNull(files[document]) as Map<String, Any>
        }

        override fun restore(values: Map<String, Any>): Boolean {
            whileWorking()
            restoredValues = values
            return restoreResult
        }
    }

    private val documents = FakeDocuments()
    private val messages = mutableListOf<Int>()
    private var reloads = 0
    private var settings: Map<String, *> = mapOf("home_grid_columns" to 4)

    private val backup = BackupController(
        documents,
        snapshot = { settings },
        scope = CoroutineScope(Dispatchers.Unconfined),
        notify = { messages += it },
        restored = { reloads++ },
        io = Dispatchers.Unconfined,
    )

    @Test
    fun exportWritesTheSettingsAsTheyWereWhenTheUserChoseTheFile() {
        documents.whileWorking = {
            assertTrue(backup.busy)
            settings = mapOf("home_grid_columns" to 5)
        }

        backup.export("backup.json")

        assertEquals(mapOf("home_grid_columns" to 4), documents.files["backup.json"])
        assertFalse(backup.busy)
        assertEquals(listOf(R.string.backup_saved), messages)
    }

    @Test
    fun aFailedExportIsReported() {
        documents.failWrite = true

        backup.export("backup.json")

        assertFalse(backup.busy)
        assertEquals(listOf(R.string.backup_export_failed), messages)
    }

    @Test
    fun importingWaitsForConfirmationBeforeChangingAnything() {
        documents.files["backup.json"] = mapOf("auto_hide_dock" to true)

        backup.import("backup.json")

        assertEquals(mapOf("auto_hide_dock" to true), backup.pending)
        assertNull(documents.restoredValues)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun anUnreadableFileIsReportedAndNothingWaits() {
        backup.import("missing.json")

        assertNull(backup.pending)
        assertFalse(backup.busy)
        assertEquals(listOf(R.string.backup_invalid), messages)
    }

    @Test
    fun confirmingRestoresTheBackupAndReloadsTheLauncher() {
        documents.files["backup.json"] = mapOf("auto_hide_dock" to true)
        backup.import("backup.json")

        backup.confirmRestore()

        assertEquals(mapOf("auto_hide_dock" to true), documents.restoredValues)
        assertNull(backup.pending)
        assertEquals(listOf(R.string.backup_restored), messages)
        assertEquals(1, reloads)
    }

    @Test
    fun aFailedRestoreIsReportedWithoutReloading() {
        documents.files["backup.json"] = mapOf("auto_hide_dock" to true)
        backup.import("backup.json")
        documents.restoreResult = false

        backup.confirmRestore()

        assertNull(backup.pending)
        assertEquals(listOf(R.string.backup_restore_failed), messages)
        assertEquals(0, reloads)
    }

    @Test
    fun theConfirmationCannotBeDismissedWhileRestoring() {
        documents.files["backup.json"] = mapOf("auto_hide_dock" to true)
        backup.import("backup.json")
        documents.whileWorking = {
            backup.dismiss()
            assertEquals(mapOf("auto_hide_dock" to true), backup.pending)
        }

        backup.confirmRestore()

        assertEquals(1, reloads)
    }

    @Test
    fun dismissingDropsTheWaitingBackup() {
        documents.files["backup.json"] = mapOf("auto_hide_dock" to true)
        backup.import("backup.json")

        backup.dismiss()
        backup.confirmRestore()

        assertNull(backup.pending)
        assertNull(documents.restoredValues)
    }
}
