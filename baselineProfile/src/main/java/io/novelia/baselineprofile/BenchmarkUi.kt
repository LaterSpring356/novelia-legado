// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

internal fun MacrobenchmarkScope.completeOnboarding() {
    repeat(3) {
        val next = device.findObject(By.text("下一步"))
            ?: device.findObject(By.text("Next"))
            ?: return@repeat
        next.click()
        device.waitForIdle()
        Thread.sleep(250)
    }
    val finish = device.findObject(By.text("开始阅读"))
        ?: device.findObject(By.text("Start reading"))
    if (finish != null) {
        finish.click()
        device.waitForIdle()
    }
}

internal fun MacrobenchmarkScope.waitForMainNavigation(): Boolean =
    device.wait(Until.hasObject(By.desc("nav_discover")), 10_000)
