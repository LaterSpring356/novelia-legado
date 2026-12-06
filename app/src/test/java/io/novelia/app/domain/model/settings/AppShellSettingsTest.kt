// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.domain.model.settings

import org.junit.Assert.assertFalse
import org.junit.Test

class AppShellSettingsTest {

    @Test
    fun homeIsHiddenByDefault() {
        assertFalse(AppShellSettings().showHome)
    }
}
