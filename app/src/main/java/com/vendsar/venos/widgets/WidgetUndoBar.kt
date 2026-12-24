package com.vendsar.venos.widgets

import androidx.compose.ui.res.stringResource
import com.vendsar.venos.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.floatingSheet
import com.vendsar.venos.appearance.glassBorder

/** The "Widget removed · Undo" pill that rises above the Dock after ⊖. */
@Composable
internal fun WidgetUndoBar(visible: Boolean, undo: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalLauncherPalette.current
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        Surface(
            modifier = Modifier.navigationBarsPadding().padding(bottom = 132.dp),
            shape = RoundedCornerShape(24.dp),
            color = palette.floatingSheet(),
            contentColor = Color.White,
            border = glassBorder(),
            shadowElevation = 6.dp,
        ) {
            Row(Modifier.padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.widget_removed), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = undo) { Text(stringResource(R.string.widget_undo), color = palette.accent) }
            }
        }
    }
}
