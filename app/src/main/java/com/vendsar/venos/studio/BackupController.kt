package com.vendsar.venos.studio

import android.content.ContentResolver
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.vendsar.venos.R
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Reads and writes backup documents of type [D] and applies a backup to the launcher settings. */
internal interface BackupDocuments<D> {
    fun write(document: D, values: Map<String, *>)
    /** The validated settings in [document]. Throws when the file is not a usable backup. */
    fun read(document: D): Map<String, Any>
    /** Replaces the covered settings with [values]. Returns false, keeping the old settings, when that fails. */
    fun restore(values: Map<String, Any>): Boolean
}

/**
 * Backup & Restore. Export and import run off the main thread; a read backup waits in [pending] until the user
 * confirms it. [notify] shows a message, [restored] reloads the launcher after a successful restore.
 */
@Stable
internal class BackupController<D>(
    private val documents: BackupDocuments<D>,
    private val snapshot: () -> Map<String, *>,
    private val scope: CoroutineScope,
    private val notify: (message: Int) -> Unit,
    private val restored: () -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** A backup that was read and is waiting for confirmation. */
    var pending by mutableStateOf<Map<String, Any>?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    fun export(document: D) {
        // Take the snapshot now, on the main thread, so it matches what the user sees.
        val values = snapshot()
        busy = true
        scope.launch {
            val result = withContext(io) { runCatching { documents.write(document, values) } }
            busy = false
            notify(if (result.isSuccess) R.string.backup_saved else R.string.backup_export_failed)
        }
    }

    fun import(document: D) {
        busy = true
        scope.launch {
            pending = withContext(io) { runCatching { documents.read(document) }.getOrNull() }
            busy = false
            if (pending == null) notify(R.string.backup_invalid)
        }
    }

    fun confirmRestore() {
        val values = pending ?: return
        busy = true
        scope.launch {
            val success = withContext(io) { runCatching { documents.restore(values) }.getOrDefault(false) }
            busy = false
            pending = null
            notify(if (success) R.string.backup_restored else R.string.backup_restore_failed)
            if (success) restored()
        }
    }

    fun dismiss() {
        if (!busy) pending = null
    }
}

/** Backup files chosen through the Android document picker, applied to the launcher preferences. */
internal class ContentBackupDocuments(
    private val resolver: ContentResolver,
    private val preferences: SharedPreferences,
) : BackupDocuments<Uri> {
    override fun write(document: Uri, values: Map<String, *>) {
        val json = LauncherBackup.encode(values)
        requireNotNull(resolver.openOutputStream(document, "wt")).bufferedWriter().use { it.write(json) }
    }

    override fun read(document: Uri): Map<String, Any> =
        requireNotNull(resolver.openInputStream(document)).use(LauncherBackup::read)

    override fun restore(values: Map<String, Any>): Boolean = LauncherBackup.restore(preferences, values)
}

@Composable
internal fun BackupRestoreDialog(backup: BackupController<*>) {
    if (backup.pending == null) return
    AlertDialog(
        onDismissRequest = backup::dismiss,
        title = { Text(stringResource(R.string.backup_import)) },
        text = { Text(stringResource(R.string.backup_confirm)) },
        confirmButton = {
            TextButton(onClick = backup::confirmRestore, enabled = !backup.busy) {
                Text(stringResource(R.string.backup_restore_action))
            }
        },
        dismissButton = {
            TextButton(onClick = backup::dismiss, enabled = !backup.busy) {
                Text(stringResource(R.string.backup_cancel))
            }
        },
    )
}
