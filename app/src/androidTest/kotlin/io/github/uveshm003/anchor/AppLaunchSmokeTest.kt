package io.github.uveshm003.anchor

import android.content.IntentFilter
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.uveshm003.anchor.feature.onboarding.R as OnboardingR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** On-device smoke test: the real app (real Hilt graph) starts and renders. Run nightly in CI. */
@RunWith(AndroidJUnit4::class)
class AppLaunchSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun acceptingDisclosureOpensAtEnableHeading() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val monitor = instrumentation.addMonitor(IntentFilter(Settings.ACTION_ACCESSIBILITY_SETTINGS), null, true)
        try {
            awaitText(OnboardingR.string.feature_onboarding_get_started).performScrollTo().performClick()
            awaitText(OnboardingR.string.feature_onboarding_agree).performScrollTo().performClick()
            awaitText(OnboardingR.string.feature_onboarding_enable_title).assertIsDisplayed()
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    @Test
    fun appLaunches_andRendersShell() {
        // A fresh install starts with onboarding.
        awaitText(OnboardingR.string.feature_onboarding_welcome_title).assertIsDisplayed()
    }

    private fun awaitText(resource: Int): androidx.compose.ui.test.SemanticsNodeInteraction {
        val text = composeRule.activity.getString(resource)
        composeRule.waitUntil(10_000) { composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        return composeRule.onNodeWithText(text)
    }
}
