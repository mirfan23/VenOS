package com.vendsar.venos.search

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.WallpaperBlur
import com.vendsar.venos.launcher.AppTile
import com.vendsar.venos.launcher.LauncherApp
import com.vendsar.venos.launcher.LauncherIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

private const val TopResultCount = 5
private const val CollapsedAppRows = 4
private const val SettingRows = 4

/**
 * The global search the Home search pill opens, after HyperOS: a field at the top over the blurred Home. While it
 * is empty it shows today's date, next alarm and battery, the apps usually opened around now, and recent
 * searches. Typed text shows a calculation, commands such as an alarm or timer, apps, app shortcuts, settings
 * pages, media files when allowed, and searches inside other apps. Enter runs the first of those. It fades and slides with [position] and stays composed until that reaches 0.
 */
@Composable
internal fun GlobalSearchLayer(
    position: () -> Float,
    open: Boolean,
    resumed: Boolean,
    apps: List<LauncherApp>,
    icons: LauncherIcons,
    memory: GlobalSearchMemory,
    launchHistory: AppLaunchHistory,
    launch: (LauncherApp) -> Unit,
    close: () -> Unit,
    onDrawn: () -> Unit,
    /** False where the screen underneath already blurs the wallpaper. */
    blurWallpaper: Boolean = true,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    var query by remember { mutableStateOf(TextFieldValue("")) }
    val text = query.text.trim()
    // Result rows that did not redraw for the last letter still hold an older action; history reads this instead.
    val latestText by rememberUpdatedState(text)

    LaunchedEffect(Unit) {
        withFrameNanos { }
        onDrawn()
    }
    LaunchedEffect(open) {
        if (open) {
            // Like HyperOS, the keyboard rises after the page settles; together they would drop frames.
            snapshotFlow { position() >= 1f }.first { it }
            runCatching { focus.requestFocus() }
            keyboard?.show()
        } else keyboard?.hide()
    }
    if (blurWallpaper) WallpaperBlur(position)

    var fileAccess by remember { mutableStateOf(hasFileAccess(context)) }
    LaunchedEffect(resumed) { if (resumed) fileAccess = hasFileAccess(context) }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        memory.markFilesRequested()
        fileAccess = hasFileAccess(context)
    }
    fun requestFiles() {
        val permissions = fileSearchPermissions()
        val blocked = memory.filesRequested && activity != null &&
            permissions.none { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }
        if (blocked) {
            startFirst(context, listOf(appDetails(context)))
        } else permissionRequest.launch(permissions)
    }

    val appMatches = remember(apps, text) {
        if (text.isEmpty()) emptyList()
        else rankMatches(text, apps, LauncherApp::displayName) { packageKeywords(it.component.packageName) }
    }
    val configuration = LocalConfiguration.current
    val settingMatches = remember(text, configuration) {
        rankMatches(text, SettingsShortcuts, { context.getString(it.label) }, SettingsShortcut::keywords).take(SettingRows)
    }
    var fileResults by remember { mutableStateOf<Pair<String, List<FileResult>>>("" to emptyList()) }
    LaunchedEffect(text, fileAccess) {
        if (text.isEmpty() || !fileAccess) {
            fileResults = text to emptyList()
            return@LaunchedEffect
        }
        delay(150)
        fileResults = text to searchFiles(context.contentResolver, text)
    }
    val files = fileResults.second.takeIf { fileResults.first == text }.orEmpty()
    val calculation = remember(text) { calculate(text) }
    val (toggleTorch, torchOn) = rememberTorch(open)
    val commands = remember(text, torchOn) {
        searchCommands(text).filter { it != SearchCommand.Torch || torchOn != null }
    }
    var shortcuts by remember { mutableStateOf(emptyList<SearchShortcut>()) }
    LaunchedEffect(open, apps) { if (open) shortcuts = loadSearchShortcuts(context, apps) }
    val shortcutMatches = remember(text, shortcuts) {
        if (text.isEmpty()) emptyList() else rankMatches(text, shortcuts, SearchShortcut::label, SearchShortcut::keywords)
    }
    val suggestions = remember(open, apps) {
        if (!open) return@remember emptyList()
        val byKey = apps.associateBy(LauncherApp::key)
        launchHistory.suggestions(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), byKey.keys, SuggestionCount)
            .mapNotNull(byKey::get)
    }
    val targets = remember(apps) {
        AppSearchTarget.entries.mapNotNull { target ->
            if (target.packageName == null) target to null
            else apps.firstOrNull { it.component.packageName == target.packageName && it.profileSerial == null }
                ?.let { target to it }
        }
    }

    fun failed() = Toast.makeText(context, R.string.search_open_failed, Toast.LENGTH_SHORT).show()
    fun openApp(app: LauncherApp) {
        memory.record(latestText)
        launch(app)
    }
    fun openIntents(intents: List<Intent>) {
        memory.record(latestText)
        if (startFirst(context, intents)) close() else failed()
    }
    fun openSetting(setting: SettingsShortcut) =
        openIntents(listOf(Intent(setting.action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)))
    fun openFile(file: FileResult) = openIntents(listOf(openFileIntent(file)))
    fun searchIn(target: AppSearchTarget) = openIntents(target.intents(latestText))
    fun copy(result: Calculation) {
        memory.record(latestText)
        copyCalculation(context, result)
    }
    fun runCommand(command: SearchCommand) {
        if (command == SearchCommand.Torch) {
            if (!toggleTorch()) failed()
        } else openIntents(commandIntents(command))
    }
    fun openShortcut(shortcut: SearchShortcut) {
        memory.record(latestText)
        if (startShortcut(context, shortcut)) close() else failed()
    }
    fun openTop() {
        if (text.isEmpty()) return
        calculation?.let { return copy(it) }
        commands.firstOrNull { it != SearchCommand.Torch }?.let { return runCommand(it) }
        if (appMatches.isEmpty() && settingMatches.isEmpty() && files.isEmpty()) {
            shortcutMatches.firstOrNull()?.let { return openShortcut(it) }
            if (SearchCommand.Torch in commands) return runCommand(SearchCommand.Torch)
        }
        when (topResult(appMatches.size, settingMatches.size, files.size)) {
            TopResult.App -> openApp(appMatches.first())
            TopResult.Setting -> openSetting(settingMatches.first())
            TopResult.File -> openFile(files.first())
            TopResult.Web -> searchIn(AppSearchTarget.Web)
        }
    }

    val list = rememberLazyListState()
    LaunchedEffect(text) { if (list.firstVisibleItemIndex > 0) list.scrollToItem(0) }
    val hideKeyboardOnDrag = remember(keyboard) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) keyboard?.hide()
                return Offset.Zero
            }
        }
    }
    val palette = LocalLauncherPalette.current
    val closeLabel = stringResource(R.string.search_close)
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = position().coerceIn(0f, 1f) }
            .background(palette.scrim.copy(alpha = .46f))
            .clickable(interactionSource = null, indication = null, onClickLabel = closeLabel, onClick = close)
            .then(if (!open) Modifier.semantics { hideFromAccessibility() } else Modifier),
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(horizontal = 16.dp)
                .graphicsLayer { translationY = (1f - position().coerceIn(0f, 1f)) * -28.dp.toPx() },
        ) {
            Spacer(Modifier.height(12.dp))
            SearchField(
                query = query,
                onQueryChange = { query = it },
                focus = focus,
                showOpenHint = text.isNotEmpty() && calculation == null && commands.none { it != SearchCommand.Torch } &&
                    (appMatches.isNotEmpty() || settingMatches.isNotEmpty() || files.isNotEmpty()),
                onSearch = ::openTop,
                onFocusTap = {
                    runCatching { focus.requestFocus() }
                    keyboard?.show()
                },
            )
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f).nestedScroll(hideKeyboardOnDrag),
                state = list,
                contentPadding = PaddingValues(
                    top = 12.dp, bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (text.isEmpty()) {
                    item(key = "today") { TodayCard(open, Modifier.animateItem(), ::openIntents) }
                    if (suggestions.isNotEmpty()) {
                        item(key = "suggestions") { SuggestionsCard(suggestions, icons, Modifier.animateItem(), launch) }
                    }
                    if (memory.history.isNotEmpty()) {
                        item(key = "history") {
                            HistoryCard(memory.history, Modifier.animateItem(), memory::clearHistory) { entry ->
                                query = TextFieldValue(entry, TextRange(entry.length))
                            }
                        }
                    } else {
                        item(key = "empty") {
                            Text(
                                stringResource(R.string.search_empty_hint),
                                Modifier.animateItem().padding(horizontal = 8.dp),
                                color = Color.White.copy(alpha = .62f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    return@LazyColumn
                }
                if (calculation != null) {
                    item(key = "calculator") {
                        CalculatorCard(text, calculation, Modifier.animateItem()) { copy(calculation) }
                    }
                }
                if (commands.isNotEmpty()) {
                    item(key = "commands") { CommandsCard(commands, torchOn, Modifier.animateItem(), ::runCommand) }
                }
                val top = appMatches.take(TopResultCount)
                if (top.isNotEmpty()) {
                    item(key = "top") {
                        SearchCard(stringResource(R.string.search_top_results), Modifier.animateItem()) {
                            Row(Modifier.fillMaxWidth()) {
                                top.forEach { app ->
                                    AppTile(app, icons, Modifier.weight(1f), launch = { openApp(app) })
                                }
                                repeat(TopResultCount - top.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                val more = appMatches.drop(TopResultCount)
                if (more.isNotEmpty()) {
                    item(key = "apps") { MoreAppsCard(more, icons, Modifier.animateItem(), ::openApp) }
                }
                if (shortcutMatches.isNotEmpty()) {
                    item(key = "shortcuts") { ShortcutsCard(shortcutMatches, Modifier.animateItem(), ::openShortcut) }
                }
                if (settingMatches.isNotEmpty()) {
                    item(key = "settings") {
                        SearchCard(stringResource(R.string.search_settings), Modifier.animateItem()) {
                            settingMatches.forEach { setting ->
                                ResultRow(stringResource(setting.label), null, onClick = { openSetting(setting) }) {
                                    SymbolBadge(R.drawable.ss_settings)
                                }
                            }
                        }
                    }
                }
                val nothing = appMatches.isEmpty() && settingMatches.isEmpty() && files.isEmpty() &&
                    shortcutMatches.isEmpty() && calculation == null && commands.isEmpty()
                if (nothing) {
                    item(key = "none") {
                        Text(
                            stringResource(R.string.search_no_results, text),
                            Modifier.animateItem().padding(horizontal = 8.dp),
                            color = Color.White.copy(alpha = .62f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                if (files.isNotEmpty()) {
                    item(key = "files") {
                        SearchCard(stringResource(R.string.search_files), Modifier.animateItem()) {
                            files.forEach { file -> FileRow(file) { openFile(file) } }
                        }
                    }
                } else if (!fileAccess && !memory.filesPromptHidden) {
                    item(key = "files-permission") {
                        FilesPermissionCard(
                            blocked = memory.filesRequested,
                            modifier = Modifier.animateItem(),
                            allow = ::requestFiles,
                            hide = memory::hideFilesPrompt,
                        )
                    }
                }
                item(key = "in-apps") {
                    SearchCard(stringResource(R.string.search_in_apps, text), Modifier.animateItem()) {
                        Row(Modifier.fillMaxWidth()) {
                            targets.forEach { (target, app) ->
                                if (app != null) {
                                    AppTile(app, icons, Modifier.weight(1f), launch = { searchIn(target) })
                                } else {
                                    WebTile(Modifier.weight(1f)) { searchIn(target) }
                                }
                            }
                            repeat(TopResultCount - targets.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

private fun appDetails(context: Context) = Intent(
    Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null),
).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

@Composable
private fun SearchField(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    focus: FocusRequester,
    showOpenHint: Boolean,
    onSearch: () -> Unit,
    onFocusTap: () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(50)
    val hint = stringResource(R.string.search_field_hint)
    val openHint = stringResource(R.string.search_open_hint)
    val hintColor = Color.White.copy(alpha = .50f)
    Row(
        Modifier.fillMaxWidth().height(52.dp)
            .background(Color.White.copy(alpha = .16f), shape)
            .border(.5.dp, Color.White.copy(alpha = .24f), shape)
            .pointerInput(Unit) { detectTapGestures { onFocusTap() } }
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ss_search), null, Modifier.size(18.dp), tint = Color.White.copy(alpha = .86f))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = hint },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
            cursorBrush = SolidColor(palette.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            visualTransformation = if (showOpenHint) SuffixHint(openHint, hintColor) else VisualTransformation.None,
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.text.isEmpty()) {
                        Text(hint, color = hintColor, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    field()
                }
            },
        )
        if (query.text.isNotEmpty()) {
            val clear = stringResource(R.string.search_clear_text)
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(50))
                    .clickable(role = Role.Button, onClickLabel = clear) { onQueryChange(TextFieldValue("")) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.search_clear), clear, Modifier.size(18.dp), tint = Color.White.copy(alpha = .80f))
            }
        }
    }
}

/** Shows [suffix] after the typed text without making it part of the value, like HyperOS's "— Open". */
private data class SuffixHint(val suffix: String, val color: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val length = text.length
        val shown = buildAnnotatedString {
            append(text)
            withStyle(SpanStyle(color = color)) { append(suffix) }
        }
        return TransformedText(shown, object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset
            override fun transformedToOriginal(offset: Int) = offset.coerceAtMost(length)
        })
    }
}

/** A soft glass card. It takes taps so those between its rows do not close the search. */
@Composable
internal fun SearchCard(
    title: String?,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.fillMaxWidth()
            .background(Color.White.copy(alpha = .10f), shape)
            .border(.5.dp, Color.White.copy(alpha = .14f), shape)
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(10.dp),
    ) {
        if (title != null) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp).height(32.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title, Modifier.weight(1f), color = Color.White.copy(alpha = .72f),
                    style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                action?.invoke()
            }
        }
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryCard(history: List<String>, modifier: Modifier, clear: () -> Unit, choose: (String) -> Unit) {
    val clearLabel = stringResource(R.string.search_clear_history)
    SearchCard(
        stringResource(R.string.search_history), modifier,
        action = {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClickLabel = clearLabel, onClick = clear),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.search_delete), clearLabel, Modifier.size(18.dp), tint = Color.White.copy(alpha = .72f))
            }
        },
    ) {
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp).animateContentSize(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            history.forEach { entry ->
                val shape = RoundedCornerShape(50)
                Text(
                    entry,
                    Modifier.clip(shape).background(Color.White.copy(alpha = .12f), shape).clickable { choose(entry) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    color = Color.White.copy(alpha = .90f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MoreAppsCard(apps: List<LauncherApp>, icons: LauncherIcons, modifier: Modifier, open: (LauncherApp) -> Unit) {
    var expanded by remember(apps) { mutableStateOf(false) }
    val shown = if (expanded) apps else apps.take(CollapsedAppRows)
    SearchCard(stringResource(R.string.search_apps), modifier) {
        Column(Modifier.animateContentSize(tween(220, easing = FastOutSlowInEasing))) {
            shown.forEach { app ->
                ResultRow(app.displayName, null, onClick = { open(app) }) { SmallAppIcon(app, icons, 36.dp) }
            }
        }
        if (apps.size > CollapsedAppRows) {
            Text(
                if (expanded) stringResource(R.string.search_show_less) else stringResource(R.string.search_show_all, apps.size),
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { expanded = !expanded }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                color = LocalLauncherPalette.current.accent,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun FilesPermissionCard(blocked: Boolean, modifier: Modifier, allow: () -> Unit, hide: () -> Unit) {
    val accent = LocalLauncherPalette.current.accent
    SearchCard(null, modifier) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.Top) {
            SymbolBadge(R.drawable.search_media)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.search_files_title), color = Color.White, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(stringResource(R.string.search_files_body), color = Color.White.copy(alpha = .66f), style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 52.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CardButton(stringResource(R.string.search_files_hide), Color.White.copy(alpha = .72f), hide)
            CardButton(
                stringResource(if (blocked) R.string.search_files_settings else R.string.search_files_allow), accent, allow,
            )
        }
    }
}

@Composable
private fun CardButton(label: String, color: Color, onClick: () -> Unit) {
    Text(
        label,
        Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        color = color,
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
internal fun ResultRow(title: String, subtitle: String?, onClick: () -> Unit, leading: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { leading() }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(
                    subtitle, color = Color.White.copy(alpha = .58f), style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun SymbolBadge(icon: Int) {
    Box(
        Modifier.size(36.dp).background(Color.White.copy(alpha = .14f), RoundedCornerShape(50)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, Modifier.size(19.dp), tint = Color.White.copy(alpha = .88f))
    }
}

@Composable
private fun SmallAppIcon(app: LauncherApp, icons: LauncherIcons, size: Dp) {
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    var bitmap by remember(icons, app, pixels) { mutableStateOf(icons.cached(app, pixels)) }
    LaunchedEffect(icons, app, pixels) { if (bitmap == null) bitmap = icons.load(app, pixels) }
    val image = remember(bitmap) { bitmap?.asImageBitmap() }
    if (image != null) Image(image, null, Modifier.size(size))
}

@Composable
private fun FileRow(file: FileResult, onClick: () -> Unit) {
    val context = LocalContext.current
    val pixels = with(LocalDensity.current) { 40.dp.roundToPx() }
    var thumbnail by remember(file.uri) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(file.uri) { thumbnail = fileThumbnail(context.contentResolver, file, pixels) }
    val subtitle = listOfNotNull(Formatter.formatShortFileSize(context, file.size), file.folder).joinToString(" · ")
    ResultRow(file.name, subtitle, onClick) {
        val image = remember(thumbnail) { thumbnail?.asImageBitmap() }
        if (image != null) {
            Image(
                image, null,
                Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
        } else SymbolBadge(if (file.visual) R.drawable.search_media else R.drawable.search_file)
    }
}

@Composable
private fun WebTile(modifier: Modifier, onClick: () -> Unit) {
    val label = stringResource(R.string.search_web)
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(50.dp).background(Color.White.copy(alpha = .16f), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.search_web), null, Modifier.size(26.dp), tint = Color.White)
        }
        Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}
