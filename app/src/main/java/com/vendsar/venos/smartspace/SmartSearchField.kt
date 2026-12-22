package com.vendsar.venos.smartspace

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.vendsar.venos.appearance.LocalLauncherPalette
import com.vendsar.venos.appearance.card
import com.vendsar.venos.appearance.edgeBrush

/**
 * The Smart Space search field. In the glass styles it is an outlined field whose container is a glass pane with
 * the gradient edge of glass, which OutlinedTextField cannot draw, and the accent edge while typing. The label
 * still sits in a gap of the edge, since the decoration box cuts the container around it.
 */
@Composable
internal fun SmartSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    label: @Composable () -> Unit,
    leadingIcon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(19.dp)
    val edge = palette.style.edgeBrush()
    if (edge == null) {
        OutlinedTextField(
            enabled = enabled, value = value, onValueChange = onValueChange, singleLine = true,
            label = label, leadingIcon = leadingIcon, shape = shape, modifier = modifier,
        )
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val colors = OutlinedTextFieldDefaults.colors(
        cursorColor = palette.accent,
    )
    val onSurface = MaterialTheme.colorScheme.onSurface
    // As in OutlinedTextField: the label sits on the top edge, half of it above the field.
    val labelHalf = with(LocalDensity.current) { MaterialTheme.typography.bodySmall.lineHeight.toDp() / 2 }
    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            // The fill is drawn here rather than in the container, which the decoration box cuts around the
            // label, so only the edge has the gap.
            modifier = modifier.semantics(mergeDescendants = true) {}.padding(top = labelHalf)
                .background(palette.card, shape)
                .defaultMinSize(OutlinedTextFieldDefaults.MinWidth, OutlinedTextFieldDefaults.MinHeight),
            enabled = enabled,
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(color = if (enabled) onSurface else onSurface.copy(alpha = .38f)),
            cursorBrush = SolidColor(palette.accent),
            interactionSource = interaction,
            decorationBox = { innerTextField ->
                OutlinedTextFieldDefaults.DecorationBox(
                    value = value,
                    innerTextField = innerTextField,
                    enabled = enabled,
                    singleLine = true,
                    visualTransformation = VisualTransformation.None,
                    interactionSource = interaction,
                    label = label,
                    leadingIcon = leadingIcon,
                    colors = colors,
                    container = {
                        Box(
                            Modifier.alpha(if (enabled) 1f else .5f).then(
                                if (focused) Modifier.border(2.dp, palette.accent, shape)
                                else Modifier.border(1.dp, edge, shape),
                            ),
                        )
                    },
                )
            },
        )
    }
}
