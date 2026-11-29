package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches Dino Buddy`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Dino Buddy", appName)
    }

    @Test
    fun `home screen displays dino info stats and care actions`() {
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Dino Buddy").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dino_name_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dino_level_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dino_age_text").assertIsDisplayed()

        composeTestRule.onNodeWithTag("launch_floating_pet_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("stat_hunger_bar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("stat_happiness_bar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("stat_energy_bar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("stat_health_bar").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("action_food_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("action_play_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("action_sleep_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("action_pet_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `tapping care buttons and floating launch works without crash`() {
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("action_food_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("action_play_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("action_pet_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("launch_floating_pet_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Without overlay permission in Robolectric, permission rationale dialog should appear
        composeTestRule.onNodeWithText("Cấp quyền hiển thị nổi").assertIsDisplayed()
    }
}
