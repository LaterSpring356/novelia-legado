// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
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
class StartupBenchmarks {
    @get:Rule
    val rule = MacrobenchmarkRule()

    private val packageName: String
        get() = InstrumentationRegistry.getArguments().getString("targetAppId")
            ?: error("targetAppId not passed")

    @Test
    fun startupWithoutProfile() = startup(
        CompilationMode.Partial(
            baselineProfileMode = BaselineProfileMode.Disable,
            warmupIterations = 1,
        ),
    )

    @Test
    fun startupWithProfile() = startup(CompilationMode.Partial(BaselineProfileMode.Require))

    @Test
    fun tabSwitchWithProfile() {
        rule.measureRepeated(
            packageName = packageName,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
            startupMode = StartupMode.COLD,
            iterations = 5,
            setupBlock = {
                pressHome()
                startActivityAndWait()
                completeOnboarding()
            },
            measureBlock = {
                startActivityAndWait()
                device.wait(Until.hasObject(By.pkg(packageName).depth(0)), 10_000)
                check(waitForMainNavigation()) { "Main navigation did not become ready" }
                listOf("nav_discover", "nav_rank", "nav_forum", "nav_bookshelf").forEach { target ->
                    val node = device.wait(Until.findObject(By.desc(target)), 5_000)
                        ?: error("Navigation target not found: $target")
                    node.click()
                    device.waitForIdle()
                    Thread.sleep(300)
                }
            },
        )
    }

    private fun startup(compilationMode: CompilationMode) {
        rule.measureRepeated(
            packageName = packageName,
            metrics = listOf(StartupTimingMetric(), FrameTimingMetric()),
            compilationMode = compilationMode,
            startupMode = StartupMode.COLD,
            iterations = 5,
            setupBlock = {
                pressHome()
                startActivityAndWait()
                completeOnboarding()
            },
            measureBlock = {
                startActivityAndWait()
                device.wait(Until.hasObject(By.pkg(packageName).depth(0)), 10_000)
                // StartupTimingMetric requires the frame slice associated with reportFullyDrawn.
                // Let Choreographer publish that slice before the trace window closes.
                device.waitForIdle(1_000)
            },
        )
    }
}
