// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.dao

import android.app.Application
import androidx.room.Room
import io.novelia.app.data.AppDatabase
import io.novelia.app.data.entities.VoiceEffectPreset
import io.novelia.app.help.readaloud.effect.VoiceEffectStore
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
class VoiceEffectDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: VoiceEffectDao

    @Before
    fun setUp() {
        val application = RuntimeEnvironment.getApplication()
        application.injectAsAppCtx()
        database = Room.inMemoryDatabaseBuilder(application, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.voiceEffectDao
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun crudAndOrderPersistenceWorkAsExpected() = runTest {
        val builtins = VoiceEffectStore.builtins()
        builtins.forEachIndexed { index, preset ->
            dao.insertIgnore(preset.copy(order = index))
        }

        assertEquals(4, dao.count())
        val all = dao.getAll()
        assertEquals(listOf("魔王", "哥布林", "机器人", "心声混响"), all.map { it.name })

        val robot = requireNotNull(dao.getOne("机器人"))
        assertTrue(robot.metal)
        dao.update(robot.copy(pitch = 1.3f, enabled = false))

        val updated = requireNotNull(dao.getOne("机器人"))
        assertEquals(1.3f, updated.pitch, 0.0001f)
        assertEquals(false, updated.enabled)

        dao.deleteByName("机器人")
        assertNull(dao.getOne("机器人"))
        assertEquals(3, dao.count())
    }
}
