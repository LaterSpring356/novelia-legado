package io.novelia.app.ui.main

import android.app.Activity
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import io.novelia.app.R
import io.novelia.app.ui.browser.WebViewActivity
import io.novelia.app.utils.openUrl
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExternalLinkOpenDialogTest {
    @Test
    fun publicUrlOffersInAppAndOtherAppThenOpensInternalBrowser() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val scenario = ActivityScenario.launch<MainActivity>(MainActivity.createHomeIntent(context))
        scenario.moveToState(Lifecycle.State.RESUMED)
        instrumentation.waitForIdleSync()
        try {
            scenario.onActivity { activity ->
                activity.openUrl("https://example.com/")
            }

            onView(withText(context.getString(R.string.external_link_open_title))).inRoot(isDialog())
                .check(matches(isDisplayed()))
            onView(withText(context.getString(R.string.external_link_open_in_app))).inRoot(isDialog())
                .check(matches(isDisplayed()))
            onView(withText(context.getString(R.string.external_link_open_in_other_app))).inRoot(isDialog())
                .check(matches(isDisplayed()))
            onView(withText(context.getString(R.string.external_link_open_in_app))).inRoot(isDialog())
                .perform(click())

            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
            var browser: WebViewActivity? = null
            while (browser == null && System.nanoTime() < deadline) {
                browser = resumedActivities().filterIsInstance<WebViewActivity>().firstOrNull()
                if (browser == null) Thread.sleep(100)
            }
            assertNotNull("WebViewActivity should open", browser)
            instrumentation.runOnMainSync { browser?.finish() }
        } finally {
            scenario.close()
        }
    }

    private fun resumedActivities(): List<Activity> {
        val result = ArrayList<Activity>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            result += ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
        }
        return result
    }
}

