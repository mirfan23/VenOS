package com.vendsar.venos.entertainment

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.floatingSheet
import com.vendsar.venos.appearance.glassBorder
import com.vendsar.venos.launcher.LauncherApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun GameBannerEditor(game: LauncherApp, banners: GameBannerStore, dismiss: () -> Unit) {
    val packageName = game.component.packageName
    val palette = LocalLauncherPalette.current
    val scope = rememberCoroutineScope()
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    var closing by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var hasOverride by remember { mutableStateOf(false) }
    var url by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }

    fun finish() {
        if (closing) return
        closing = true
        visibility.targetState = false
    }

    fun save(operation: suspend () -> Boolean) {
        if (job != null || closing) return
        error = null
        job = scope.launch {
            if (operation()) finish() else error = R.string.game_banner_error
            job = null
        }
    }

    LaunchedEffect(packageName) { hasOverride = banners.hasOverride(packageName) }
    LaunchedEffect(visibility.isIdle, visibility.targetState, closing) {
        if (closing && visibility.isIdle && !visibility.targetState) dismiss()
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) save { banners.setPhoto(packageName, uri) }
    }
    fun cancel() {
        job?.cancel()
        finish()
    }

    Dialog(onDismissRequest = ::cancel) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn(tween(150)) + scaleIn(tween(200), initialScale = .95f),
            exit = fadeOut(tween(130)) + scaleOut(tween(170), targetScale = .96f),
            label = "Game banner editor",
        ) {
            Surface(shape = RoundedCornerShape(24.dp), color = palette.floatingSheet(), contentColor = Color.White, border = glassBorder()) {
                Column(
                    Modifier.fillMaxWidth().animateContentSize().verticalScroll(rememberScrollState()).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Text(stringResource(R.string.game_banner_edit), style = MaterialTheme.typography.titleLarge)
                    Text(game.displayName, style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = url,
                        onValueChange = {
                            url = it
                            error = null
                        },
                        label = { Text(stringResource(R.string.game_banner_link)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        singleLine = true,
                        enabled = job == null && !closing,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                    Button(
                        enabled = url.isNotBlank() && job == null && !closing,
                        onClick = {
                            url = normalizeGameBannerInput(url)
                            val link = httpsBannerLink(url)
                            if (link == null) error = R.string.game_banner_link_error
                            else save { banners.setLink(packageName, link) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(if (job == null) R.string.game_banner_use_link else R.string.game_banner_loading))
                    }
                    TextButton(
                        enabled = job == null && !closing,
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.game_banner_pick)) }
                    if (hasOverride) {
                        TextButton(
                            enabled = job == null && !closing,
                            onClick = { save { banners.reset(packageName) } },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.game_banner_reset)) }
                    }
                    TextButton(onClick = ::cancel, modifier = Modifier.align(Alignment.End)) {
                        Text(stringResource(R.string.ent_cancel))
                    }
                }
            }
        }
    }
}
