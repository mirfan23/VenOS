package com.vendsar.venos.launcher

import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette

internal data class LauncherMenuAction(
    val label: String,
    @DrawableRes val icon: Int? = null,
    val run: () -> Unit,
)

private data class MenuShortcut(val info: ShortcutInfo, val icon: Bitmap?)

@Composable
internal fun LauncherContextMenu(
    expanded: Boolean,
    close: () -> Unit,
    actions: List<LauncherMenuAction>,
    app: LauncherApp? = null,
    showUninstall: Boolean = false,
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current
    val shortcuts by produceState(emptyList<MenuShortcut>(), expanded, app?.key) {
        if (!expanded || app == null) return@produceState
        value = emptyList()
        value = withContext(Dispatchers.IO) {
            runCatching {
                val launcher = context.getSystemService(LauncherApps::class.java)
                if (!launcher.hasShortcutHostPermission()) return@runCatching emptyList()
                val query = LauncherApps.ShortcutQuery().setPackage(app.component.packageName)
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
                val user = app.user ?: Process.myUserHandle()
                val metrics = context.resources.displayMetrics
                val pixels = (32 * metrics.density).toInt().coerceAtLeast(1)
                val appIcon by lazy {
                    runCatching {
                        launcher.getActivityList(app.component.packageName, user)
                            .firstOrNull { it.componentName == app.component }
                            ?.getBadgedIcon(metrics.densityDpi)?.toBitmap(pixels, pixels)
                    }.getOrNull()
                }
                launcher.getShortcuts(query, user).orEmpty()
                    .filter { it.isEnabled && !it.shortLabel.isNullOrBlank() &&
                        (Build.VERSION.SDK_INT < 33 || !it.isExcludedFromSurfaces(ShortcutInfo.SURFACE_LAUNCHER)) }
                    // Some apps publish one shortcut several times with other icons; keep one per label.
                    .sortedBy(ShortcutInfo::getRank)
                    .distinctBy { it.shortLabel.toString() }.take(5)
                    .map { shortcut ->
                        val icon = runCatching {
                            launcher.getShortcutBadgedIconDrawable(shortcut, metrics.densityDpi)?.toBitmap(pixels, pixels)
                        }.getOrNull()
                        MenuShortcut(shortcut, icon ?: appIcon)
                    }
            }.getOrDefault(emptyList())
        }
    }
    fun perform(action: () -> Unit) {
        close()
        runCatching(action).onFailure {
            Toast.makeText(context, R.string.msg_action_unavailable, Toast.LENGTH_SHORT).show()
        }
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = close,
        modifier = Modifier.widthIn(min = 190.dp, max = 270.dp),
        containerColor = palette.panel,
    ) {
        val iconActions = buildList {
            if (app != null) add(LauncherMenuAction(context.getString(R.string.msg_app_info), R.drawable.launcher_menu_info) {
                val user = app.user
                if (user != null) {
                    context.getSystemService(LauncherApps::class.java)
                        .startAppDetailsActivity(app.component, user, null, null)
                } else {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", app.component.packageName, null)))
                }
            })
            addAll(actions.filter { it.icon != null })
            if (showUninstall && app != null && (app.user == null || app.user == Process.myUserHandle())) {
                add(LauncherMenuAction(context.getString(R.string.msg_app_uninstall), R.drawable.launcher_menu_uninstall) {
                    @Suppress("DEPRECATION")
                    context.startActivity(
                        Intent(
                            Intent.ACTION_UNINSTALL_PACKAGE,
                            Uri.fromParts("package", app.component.packageName, null),
                        ),
                    )
                })
            }
        }
        val textActions = buildList {
            addAll(actions.filter { it.icon == null })
        }
        if (iconActions.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                iconActions.forEach { action ->
                    IconButton(onClick = { perform(action.run) }) {
                        Icon(painterResource(requireNotNull(action.icon)), action.label, tint = palette.accent)
                    }
                }
            }
            if (textActions.isNotEmpty() || shortcuts.isNotEmpty()) HorizontalDivider()
        }
        textActions.forEach { action ->
            DropdownMenuItem(text = { Text(action.label) }, onClick = { perform(action.run) })
        }
        if (textActions.isNotEmpty() && shortcuts.isNotEmpty()) HorizontalDivider()
        shortcuts.forEach { shortcut ->
            DropdownMenuItem(
                text = { Text(shortcut.info.shortLabel.toString(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    shortcut.icon?.let { Image(it.asImageBitmap(), null, Modifier.size(32.dp)) }
                },
                onClick = { perform {
                    context.getSystemService(LauncherApps::class.java).startShortcut(shortcut.info, null, null)
                } },
            )
        }
    }
}
