package io.novelia.app.help.config

import android.app.Application
import androidx.core.content.edit
import io.novelia.app.help.DefaultData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class DefaultDataMigrationMarkTest {

    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
        LocalConfig.edit { clear() }
    }

    @Test
    fun readingFlagsDoesNotConsumeThem() {
        repeat(3) {
            assertTrue(LocalConfig.needUpHttpTTS)
            assertTrue(LocalConfig.needUpTxtTocRule)
            assertTrue(LocalConfig.needUpDictRule)
            assertTrue(DefaultData.hasPendingMigration)
        }
    }

    @Test
    fun flagsClearOnlyAfterSuccessfulImport() {
        var imported = 0
        DefaultData.migrateIfNeeded(
            needed = LocalConfig.needUpHttpTTS,
            import = { imported++ },
            markUpToDate = LocalConfig::markHttpTTSUpToDate,
        )

        assertEquals(1, imported)
        assertFalse(LocalConfig.needUpHttpTTS)
        assertTrue(LocalConfig.needUpTxtTocRule)
        assertTrue(LocalConfig.needUpDictRule)
    }

    @Test
    fun failedImportKeepsMarkerForRetry() {
        var marks = 0
        DefaultData.migrateIfNeeded(
            needed = true,
            import = { error("database unavailable") },
            markUpToDate = { marks++ },
        )

        assertEquals(0, marks)
        assertTrue(LocalConfig.needUpHttpTTS)
        assertTrue(DefaultData.hasPendingMigration)
    }
}
