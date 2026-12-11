package com.kkulevel.kkulevel

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun opensTheLoginDestination() {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("로그인").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("로그인").assertIsDisplayed()
    }
}
