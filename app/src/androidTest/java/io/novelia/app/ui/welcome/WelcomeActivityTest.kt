package io.novelia.app.ui.welcome

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.R
import io.novelia.app.help.config.LocalConfig
import org.junit.Rule
import org.junit.Test

class WelcomeActivityTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun actualHostLoadsPreferencesAndKeepsStepAfterRecreation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val originalStep = LocalConfig.getInt("welcomeStep", -1)
        LocalConfig.edit(commit = true) { remove("welcomeStep") }
        val scenario = ActivityScenario.launch<WelcomeActivity>(Intent(context, WelcomeActivity::class.java))
        try {
            val next = context.getString(R.string.welcome_next)
            composeRule.waitUntil(15_000) {
                composeRule.onAllNodesWithText(next).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText(next).performClick()
            val readingTitle = context.getString(R.string.welcome_reading_title)
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText(readingTitle).fetchSemanticsNodes().isNotEmpty()
            }
            scenario.recreate()
            composeRule.onNodeWithText(readingTitle).assertIsDisplayed()
            composeRule.onNodeWithText(next).performClick()
            val tutorialTitle = context.getString(R.string.welcome_tutorial_title)
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText(tutorialTitle).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText(tutorialTitle).assertIsDisplayed()
            composeRule.onNodeWithText(context.getString(R.string.welcome_finish)).assertIsDisplayed()
        } finally {
            scenario.close()
            LocalConfig.edit(commit = true) {
                if (originalStep < 0) remove("welcomeStep") else putInt("welcomeStep", originalStep)
            }
        }
    }
}
