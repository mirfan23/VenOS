package com.vendsar.venos.drawer

import androidx.compose.ui.res.stringResource
import com.vendsar.venos.R
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Normalizer
import kotlin.math.abs
import com.vendsar.venos.appearance.LocalLauncherPalette

internal val drawerAlphabet = ('A'..'Z').toList() + '#'

internal fun drawerInitial(label: String): Char {
    val normalized = Normalizer.normalize(label.trimStart(), Normalizer.Form.NFD)
    return normalized.firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'
}

internal fun closestDrawerIndex(section: Char, starts: Map<Char, Int>): Int? {
    starts[section]?.let { return it }
    if (section == '#') return null
    val letters = 'A'..'Z'
    return letters.filter { it >= section }.firstNotNullOfOrNull(starts::get)
        ?: letters.reversed().firstNotNullOfOrNull(starts::get)
        ?: starts['#']
}

@Composable
internal fun DrawerIndexRail(
    selected: Char?,
    visibleSection: Char?,
    available: Set<Char>,
    onSelect: (Char) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pick by rememberUpdatedState(onSelect)
    val release by rememberUpdatedState(onRelease)
    val palette = LocalLauncherPalette.current
    Column(
        modifier.width(28.dp).fillMaxHeight()
            .background(palette.panel.copy(alpha = .82f), RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val id = down.id
                    fun selectAt(y: Float) {
                        val index = (y / size.height.coerceAtLeast(1) * drawerAlphabet.size)
                            .toInt().coerceIn(drawerAlphabet.indices)
                        pick(drawerAlphabet[index])
                    }
                    var scrubbing = false
                    val directionThreshold = 5.dp.toPx()
                    try {
                        do {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: break
                            if (change.isConsumed && !scrubbing) break
                            val distance = change.position - down.position
                            if (!scrubbing && abs(distance.x) >= directionThreshold &&
                                abs(distance.x) > abs(distance.y)
                            ) break
                            if (abs(distance.y) >= directionThreshold) scrubbing = true
                            if (scrubbing || !change.pressed) {
                                change.consume()
                                selectAt(change.position.y)
                            }
                        } while (change.pressed)
                    } finally {
                        release()
                    }
                }
            }
            .padding(vertical = 2.dp),
    ) {
        drawerAlphabet.forEach { letter ->
            val active = letter == (selected ?: visibleSection)
            val jumpLabel = stringResource(R.string.drawer_jump_letter, letter.toString())
            Box(
                Modifier.weight(1f).fillMaxWidth().semantics {
                    onClick(jumpLabel) { pick(letter); release(); true }
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    letter.toString(),
                    color = when {
                        active -> palette.accent
                        letter in available -> Color(0xFFE5F1F0)
                        else -> Color(0xFF8EAAA8)
                    },
                    fontSize = 9.sp, lineHeight = 10.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
internal fun BoxScope.DrawerIndexPreview(letter: Char) {
    val palette = LocalLauncherPalette.current
    Box(
        Modifier.align(Alignment.CenterEnd).padding(end = 38.dp).width(54.dp)
            .background(palette.panel, RoundedCornerShape(16.dp)).padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(letter.toString(), color = palette.accent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}
