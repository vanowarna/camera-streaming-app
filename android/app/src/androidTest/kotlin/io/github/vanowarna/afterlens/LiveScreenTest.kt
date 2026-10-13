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

/** P1 acceptance: the app launches to the Live screen with a STANDBY tally pill. */
@RunWith(AndroidJUnit4::class)
class LiveScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchShowsLiveScreenInStandby() {
        composeRule.onNodeWithTag(LiveScreenTags.ROOT).assertIsDisplayed()
        composeRule.onNodeWithTag(LiveScreenTags.TALLY).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Standby").assertIsDisplayed()
    }
}
