package com.vendsar.venos.drawer

import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONObject
import java.util.UUID
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.GlassStyle
import com.vendsar.venos.appearance.glassBorder
import com.vendsar.venos.appearance.inset
import com.vendsar.venos.appearance.sheet
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIcons

internal data class DrawerFolders(
    val titles: Map<String, String> = emptyMap(),
    val assignments: Map<String, String> = emptyMap(),
) {
    /** Folder ids in display order: the built-in groups, then the user's own folders. */
    private val ids: Set<String> = DrawerGroup.entries.map { it.name }.toSet() + titles.keys.filter { it.startsWith("custom:") }

    /** Folder titles by id. Built-in groups keep a renamed title, otherwise they follow the app language. */
    fun names(context: Context): Map<String, String> =
        DrawerGroup.entries.associate { it.name to (titles[it.name] ?: context.getString(it.label)) } +
            titles.filterKeys { it.startsWith("custom:") }

    fun groupOf(app: LauncherApp): String? = assignments[app.key]?.takeIf { it in ids }
        ?: if (app.key in assignments) null else drawerGroup(app.component.packageName, app.category)?.name

    fun encode(): String = JSONObject()
        .put("titles", JSONObject(titles)).put("assignments", JSONObject(assignments)).toString()

    companion object {
        fun read(value: String?): DrawerFolders = runCatching {
            val json = JSONObject(value ?: "{}")
            fun readMap(key: String): Map<String, String> {
                val data = json.optJSONObject(key) ?: return emptyMap()
                return data.keys().asSequence().associateWith { data.getString(it) }
            }
            DrawerFolders(readMap("titles"), readMap("assignments"))
        }.getOrDefault(DrawerFolders())
    }
}

@Composable
internal fun DrawerFolderEditor(
    settings: DrawerFolders,
    apps: List<LauncherApp>,
    focusedFolder: String?,
    icons: LauncherIcons,
    save: (DrawerFolders) -> Unit,
    close: () -> Unit,
    grouped: Boolean = false,
    setGrouped: (Boolean) -> Unit = {},
) {
    val palette = LocalLauncherPalette.current
    val folderNames = settings.names(LocalContext.current)
    val groups = remember(apps, settings) { apps.groupBy(settings::groupOf) }
    var appsTab by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(focusedFolder) }
    var editingName by rememberSaveable { mutableStateOf(focusedFolder != null) }
    var name by rememberSaveable { mutableStateOf(focusedFolder?.let(folderNames::get).orEmpty()) }
    var query by rememberSaveable { mutableStateOf("") }
    var editingApp by remember { mutableStateOf<String?>(null) }
    val listed = remember(apps, query) {
        apps.filter { it.displayName.contains(query.trim(), ignoreCase = true) }
    }
    fun editName(id: String?) {
        selected = id
        name = id?.let(folderNames::get).orEmpty()
        editingName = true
    }

    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp).widthIn(max = 500.dp)
                .fillMaxWidth().fillMaxHeight(.83f),
            shape = RoundedCornerShape(28.dp),
            color = palette.sheet(),
            contentColor = Color.White,
            border = glassBorder(),
        ) {
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(palette.accent.copy(alpha = .16f), Color.Transparent)))
                        .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.drawer_gear), null, Modifier.size(22.dp), tint = palette.accent)
                        Text(stringResource(R.string.ui_drawer_settings), Modifier.weight(1f).padding(start = 10.dp),
                            style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = close) { Text(stringResource(R.string.launcher_done), color = palette.accent) }
                    }
                    Text(stringResource(R.string.drawer_all_tab_view), style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = .75f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !grouped, onClick = { setGrouped(false) }, label = { Text(stringResource(R.string.drawer_view_list)) })
                        FilterChip(selected = grouped, onClick = { setGrouped(true) }, label = { Text(stringResource(R.string.drawer_view_grouped)) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !appsTab, onClick = { appsTab = false }, label = { Text(stringResource(R.string.drawer_manage_folders)) })
                        FilterChip(selected = appsTab, onClick = { appsTab = true }, label = { Text(stringResource(R.string.drawer_move_apps)) })
                    }
                }

                AnimatedContent(
                    targetState = appsTab,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "Bagian pengelola folder",
                ) { showApps ->
                    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (showApps) {
                            OutlinedTextField(
                                query, { query = it }, Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.ent_search_apps)) }, shape = RoundedCornerShape(18.dp), singleLine = true,
                                leadingIcon = { Icon(painterResource(R.drawable.ss_search), null, Modifier.size(20.dp), tint = palette.accent) },
                            )
                            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                items(listed, key = LauncherApp::key) { app ->
                                    Box {
                                        val location = settings.groupOf(app)?.let(folderNames::get) ?: stringResource(R.string.drawer_no_folder)
                                        EditorRow(
                                            title = app.displayName, detail = location, action = stringResource(R.string.drawer_move),
                                            onClick = { editingApp = app.key },
                                            icon = { EditorAppIcon(app, icons) },
                                        )
                                        DropdownMenu(expanded = editingApp == app.key, onDismissRequest = { editingApp = null }) {
                                            DropdownMenuItem(text = { Text(stringResource(R.string.drawer_no_folder)) }, onClick = {
                                                save(settings.copy(assignments = settings.assignments + (app.key to "")))
                                                editingApp = null
                                            })
                                            DropdownMenuItem(text = { Text(stringResource(R.string.drawer_auto_category)) }, onClick = {
                                                save(settings.copy(assignments = settings.assignments - app.key))
                                                editingApp = null
                                            })
                                            folderNames.forEach { (id, title) ->
                                                DropdownMenuItem(text = { Text(title) }, onClick = {
                                                    save(settings.copy(assignments = settings.assignments + (app.key to id)))
                                                    editingApp = null
                                                })
                                            }
                                        }
                                    }
                                }
                                if (listed.isEmpty()) item { Text(stringResource(R.string.drawer_no_match), Modifier.padding(12.dp)) }
                            }
                        } else {
                            if (editingName) {
                                OutlinedTextField(
                                    name, { name = it.take(32) }, Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(R.string.ui_folder_name)) }, shape = RoundedCornerShape(18.dp), singleLine = true,
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { editingName = false }) { Text(stringResource(R.string.ent_cancel)) }
                                    Button(
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.scrim),
                                        enabled = name.isNotBlank(),
                                        onClick = {
                                            val id = selected ?: "custom:${UUID.randomUUID()}"
                                            save(settings.copy(titles = settings.titles + (id to name.trim())))
                                            editingName = false
                                        },
                                    ) { Text(stringResource(if (selected == null) R.string.drawer_folder_create else R.string.drawer_folder_rename)) }
                                }
                            } else {
                                EditorRow(stringResource(R.string.drawer_new_folder), detail = null, action = "+", onClick = { editName(null) }) {
                                    Icon(painterResource(R.drawable.ss_folder), null, Modifier.size(22.dp), tint = palette.accent)
                                }
                            }
                            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                items(folderNames.entries.toList(), key = { it.key }) { (id, title) ->
                                    val members = groups[id].orEmpty()
                                    EditorRow(title, pluralStringResource(R.plurals.drawer_folder_app_count, members.size, members.size), stringResource(R.string.home_folder_edit_short), { editName(id) }) {
                                        if (members.isNotEmpty()) EditorAppIcon(members.first(), icons)
                                        else Icon(painterResource(R.drawable.ss_folder), null, Modifier.size(20.dp), tint = palette.accent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorRow(
    title: String,
    detail: String?,
    action: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = action, onClick = onClick),
        shape = RoundedCornerShape(15.dp), color = if (palette.style == GlassStyle.Default) palette.glass else palette.inset,
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(35.dp).background(palette.scrim, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center) { icon() }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium)
                if (detail != null) Text(detail, color = Color.White.copy(alpha = .68f), maxLines = 1,
                    overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
            }
            Text(action, color = palette.accent, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun EditorAppIcon(app: LauncherApp, icons: LauncherIcons) {
    val pixels = with(LocalDensity.current) { 26.dp.roundToPx() }
    var bitmap by remember(app, icons, pixels) { mutableStateOf(icons.cached(app, pixels)) }
    LaunchedEffect(app, icons, pixels) { if (bitmap == null) bitmap = icons.load(app, pixels) }
    bitmap?.let { Image(it.asImageBitmap(), null, Modifier.size(26.dp)) }
}
