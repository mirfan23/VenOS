package com.vendsar.venos.home

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import org.junit.Rule
import org.junit.Test
import com.vendsar.venos.MainActivity

class HomeDrawerFlingTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun shortUpwardFlickOpensAndDownwardFlickClosesDrawer() {
        compose.onNodeWithTag("venos-home").performTouchInput {
            swipeUp(startY = height * .77f, endY = height * .68f, durationMillis = 65)
        }
        compose.onNodeWithText("Semua aplikasi").assertExists()
        compose.onNodeWithTag("drawer-grid").performTouchInput {
            swipeDown(startY = height * .23f, endY = height * .32f, durationMillis = 65)
        }
        compose.onNodeWithText("Semua aplikasi").assertDoesNotExist()
    }
}
