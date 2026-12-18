package com.vendsar.venos.controls

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.nfc.NfcManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import kotlin.math.roundToInt
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.media.track

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ControlCenterSheet(
    resumed: Boolean,
    dismiss: () -> Unit,
    editApps: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val audio = remember(context) { context.getSystemService(AudioManager::class.java) }
    val camera = remember(context) { context.getSystemService(CameraManager::class.java) }
    val torchId = remember(camera) {
        runCatching {
            camera?.cameraIdList?.firstOrNull { id ->
                val characteristics = camera.getCameraCharacteristics(id)
                characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    characteristics.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
        }.getOrNull()
    }
    val nfc = remember(context) {
        runCatching { context.getSystemService(NfcManager::class.java)?.defaultAdapter }.getOrNull()
    }
    var controls by remember(context) { mutableStateOf(readDeviceControls(context, audio)) }
    var internet by remember(context) { mutableStateOf(internetStatus(context)) }
    var nfcEnabled by remember(nfc) { mutableStateOf(runCatching { nfc?.isEnabled }.getOrNull()) }
    var accessibilityEnabled by remember(context) { mutableStateOf(QuickControl.Accessibility.status(context)) }
    var torchEnabled by remember(torchId) { mutableStateOf<Boolean?>(null) }
    var failed by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }

    // Android does not provide a public listener for every media volume change.
    LaunchedEffect(resumed, context, audio, nfc) {
        if (!resumed) return@LaunchedEffect
        while (true) {
            controls = readDeviceControls(context, audio)
            internet = internetStatus(context)
            nfcEnabled = runCatching { nfc?.isEnabled }.getOrNull()
            delay(750)
        }
    }
    DisposableEffect(context, editApps != null) {
        if (editApps == null) return@DisposableEffect onDispose {}
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                accessibilityEnabled = QuickControl.Accessibility.status(context)
            }
        }
        resolver.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, observer,
        )
        accessibilityEnabled = QuickControl.Accessibility.status(context)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    DisposableEffect(camera, torchId) {
        if (camera == null || torchId == null) return@DisposableEffect onDispose {}
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == torchId) torchEnabled = enabled
            }

            override fun onTorchModeUnavailable(cameraId: String) {
                if (cameraId == torchId) torchEnabled = null
            }
        }
        val registered = runCatching { camera.registerTorchCallback(callback, Handler(Looper.getMainLooper())) }.isSuccess
        onDispose { if (registered) camera.unregisterTorchCallback(callback) }
    }

    fun closeThen(action: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch {
            sheet.hide()
            if (!sheet.isVisible) {
                dismiss()
                action()
            } else closing = false
        }
    }

    fun writeDisplaySetting(key: String, value: Int) {
        failed = !runCatching { Settings.System.putInt(context.contentResolver, key, value) }.getOrDefault(false)
        controls = readDeviceControls(context, audio)
    }

    ModalBottomSheet(onDismissRequest = dismiss, sheetState = sheet, containerColor = palette.panel) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.cc_title), style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, color = Color.White,
            )
            Surface(color = palette.glass, shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    ControlSlider(
                        R.drawable.ss_music, stringResource(R.string.cc_volume),
                        controls.volume.takeIf { controls.maxVolume > 0 }, 0..controls.maxVolume.coerceAtLeast(1),
                        enabled = !closing && controls.volume != null && controls.maxVolume > 0,
                    ) { volume ->
                        if (volume != controls.volume && audio != null) {
                            failed = !runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0) }.isSuccess
                            controls = readDeviceControls(context, audio)
                        }
                    }
                    ControlSlider(
                        R.drawable.ss_sun, stringResource(R.string.cc_brightness),
                        controls.brightness, 1..255,
                        enabled = !closing && controls.canWrite && controls.autoBrightness == false &&
                            controls.brightness != null,
                        trailing = {
                            if (controls.canWrite && controls.autoBrightness != null) {
                                FilterChip(
                                    selected = controls.autoBrightness == true,
                                    enabled = !closing,
                                    onClick = {
                                        writeDisplaySetting(
                                            Settings.System.SCREEN_BRIGHTNESS_MODE,
                                            if (controls.autoBrightness == true) Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                                            else Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
                                        )
                                    },
                                    label = { Text(stringResource(R.string.cc_auto)) },
                                )
                            }
                        },
                    ) { brightness ->
                        if (brightness != controls.brightness) {
                            writeDisplaySetting(Settings.System.SCREEN_BRIGHTNESS, brightness)
                        }
                    }
                    if (!controls.canWrite) {
                        TextButton(enabled = !closing, onClick = {
                            val uri = Uri.fromParts("package", context.packageName, null)
                            failed = !context.openControlSettings(
                                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, uri),
                                Intent(Settings.ACTION_DISPLAY_SETTINGS),
                            )
                        }) { Text(stringResource(R.string.cc_brightness_permission), color = palette.accent) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ControlCenterTile(
                    R.drawable.quick_wifi, stringResource(R.string.cc_internet), Modifier.weight(1f),
                    status = stringResource(internet), highlighted = internet != R.string.cc_disconnected, active = !closing,
                ) {
                    failed = !context.openControlSettings(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) &&
                        !QuickControl.Wifi.openSettings(context)
                }
                ControlCenterBluetoothTile(active = !closing, resumed = resumed, modifier = Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ControlCenterTile(
                    R.drawable.cc_flashlight, stringResource(R.string.cc_flashlight), Modifier.weight(1f),
                    status = controlState(torchEnabled), highlighted = torchEnabled == true,
                    active = !closing && torchEnabled != null,
                ) {
                    val enabled = torchEnabled
                    if (camera != null && torchId != null && enabled != null) {
                        failed = !runCatching { camera.setTorchMode(torchId, !enabled) }.isSuccess
                    }
                }
                ControlCenterTile(
                    R.drawable.cc_nfc, stringResource(R.string.cc_nfc), Modifier.weight(1f),
                    status = controlState(nfcEnabled), highlighted = nfcEnabled == true,
                    active = !closing && nfc != null,
                ) {
                    failed = !context.openControlSettings(
                        Intent(Settings.Panel.ACTION_NFC), Intent(Settings.ACTION_NFC_SETTINGS),
                    )
                }
            }
            if (failed) {
                Text(
                    stringResource(R.string.cc_unavailable_action), style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                )
            }
            if (editApps != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlCenterTile(
                        R.drawable.quick_accessibility, stringResource(R.string.ent_accessibility),
                        Modifier.weight(1f), active = !closing,
                        status = controlState(accessibilityEnabled), highlighted = accessibilityEnabled == true,
                    ) { failed = !QuickControl.Accessibility.open(context) }
                    ControlCenterTile(
                        R.drawable.ss_settings, stringResource(R.string.ent_edit), Modifier.weight(1f), active = !closing,
                    ) { closeThen(editApps) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ControlSlider(
    icon: Int,
    title: String,
    value: Int?,
    range: IntRange,
    enabled: Boolean,
    trailing: @Composable () -> Unit = {},
    onChange: (Int) -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val locale = LocalConfiguration.current.locales[0]
    val percentFormat = remember(locale) { NumberFormat.getPercentInstance(locale) }
    val sliderValue = value?.coerceIn(range) ?: range.first
    val fraction = (sliderValue - range.first).toFloat() / (range.last - range.first)
    val percent = if (value == null) "—" else percentFormat.format(fraction.toDouble())
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val dragged by interactionSource.collectIsDraggedAsState()
    val thumbScale by animateFloatAsState(
        targetValue = if (enabled && (pressed || dragged)) 1.18f else 1f,
        label = "Ukuran thumb slider",
    )
    val accent = palette.accent.copy(alpha = if (enabled) 1f else .4f)
    val trackColor = Color.White.copy(alpha = if (enabled) .17f else .1f)
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(painterResource(icon), null, Modifier.size(18.dp), tint = palette.accent)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = Color.White)
            trailing()
            Text(
                percent,
                modifier = Modifier.widthIn(min = 42.dp),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                textAlign = TextAlign.End,
            )
        }
        Slider(
            value = sliderValue.toFloat(),
            valueRange = range.first.toFloat()..range.last.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = title },
            interactionSource = interactionSource,
            thumb = {
                Canvas(Modifier.size(20.dp).graphicsLayer {
                    scaleX = thumbScale
                    scaleY = thumbScale
                }) { drawCircle(accent) }
            },
            track = {
                Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                    drawRoundRect(trackColor, cornerRadius = CornerRadius(size.height / 2))
                    val activeWidth = size.width * fraction
                    if (activeWidth > 0f) {
                        val start = if (layoutDirection == LayoutDirection.Rtl) size.width - activeWidth else 0f
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(start, 0f),
                            size = Size(activeWidth, size.height),
                            cornerRadius = CornerRadius(minOf(activeWidth, size.height) / 2),
                        )
                    }
                }
            },
        )
    }
}

private data class DeviceControls(
    val volume: Int?,
    val maxVolume: Int,
    val brightness: Int?,
    val canWrite: Boolean,
    val autoBrightness: Boolean?,
)

private fun readDeviceControls(context: Context, audio: AudioManager?): DeviceControls {
    val resolver = context.contentResolver
    val brightness = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, -1)
    val brightnessMode = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, -1)
    return DeviceControls(
        volume = audio?.getStreamVolume(AudioManager.STREAM_MUSIC),
        maxVolume = if (audio?.isVolumeFixed == false) audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) else 0,
        brightness = brightness.takeIf { it >= 0 },
        canWrite = Settings.System.canWrite(context),
        autoBrightness = brightnessMode.takeIf { it >= 0 }?.let { it == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC },
    )
}

private fun internetStatus(context: Context): Int {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val network = manager?.getNetworkCapabilities(manager.activeNetwork)
    return when {
        network == null -> R.string.cc_disconnected
        network.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> R.string.control_wifi
        network.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> R.string.cc_cellular
        else -> R.string.cc_connected
    }
}

@Composable
internal fun controlState(enabled: Boolean?): String = stringResource(
    when (enabled) {
        true -> R.string.cc_on
        false -> R.string.cc_off
        null -> R.string.cc_unavailable
    },
)

private fun Context.openControlSettings(vararg intents: Intent): Boolean = intents.any { intent ->
    try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
