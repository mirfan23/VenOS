package com.vendsar.venos.launcher

import androidx.compose.ui.res.stringResource
import com.vendsar.venos.R
import android.content.ComponentName
import android.content.pm.ApplicationInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vendsar.venos.appearance.LocalLauncherPalette

internal val OverlayBackground = Color(0xFF111722)

internal val LauncherIconSize = 50.dp

internal data class LauncherApp(
    val label: String,
    val component: ComponentName,
    val sourcePath: String,
    val category: Int = ApplicationInfo.CATEGORY_UNDEFINED,
    val user: android.os.UserHandle? = null,
    val profileSerial: Long? = null,
) {
    val key: String get() = component.flattenToString() + (profileSerial?.let { "@$it" } ?: "")
    val displayName: String get() = if (profileSerial != null) "$label · Salinan" else label
}

@Composable
internal fun AppTile(
    app: LauncherApp,
    icons: LauncherIcons,
    modifier: Modifier,
    launch: () -> Unit,
    longPress: (() -> Unit)? = null,
    displayLabel: String = app.displayName,
    framed: Boolean = false,
    handleClick: Boolean = true,
    compact: Boolean = false,
    iconModifier: Modifier = Modifier,
) {
    val pixels = with(LocalDensity.current) { LauncherIconSize.roundToPx() }
    var bitmap by remember(icons, app, pixels) { mutableStateOf(icons.cached(app, pixels)) }
    LaunchedEffect(icons, app, pixels) {
        if (bitmap == null) bitmap = icons.load(app, pixels)
    }
    val icon = remember(bitmap) { bitmap?.asImageBitmap() }
    val click = if (handleClick) Modifier.combinedClickable(
        role = Role.Button,
        onClick = launch,
        onLongClick = longPress,
        onLongClickLabel = stringResource(R.string.msg_home_label_long_click),
    ) else Modifier
    Column(
        modifier.then(click).padding(horizontal = 3.dp, vertical = if (compact) 2.dp else 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 5.dp),
    ) {
        val palette = LocalLauncherPalette.current
        val iconShape = RoundedCornerShape(16.dp)
        Box(
            modifier = if (framed) {
                iconModifier.size(if (compact) 44.dp else 56.dp).background(palette.glass, iconShape)
                    .border(1.dp, palette.accent.copy(alpha = .13f), iconShape)
            } else iconModifier.size(if (compact) 40.dp else LauncherIconSize),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Image(icon, contentDescription = null, modifier = Modifier.size(if (compact) 36.dp else if (framed) 40.dp else LauncherIconSize))
            }
            AppNotificationBadge(app, Modifier.align(Alignment.TopEnd))
            if (app.profileSerial != null) {
                Text("2", Modifier.align(Alignment.BottomEnd).background(palette.accent, RoundedCornerShape(5.dp))
                    .padding(horizontal = 4.dp), color = palette.scrim, style = MaterialTheme.typography.labelSmall)
            }
        }
        Text(
            displayLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
