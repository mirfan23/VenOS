package com.vendsar.venos.home

import com.vendsar.venos.appearance.glassEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vendsar.venos.R
import com.vendsar.venos.appearance.LocalLauncherPalette
import kotlinx.coroutines.delay

/** What sits above the Dock: the search pill, the page dots, or nothing. */
internal enum class FooterIndicator { None, Search, Dots }

/**
 * Chooses the footer indicator. The search pill gives way to page dots while pages move, so the dots show where
 * the swipe lands; editing Home always shows the dots, which also mark drop targets for moved widgets.
 */
internal fun footerIndicator(searchPill: Boolean, pageCount: Int, pagesMoving: Boolean, editing: Boolean) = when {
    searchPill && !editing && !(pagesMoving && pageCount > 1) -> FooterIndicator.Search
    pageCount > 1 -> FooterIndicator.Dots
    else -> FooterIndicator.None
}

/** How long the page dots stay after pages stop, before the search pill returns. */
internal const val PageDotsHoldMillis = 800L

/**
 * True while pages move, and for [PageDotsHoldMillis] after they stop. The hold follows Android's animator
 * duration setting like the rest of VenOS motion.
 */
@Composable
internal fun rememberPagesMovingWithHold(moving: Boolean): Boolean {
    var holding by remember { mutableStateOf(false) }
    LaunchedEffect(moving) {
        if (moving) {
            holding = true
        } else if (holding) {
            val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
            delay((PageDotsHoldMillis * scale).toLong())
            holding = false
        }
    }
    return moving || holding
}

/**
 * The search pill and the page dots share one place above the Dock. The pill shrinks into the dots when pages
 * start to move and grows back once they settle.
 */
@Composable
internal fun HomePageIndicator(
    indicator: FooterIndicator,
    pageIndex: Int,
    pageCount: Int,
    openSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLauncherPalette.current
    val transition = updateTransition(indicator, label = "Pil pencarian")
    val pagePosition = stringResource(R.string.home_page_position, pageIndex + 1, pageCount)
    val pill by transition.animateFloat(
        transitionSpec = {
            // Faster toward the dots so they are there as soon as the page moves.
            if (targetState == FooterIndicator.Search) tween(130, easing = FastOutSlowInEasing)
            else tween(90, easing = FastOutSlowInEasing)
        },
        label = "Bentuk pil",
    ) { if (it == FooterIndicator.Search) 1f else 0f }
    val dots by transition.animateFloat(
        transitionSpec = { tween(if (targetState == FooterIndicator.Dots) 90 else 130, easing = FastOutSlowInEasing) },
        label = "Titik halaman",
    ) { if (it == FooterIndicator.Dots) 1f else 0f }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (pageCount > 1 && dots > 0f) {
            Row(
                Modifier.graphicsLayer {
                    alpha = dots
                    val scale = .6f + .4f * dots
                    scaleX = scale
                    scaleY = scale
                }.semantics { contentDescription = pagePosition },
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                repeat(pageCount) { index ->
                    val color by animateColorAsState(
                        if (index == pageIndex) palette.accent else Color.White.copy(alpha = .40f),
                        label = "Titik halaman",
                    )
                    Box(Modifier.size(6.dp).background(color, RoundedCornerShape(50)))
                }
            }
        }
        if (pill > 0f) {
            val shape = RoundedCornerShape(50)
            val label = stringResource(R.string.home_search_pill)
            Row(
                Modifier.fillMaxHeight()
                    .graphicsLayer {
                        alpha = pill
                        // Squeezes toward the size of the dots it turns into.
                        scaleX = .35f + .65f * pill
                        scaleY = .3f + .7f * pill
                    }
                    .background(Color.White.copy(alpha = .20f), shape)
                    .glassEdge(shape, BorderStroke(.5.dp, Color.White.copy(alpha = .24f)))
                    .then(
                        if (indicator == FooterIndicator.Search) {
                            Modifier.clickable(role = Role.Button, onClickLabel = label, onClick = openSearch)
                        } else Modifier,
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ss_search), null, Modifier.size(13.dp), tint = Color.White.copy(alpha = .92f))
                Spacer(Modifier.width(5.dp))
                Text(label, color = Color.White.copy(alpha = .92f), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
