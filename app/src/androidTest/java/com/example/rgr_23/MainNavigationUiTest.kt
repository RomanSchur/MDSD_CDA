package com.example.rgr_23

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainNavigationUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivity_displaysMonitorAndSwitchesAllFourTabs() {
        // 1. Вкладка «Моніторинг» активна за замовчуванням
        composeRule.onNodeWithTag("screen_monitor").assertIsDisplayed()
        composeRule.onNodeWithText("Дистанційне керування УКРМ").assertIsDisplayed()

        // 2. Перехід на вкладку «Об'єкти»
        composeRule.onNodeWithTag("tab_nodes").performClick()
        composeRule.onNodeWithTag("screen_nodes").assertIsDisplayed()
        composeRule.onNodeWithText("Вузли компенсації (Room)").assertIsDisplayed()

        // 3. Перехід на вкладку «Аналітика»
        composeRule.onNodeWithTag("tab_analytics").performClick()
        composeRule.onNodeWithTag("screen_analytics").assertIsDisplayed()
        composeRule.onNodeWithText("Аналітика та розрахунок КРП").assertIsDisplayed()

        // 4. Перехід на вкладку «Журнал»
        composeRule.onNodeWithTag("tab_journal").performClick()
        composeRule.onNodeWithTag("screen_journal").assertIsDisplayed()
        composeRule.onNodeWithText("Журнал подій та налаштування").assertIsDisplayed()
    }
}
