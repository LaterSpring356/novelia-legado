// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.utils

import org.junit.Test

class LogUtilsStartupTest {
    @Test
    fun deviceInfoBeforeLoggerAndKoinInitializationIsSkipped() {
        LogUtils.logDeviceInfo()
    }
}