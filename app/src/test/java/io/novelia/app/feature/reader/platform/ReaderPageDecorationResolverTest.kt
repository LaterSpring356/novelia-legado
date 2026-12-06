// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.feature.reader.platform

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReaderPageDecorationResolverTest {
    @Test
    fun footerPaddingTopContributesToMeasuredExtent() {
        val baseline = ReaderPageDecorationResolver.tipRowExtentPx(
            fontSizePx = 16f,
            fontPath = "",
            paddingTopPx = 0f,
            paddingBottomPx = 0f,
            dividerVisible = false,
        )
        val withPadding = ReaderPageDecorationResolver.tipRowExtentPx(
            fontSizePx = 16f,
            fontPath = "",
            paddingTopPx = 6f,
            paddingBottomPx = 0f,
            dividerVisible = false,
        )
        assertEquals(6f, withPadding - baseline, 0.001f)
    }
}
