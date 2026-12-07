// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    private val packageName: String
        get() = InstrumentationRegistry.getArguments().getString("targetAppId")
            ?: error("targetAppId not passed")

    @Test
    fun startup() {
        rule.collect(
            packageName = packageName,
            maxIterations = 2,
            includeInStartupProfile = true,
        ) {
            pressHome()
            startActivityAndWait()
            device.wait(Until.hasObject(By.pkg(packageName).depth(0)), 10_000)
            completeOnboarding()
            device.waitForIdle()
        }
    }

    @Test
    fun interactions() {
        rule.collect(
            packageName = packageName,
            maxIterations = 2,
            includeInStartupProfile = false,
        ) {
            pressHome()
            startActivityAndWait()
            device.wait(Until.hasObject(By.pkg(packageName).depth(0)), 10_000)
            completeOnboarding()
            check(waitForMainNavigation()) { "Main navigation did not become ready" }

            clickIfPresent("nav_discover")
            swipeList()
            clickIfPresent("nav_rank")
            swipeList()
            clickIfPresent("nav_forum")
            swipeList()
            clickIfPresent("nav_bookshelf")
            device.wait(Until.hasObject(By.desc("bookshelf_list")), 10_000)
            swipeList()
            clickIfPresent("nav_my")
            device.waitForIdle()
        }
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.clickIfPresent(description: String) {
        val node = device.findObject(By.desc(description)) ?: return
        node.click()
        device.waitForIdle()
        Thread.sleep(300)
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.swipeList() {
        val x = (device.displayWidth * 0.70f).toInt()
        val startY = (device.displayHeight * 0.78f).toInt()
        val endY = (device.displayHeight * 0.25f).toInt()
        repeat(3) {
            device.swipe(x, startY, x, endY, 16)
            Thread.sleep(200)
        }
    }
}
