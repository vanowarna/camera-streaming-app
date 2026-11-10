package io.github.vanowarna.afterlens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.vanowarna.afterlens.feature.live.LiveScreenTags
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

/** The app launches to the Live screen in STANDBY, with the START/STOP control (P1, P3). */
@RunWith(AndroidJUnit4::class)
class LiveScreenTest {

    /** P9: skip the first-run Welcome/Permissions screens; these tests start on Live. */
    @get:Rule(order = 0)
    val skipOnboarding = object : ExternalResource() {
        override fun before() {
            OnboardingPrefs(InstrumentationRegistry.getInstrumentation().targetContext).markDone()
        }
    }

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchShowsLiveScreenInStandby() {
        composeRule.onNodeWithTag(LiveScreenTags.ROOT).assertIsDisplayed()
        composeRule.onNodeWithTag(LiveScreenTags.TALLY).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Standby").assertIsDisplayed()
        composeRule.onNodeWithTag(LiveScreenTags.START_STOP).assertIsDisplayed()
    }

    /** P6: the quality button opens the video settings with the wheels. */
    @Test
    fun videoSettingsSheetOpens() {
        composeRule.onNodeWithTag(LiveScreenTags.VIDEO_SETTINGS).performClick()
        composeRule.onNodeWithTag(LiveScreenTags.VIDEO_SHEET).assertIsDisplayed()
        composeRule.onNodeWithTag(LiveScreenTags.WHEEL_FPS).assertIsDisplayed()
        composeRule.onNodeWithTag(LiveScreenTags.VIDEO_APPLY).performClick()
        composeRule.onNodeWithTag(LiveScreenTags.VIDEO_SETTINGS).assertIsDisplayed()
    }

    /** P5: Connect shows the generated login; the password stays hidden until "Show". */
    @Test
    fun connectSheetShowsTheLogin() {
        composeRule.onNodeWithTag(LiveScreenTags.CONNECT).performClick()
        composeRule.onNodeWithTag(LiveScreenTags.CONNECT_SHEET).assertIsDisplayed()
        composeRule.onNodeWithText("afterlens").assertIsDisplayed()
        composeRule.onNodeWithText("Show").assertIsDisplayed()
    }
}
