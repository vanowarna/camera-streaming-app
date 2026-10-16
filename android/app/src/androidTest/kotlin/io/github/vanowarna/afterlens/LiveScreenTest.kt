package io.github.vanowarna.afterlens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vanowarna.afterlens.feature.live.LiveScreenTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The app launches to the Live screen in STANDBY, with the START/STOP control (P1, P3). */
@RunWith(AndroidJUnit4::class)
class LiveScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchShowsLiveScreenInStandby() {
        composeRule.onNodeWithTag(LiveScreenTags.ROOT).assertIsDisplayed()
        composeRule.onNodeWithTag(LiveScreenTags.TALLY).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Standby").assertIsDisplayed()
        composeRule.onNodeWithTag(LiveScreenTags.START_STOP).assertIsDisplayed()
    }
}
