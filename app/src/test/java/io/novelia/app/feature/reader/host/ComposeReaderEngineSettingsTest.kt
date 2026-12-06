// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.feature.reader.host

import android.app.Application
import io.novelia.app.data.entities.Book
import io.novelia.app.feature.reader.core.model.ReaderPadding
import io.novelia.app.feature.reader.core.settings.ReaderSettingsSnapshot
import io.novelia.app.ui.book.read.ReaderLayoutMode
import io.novelia.performance.DevicePerformanceTier
import io.novelia.performance.PreloadEnvironment
import io.novelia.performance.PreloadMode
import io.novelia.performance.PreloadPolicyResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ComposeReaderEngineSettingsTest {
    @Test
    fun activeSessionExposesUpdatedSettingsSnapshot() {
        val initial = ReaderSettingsSnapshot.default()
        val engine = ComposeReaderEngine(
            book = Book(bookUrl = "test://settings"),
            viewportWidthPx = 1080,
            viewportHeightPx = 1920,
            settings = initial,
        )
        val session = ComposeReaderSession(
            engine = engine,
            bookUrl = "test://settings",
            widthPx = 1080,
            heightPx = 1920,
            contentPadding = ReaderPadding(),
            layoutMode = ReaderLayoutMode.PAGED,
            preloadPolicy = PreloadPolicyResolver.resolve(
                mode = PreloadMode.BALANCED,
                environment = PreloadEnvironment(
                    tier = DevicePerformanceTier.STANDARD,
                    meteredNetwork = false,
                    powerSaveMode = false,
                ),
                allowMeteredNetworkPrefetch = false,
            ),
        )
        val updated = initial.copy(
            bookConfig = initial.bookConfig.copy(textSize = 32),
        )

        engine.updateSettings(updated)

        assertSame(updated, session.settings)
        assertEquals(32, session.settings.bookConfig.textSize)
    }
}
