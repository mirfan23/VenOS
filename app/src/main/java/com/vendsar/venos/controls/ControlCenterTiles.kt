package com.vendsar.venos.controls

import com.vendsar.venos.appearance.activeContent
import com.vendsar.venos.appearance.activeTile
import com.vendsar.venos.appearance.glassBorder
import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.core.content.ContextCompat
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette

@Composable
internal fun rememberOpenBluetoothControl(onPermissionResult: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onPermissionResult()
        if (granted) QuickControl.Bluetooth.open(context) else QuickControl.Bluetooth.openSettings(context)
    }
    return {
        if (context.hasBluetoothControlPermission()) QuickControl.Bluetooth.open(context)
        else permission.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }
}

@Composable
internal fun ControlCenterBluetoothTile(active: Boolean, resumed: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val canReadState = context.hasBluetoothControlPermission()
    var enabled by remember(context) { mutableStateOf(QuickControl.Bluetooth.status(context)) }
    val openBluetooth = rememberOpenBluetoothControl { enabled = QuickControl.Bluetooth.status(context) }

    LaunchedEffect(active, resumed, canReadState) {
        if (active && resumed) enabled = QuickControl.Bluetooth.status(context)
    }
    DisposableEffect(context, active) {
        if (!active) return@DisposableEffect onDispose { }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: android.content.Context, intent: Intent) {
                enabled = QuickControl.Bluetooth.status(context)
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val visualLabel = when (enabled) {
        true -> stringResource(R.string.ent_bluetooth_on_short)
        false -> stringResource(R.string.ent_bluetooth_off_short)
        null -> stringResource(if (!canReadState) R.string.ent_bluetooth_permission_short else R.string.ent_bluetooth_unknown_short)
    }
    ControlCenterTile(
        icon = R.drawable.quick_bluetooth,
        modifier = modifier,
        title = stringResource(R.string.control_bluetooth),
        status = visualLabel,
        highlighted = enabled == true,
        active = active,
        onClick = openBluetooth,
    )
}

@Composable
internal fun ControlCenterTile(
    icon: Int,
    title: String,
    modifier: Modifier = Modifier,
    status: String? = null,
    highlighted: Boolean = false,
    active: Boolean = true,
    onClick: () -> Unit,
) {
    val palette = LocalLauncherPalette.current
    val lit = palette.style.activeTile.takeIf { highlighted }
    val litContent = palette.style.activeContent
    val container by animateColorAsState(
        targetValue = lit ?: if (highlighted) palette.accent.copy(alpha = .16f) else palette.glass,
        animationSpec = tween(220),
        label = "Status kontrol",
    )
    Surface(
        modifier = modifier.clickable(enabled = active, role = Role.Button, onClick = onClick),
        color = container,
        shape = RoundedCornerShape(20.dp),
        border = if (lit != null) glassBorder()
            else if (highlighted) BorderStroke(1.dp, palette.accent.copy(alpha = .34f))
            else glassBorder(BorderStroke(1.dp, palette.accent.copy(alpha = .15f))),
    ) {
        Row(
            Modifier.heightIn(min = 64.dp).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.size(34.dp).background(
                    when {
                        lit != null -> litContent.copy(alpha = .12f)
                        highlighted -> palette.accent
                        else -> Color.White.copy(alpha = .09f)
                    },
                    CircleShape,
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(icon), null, Modifier.size(19.dp),
                    tint = when {
                        lit != null -> litContent
                        highlighted -> palette.scrim
                        else -> palette.accent
                    },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = if (lit != null) litContent else Color.White)
                if (status != null) AnimatedContent(
                    targetState = status,
                    transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
                    label = "Label status kontrol",
                ) { current ->
                    Text(current, style = MaterialTheme.typography.labelMedium,
                        color = when {
                            lit != null -> litContent.copy(alpha = .7f)
                            highlighted -> palette.accent
                            else -> Color.White.copy(alpha = .65f)
                        })
                }
            }
        }
    }
}
