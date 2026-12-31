// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import android.app.Application
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import io.novelia.app.constant.PreferKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReadAloudSettingsMappingTest {

    private lateinit var context: Application

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication().also { it.injectAsAppCtx() }
    }

    @After
    fun tearDown() {
        runBlocking {
            context.dataStore.edit { it.remove(booleanPreferencesKey(PreferKey.readAloudLoudnessBalance)) }
        }
    }

    @Test
    fun `响度平衡设置写入并映射到 ReadAloudPreferences`() = runBlocking {
        withTimeout(15_000) {
            val repository = ReadAloudSettingsRepository(context, SettingsRepository(context))
            repository.setReadAloudLoudnessBalance(true)
            assertEquals(true, repository.preferences.first { it.readAloudLoudnessBalance }.readAloudLoudnessBalance)

            repository.setReadAloudLoudnessBalance(false)
            assertEquals(false, repository.preferences.first { !it.readAloudLoudnessBalance }.readAloudLoudnessBalance)
        }
    }
}
