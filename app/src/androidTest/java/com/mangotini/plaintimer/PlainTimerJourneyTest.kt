package com.mangotini.plaintimer

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mangotini.plaintimer.domain.FocusSession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlainTimerJourneyTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun timerText(): String {
        val node = composeRule.onNodeWithTag("timer_text").fetchSemanticsNode()
        return node.config[SemanticsProperties.Text].joinToString("") { it.text }
    }

    private fun waitForTagText(tag: String, expected: String) {
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching {
                composeRule.onNodeWithTag(tag).assertTextEquals(expected)
                true
            }.getOrDefault(false)
        }
    }

    private fun waitForTagExists(tag: String) {
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching {
                composeRule.onNodeWithTag(tag).assertExists()
                true
            }.getOrDefault(false)
        }
    }

    private fun waitUntilDisabled(tag: String) {
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching {
                composeRule.onNodeWithTag(tag).assertIsNotEnabled()
                true
            }.getOrDefault(false)
        }
    }

    @Test
    fun timerControls_settings_history_about_andWhatsNew() {
        // Main timer starts with the planned defaults.
        composeRule.onNodeWithTag("phase_label").assertTextEquals("FOCUS")
        composeRule.onNodeWithTag("timer_text").assertTextEquals("25:00")
        composeRule.onNodeWithTag("start_button").assertIsEnabled()
        composeRule.onNodeWithTag("pause_button").assertIsNotEnabled()

        // Start, let the wall-clock countdown move, pause, and confirm it stays frozen.
        composeRule.onNodeWithTag("start_button").performClick()
        waitUntilDisabled("start_button")
        composeRule.waitUntil(timeoutMillis = 8_000) { timerText() != "25:00" }
        val runningText = timerText()
        assertNotEquals("25:00", runningText)

        composeRule.onNodeWithTag("pause_button").performClick()
        waitUntilDisabled("pause_button")
        composeRule.waitForIdle()
        val pausedText = timerText()
        Thread.sleep(1_300)
        composeRule.waitForIdle()
        assertEquals(pausedText, timerText())

        // Stop and reset returns to a fresh 25 minute Focus.
        composeRule.onNodeWithTag("reset_button").performClick()
        waitForTagText("timer_text", "25:00")
        composeRule.onNodeWithTag("phase_label").assertTextEquals("FOCUS")

        // Skip moves focus -> short break -> focus without adding history.
        composeRule.onNodeWithTag("skip_button").performClick()
        waitForTagText("phase_label", "SHORT BREAK")
        waitForTagText("timer_text", "05:00")
        composeRule.onNodeWithTag("skip_button").performClick()
        waitForTagText("phase_label", "FOCUS")
        waitForTagText("timer_text", "25:00")

        // Seed one real finished focus session in the local database and check History.
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as PlainTimerApp
        runBlocking {
            app.container.historyRepository.add(
                FocusSession(endedAtMillis = System.currentTimeMillis(), durationMinutes = 25)
            )
        }
        composeRule.onNodeWithTag("tab_history").performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            runCatching {
                composeRule.onNodeWithTag("today_total").assertTextContains("25 min", substring = true)
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("today_total").assertTextContains("25 min", substring = true)
        composeRule.onNodeWithTag("today_total").assertTextContains("1 session", substring = true)
        composeRule.onNodeWithTag("week_total").assertTextContains("25 min", substring = true)
        composeRule.onNodeWithTag("session_row").assertTextContains("25 min", substring = true)

        // Change Focus from 25 to 1 minute in Settings and save it.
        composeRule.onNodeWithTag("tab_settings").performClick()
        composeRule.onNodeWithTag("focus_minutes").performScrollTo().performTextReplacement("1")
        composeRule.onNodeWithTag("save_settings").performScrollTo().performClick()
        waitForTagExists("settings_saved")

        // Settings -> What's new reads the bundled changelog and marks version 1.0.0.
        composeRule.onNodeWithTag("open_whats_new").performScrollTo().performClick()
        composeRule.onNodeWithTag("changelog_version_1.0.0").assertExists()
        composeRule.onNodeWithText("This version").assertExists()
        composeRule.onNodeWithTag("back_button").performClick()

        // Settings -> About shows version 1.0.0 build 1 and the update check.
        composeRule.onNodeWithTag("open_about").performScrollTo().performClick()
        composeRule.onNodeWithTag("version_text").assertTextContains("1.0.0", substring = true)
        composeRule.onNodeWithTag("version_text").assertTextContains("build 1", substring = true)
        composeRule.onNodeWithTag("check_update").assertExists()
        composeRule.onNodeWithTag("back_button").performClick()

        // The idle timer now uses the saved 1 minute Focus length.
        composeRule.onNodeWithTag("tab_timer").performClick()
        waitForTagText("timer_text", "01:00")
        composeRule.onNodeWithTag("phase_label").assertTextEquals("FOCUS")
    }
}
