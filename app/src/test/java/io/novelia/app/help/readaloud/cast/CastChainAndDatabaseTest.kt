// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.readaloud.cast

import android.app.Application
import androidx.room.Room
import io.novelia.app.data.AppDatabase
import io.novelia.app.data.entities.BgmPoolEntity
import io.novelia.app.data.entities.BgmPoolMember
import io.novelia.app.data.entities.BgmSceneMark
import io.novelia.app.data.entities.BookCastMemory
import io.novelia.app.data.entities.CastCharacter
import io.novelia.app.data.entities.ChapterRoleAssignment
import io.novelia.app.data.entities.RegexCastRule
import io.novelia.app.data.entities.VoicePoolEntity
import io.novelia.app.data.entities.VoicePoolMember
import io.novelia.app.help.readaloud.resolve.LocalCharacterSpeakerResolver
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
class CastChainAndDatabaseTest {

    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        app.injectAsAppCtx()
        database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun regexCastSplitterSplitsVoiceEffectAndMutedSoundEffects() {
        val raw = "【系统】叮！欢迎进入副本。"
        val effects = listOf(
            RegexCastEffect(
                pattern = Regex("【系统】"),
                label = "system",
                voiceEffect = "机器人",
                soundEffect = "ding.mp3",
                muteText = true,
            ),
            RegexCastEffect(
                pattern = Regex("叮！"),
                label = "chime",
                voiceId = "voice_sys",
                voiceEffect = "机器人",
            ),
        )
        val result = RegexCastSplitter.split(base = 10, raw = raw, effects = effects)
        assertEquals(2, result.parts.size)
        assertEquals("叮！", result.parts[0].text)
        assertEquals("ding.mp3", result.parts[0].sound)
        assertEquals("voice_sys", result.parts[0].voiceId)
        assertEquals("机器人", result.parts[0].voiceEffect)
        assertEquals("欢迎进入副本。", result.parts[1].text)
        assertEquals(16, result.parts[1].start)
    }

    @Test
    fun localSpeakerResolverAndAiAssignmentParserWorkAccurately() {
        val paragraphs = listOf(
            "夜色渐深。",
            "林峰轻声说道：“今晚我们出发。”",
            "‘一定要小心。’",
        )
        val resolved = LocalCharacterSpeakerResolver.resolveParagraphs(paragraphs, listOf("林峰", "苏瑶"))
        assertEquals(LocalCharacterSpeakerResolver.UtteranceKind.NARRATION, resolved[0].kind)
        assertEquals(LocalCharacterSpeakerResolver.UtteranceKind.DIALOGUE, resolved[1].kind)
        assertEquals("林峰", resolved[1].speakerName)
        assertEquals(LocalCharacterSpeakerResolver.UtteranceKind.THOUGHT, resolved[2].kind)
        assertEquals("林峰", resolved[2].speakerName)

        val aiJson = """
            ```json
            [
              {"index": 1, "speaker": "林峰", "pool": "男青年", "thought": false},
              {"index": 2, "speaker": "林峰", "pool": "男青年", "thought": true},
              {"index": 99, "speaker": "越界忽略", "pool": "", "thought": false}
            ]
            ```
        """.trimIndent()
        val parsed = AiCastAssignUseCase.parseAssignmentJson(aiJson, paragraphs.size)
        assertEquals(2, parsed.size)
        assertEquals("林峰", parsed[0].speakerName)
        assertTrue(parsed[1].isThought)
    }

    @Test
    fun roomV111CastAndBgmTablesSupportFullCrud() = runTest {
        database.voicePoolDao.upsertPool(VoicePoolEntity(label = "男青年", sortOrder = 1))
        database.voicePoolDao.upsertMember(VoicePoolMember(poolLabel = "男青年", voiceId = "tts_1", displayName = "清朗男声"))
        assertEquals(1, database.voicePoolDao.getMembers("男青年").size)

        database.regexCastRuleDao.upsertRule(
            RegexCastRule(id = "r1", name = "心声", pattern = "‘[^’]+’", voiceEffect = "心声混响")
        )
        assertEquals(1, database.regexCastRuleDao.getEnabledRules().size)

        database.castCharacterDao.upsert(
            CastCharacter(id = "c1", bookUrl = "book://1", name = "林峰", poolLabel = "男青年", voiceEffect = "魔王")
        )
        database.castCharacterDao.upsertMemory(
            BookCastMemory(bookUrl = "book://1", characterName = "林峰", aliases = "峰哥", poolLabel = "男青年")
        )
        database.castCharacterDao.upsertAssignments(
            listOf(ChapterRoleAssignment(bookUrl = "book://1", chapterIndex = 0, paragraphIndex = 1, characterId = "c1"))
        )
        assertEquals(1, database.castCharacterDao.getByBook("book://1").size)
        assertEquals(1, database.castCharacterDao.getMemoryByBook("book://1").size)
        assertEquals(1, database.castCharacterDao.getChapterAssignments("book://1", 0).size)

        database.bgmPoolDao.upsertPool(BgmPoolEntity(name = "战斗", volume = 0.3f))
        database.bgmPoolDao.upsertMember(BgmPoolMember(poolName = "战斗", audioUri = "file:///battle.mp3", title = "Battle"))
        database.bgmPoolDao.upsertSceneMark(BgmSceneMark(bookUrl = "book://1", chapterIndex = 0, paragraphIndex = 5, poolName = "战斗"))
        assertEquals(1, database.bgmPoolDao.getMembers("战斗").size)
        assertEquals(1, database.bgmPoolDao.getSceneMarks("book://1", 0).size)
    }
}
