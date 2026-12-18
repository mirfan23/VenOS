package com.vendsar.venos.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class HomeDropPreviewTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun stationaryWidgetUpdatesItsTargetWhenEdgePreviewChanges() {
        val board = HomeEditBoard()
        val source = HomeEditTarget.Block(HomeBlock.Summary)
        compose.setContent {
            Box(Modifier.size(100.dp).onGloballyPositioned { board.registerHandle(source, it) })
        }
        compose.runOnIdle {
            board.update(source, Offset(10f, 10f), "Ringkasan")
            assertNull(board.drag?.target)
            board.edgeDropPage = 1
            assertEquals(HomeEditTarget.Page(1), board.drag?.target)
            board.edgeDropPage = 0
            assertEquals(HomeEditTarget.Page(0), board.drag?.target)
            board.edgeDropPage = null
            assertNull(board.drag?.target)
            board.clear()
            assertNull(board.drag)
        }
    }
}
