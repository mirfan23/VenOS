package com.vendsar.venos.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.vendsar.venos.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import com.vendsar.venos.drawer.trackSurfaceDrag
import com.vendsar.venos.smartspace.SmartSpace

internal enum class SwipeDirection(@param:StringRes val label: Int) {
    Up(R.string.home_swipe_up),
    Down(R.string.home_swipe_down),
    Left(R.string.home_swipe_left),
    Right(R.string.home_swipe_right),
}

internal enum class HomeAction(@param:StringRes val label: Int) {
    Drawer(R.string.home_action_drawer),
    Recents(R.string.home_action_recents),
    ControlCenter(R.string.home_action_control_center),
    SmartSpace(R.string.home_action_smart_space),
    FirstShortcut(R.string.home_action_first_shortcut),
    None(R.string.home_action_none),
}

internal val DefaultHomeGestures = mapOf(
    SwipeDirection.Up to HomeAction.Drawer,
    SwipeDirection.Down to HomeAction.ControlCenter,
    SwipeDirection.Left to HomeAction.Recents,
    SwipeDirection.Right to HomeAction.SmartSpace,
)

@Composable
internal fun Modifier.homeSwipes(
    resetKey: Int,
    smartSpaceDirections: Set<SwipeDirection>,
    drawerDirections: Set<SwipeDirection>,
    onDrawerRelease: (Float) -> Unit,
    onSwipe: (SwipeDirection) -> Unit,
    onHorizontalProgress: (Float?) -> Unit,
    onVerticalProgress: (Float?) -> Unit,
): Modifier {
    val threshold = with(LocalDensity.current) { 52.dp.toPx() }
    val smartSpaceThreshold = with(LocalDensity.current) { 25.dp.toPx() }
    val smartDirections by rememberUpdatedState(smartSpaceDirections)
    val drawers by rememberUpdatedState(drawerDirections)
    val drawerRelease by rememberUpdatedState(onDrawerRelease)
    val dispatch by rememberUpdatedState(onSwipe)
    val horizontalProgress by rememberUpdatedState(onHorizontalProgress)
    val verticalProgress by rememberUpdatedState(onVerticalProgress)

    return pointerInput(threshold, smartSpaceThreshold, resetKey) {
        fun clearProgress() {
            horizontalProgress(null)
            verticalProgress(null)
        }
        trackSurfaceDrag(
            onMove = { distance ->
                val horizontal = abs(distance.x) > abs(distance.y)
                horizontalProgress(if (horizontal) distance.x / size.width.coerceAtLeast(1) else null)
                verticalProgress(if (!horizontal) distance.y / size.height.coerceAtLeast(1) else null)
            },
            onRelease = { distance, velocity ->
                val horizontal = abs(distance.x) > abs(distance.y)
                val travel = if (horizontal) distance.x else distance.y
                val direction = when {
                    horizontal && travel < 0f -> SwipeDirection.Left
                    horizontal -> SwipeDirection.Right
                    travel < 0f -> SwipeDirection.Up
                    else -> SwipeDirection.Down
                }
                if (!horizontal && direction in drawers) {
                    drawerRelease(if (direction == SwipeDirection.Up) velocity.y else -velocity.y)
                } else {
                    val requiredTravel = if (direction in smartDirections) smartSpaceThreshold
                        else threshold + viewConfiguration.touchSlop
                    if (abs(travel) >= requiredTravel) dispatch(direction)
                }
                clearProgress()
            },
            onCancel = ::clearProgress,
        )
    }
}

@Composable
internal fun GestureActionPicker(
    direction: SwipeDirection,
    action: HomeAction,
    onSelected: (HomeAction) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.home_gesture_choice, stringResource(direction.label), stringResource(action.label)))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            HomeAction.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.label)) },
                    onClick = {
                        expanded = false
                        onSelected(option)
                    },
                )
            }
        }
    }
}
