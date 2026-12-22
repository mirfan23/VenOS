package com.vendsar.venos.entertainment

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.floatingSheet
import com.vendsar.venos.appearance.glassBorder
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIcons

@Composable
internal fun ExtraStatsAppsDialog(
    apps: Map<String, LauncherApp>,
    selectedPackages: Set<String>,
    icons: LauncherIcons,
    dismiss: () -> Unit,
    save: (Set<String>) -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    var finishAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val closing = finishAction != null
    fun close(action: () -> Unit) {
        if (closing) return
        finishAction = action
        visibility.targetState = false
    }
    LaunchedEffect(visibility.isIdle, visibility.targetState) {
        if (visibility.isIdle && !visibility.targetState) finishAction?.invoke()
    }

    var query by rememberSaveable { mutableStateOf("") }
    var draft by rememberSaveable { mutableStateOf(ArrayList(selectedPackages)) }
    val available = remember(apps) {
        apps.values.filter { it.entertainmentCategory() == null }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, LauncherApp::label))
    }
    val matches = remember(available, query) {
        val term = query.trim()
        available.filter { it.label.contains(term, ignoreCase = true) || it.component.packageName.contains(term, ignoreCase = true) }
    }
    val listState = rememberLazyListState()
    val clearLabel = stringResource(R.string.ent_clear_search)
    LaunchedEffect(query) { listState.scrollToItem(0) }

    Dialog(onDismissRequest = { close(dismiss) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn(tween(170)) + scaleIn(tween(230), initialScale = .94f),
            exit = fadeOut(tween(140)) + scaleOut(tween(180), targetScale = .96f),
            label = "Extra apps picker",
        ) {
            Surface(
                modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 500.dp).fillMaxWidth()
                    .testTag("entertainment-extra-apps-dialog"),
                shape = RoundedCornerShape(24.dp),
                color = palette.floatingSheet(),
                border = glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .22f))),
            ) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 600.dp).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.ent_stats_edit_apps),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !closing,
                        label = { Text(stringResource(R.string.ent_search_apps)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ss_search), null, Modifier.size(20.dp)) },
                        trailingIcon = if (query.isEmpty()) null else {
                            {
                                IconButton(onClick = { query = "" }, enabled = !closing) {
                                    Text("×", Modifier.semantics { contentDescription = clearLabel }, style = MaterialTheme.typography.titleLarge)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                    )
                    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), state = listState) {
                        if (matches.isEmpty()) item {
                            Text(stringResource(R.string.ent_stats_apps_empty), Modifier.padding(vertical = 16.dp),
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        items(matches, key = { it.component.packageName }) { app ->
                            val name = app.component.packageName
                            val checked = name in draft
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                    .toggleable(checked, enabled = !closing, role = Role.Checkbox) { selected ->
                                        draft = ArrayList(draft).apply {
                                            if (selected) add(name) else remove(name)
                                        }
                                    }.padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val pixels = with(LocalDensity.current) { 36.dp.roundToPx() }
                                val bitmap by produceState(icons.cached(app, pixels), app, icons, pixels) {
                                    value = icons.cached(app, pixels) ?: icons.load(app, pixels)
                                }
                                Box(Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(palette.scrim)) {
                                    bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
                                }
                                Text(app.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Checkbox(checked, onCheckedChange = null, enabled = !closing)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { close(dismiss) }, enabled = !closing) {
                            Text(stringResource(R.string.ent_cancel))
                        }
                        TextButton(onClick = { close { save(draft.toSet()) } }, enabled = !closing) {
                            Text(stringResource(R.string.ent_stats_done), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
