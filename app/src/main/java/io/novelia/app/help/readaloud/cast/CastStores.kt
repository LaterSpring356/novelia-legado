// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.readaloud.cast

import io.novelia.app.data.appDb
import io.novelia.app.data.entities.BgmPoolEntity
import io.novelia.app.data.entities.BgmPoolMember
import io.novelia.app.data.entities.BgmSceneMark
import io.novelia.app.data.entities.BookCastMemory
import io.novelia.app.data.entities.CastCharacter
import io.novelia.app.data.entities.ChapterRoleAssignment
import io.novelia.app.data.entities.RegexCastRule
import io.novelia.app.data.entities.VoicePoolEntity
import io.novelia.app.data.entities.VoicePoolMember
import io.novelia.app.help.readaloud.effect.VoiceEffectStore
import java.util.UUID

object VoicePoolStore {

    fun defaultPools(): List<VoicePoolEntity> = listOf(
        VoicePoolEntity(label = "旁白", sortOrder = 0),
        VoicePoolEntity(label = "男青年", sortOrder = 1),
        VoicePoolEntity(label = "女少女", sortOrder = 2),
        VoicePoolEntity(label = "男中年", sortOrder = 3),
        VoicePoolEntity(label = "女御姐", sortOrder = 4),
        VoicePoolEntity(label = "老年", sortOrder = 5),
    )

    suspend fun listPools(): List<VoicePoolEntity> {
        if (appDb.voicePoolDao.poolCount() == 0) {
            defaultPools().forEach { appDb.voicePoolDao.insertPoolIgnore(it) }
        }
        return appDb.voicePoolDao.getAllPools()
    }

    suspend fun savePool(label: String, enabled: Boolean = true) {
        val clean = label.trim()
        if (clean.isEmpty()) return
        val nextOrder = (listPools().maxOfOrNull { it.sortOrder } ?: 0) + 1
        appDb.voicePoolDao.upsertPool(VoicePoolEntity(label = clean, sortOrder = nextOrder, enabled = enabled))
    }

    suspend fun deletePool(label: String) {
        appDb.voicePoolDao.deleteMembersByPool(label)
        appDb.voicePoolDao.deletePool(label)
    }

    suspend fun listMembers(poolLabel: String): List<VoicePoolMember> =
        appDb.voicePoolDao.getMembers(poolLabel)

    suspend fun addMember(poolLabel: String, voiceId: String, displayName: String) {
        appDb.voicePoolDao.upsertMember(
            VoicePoolMember(poolLabel = poolLabel, voiceId = voiceId.trim(), displayName = displayName.trim())
        )
    }

    suspend fun removeMember(poolLabel: String, voiceId: String) {
        appDb.voicePoolDao.deleteMember(poolLabel, voiceId)
    }
}

object RegexCastRuleStore {

    suspend fun listRules(): List<RegexCastRule> = appDb.regexCastRuleDao.getAllRules()

    suspend fun compiledEnabledEffects(): List<RegexCastEffect> =
        appDb.regexCastRuleDao.getEnabledRules().mapNotNull { rule ->
            val regex = runCatching { Regex(rule.pattern) }.getOrNull() ?: return@mapNotNull null
            RegexCastEffect(
                pattern = regex,
                label = rule.name,
                voiceId = rule.voiceId.takeIf { it.isNotBlank() },
                voiceEffect = rule.voiceEffect,
                soundEffect = rule.soundEffect,
                muteText = rule.muteText,
            )
        }

    suspend fun saveRule(rule: RegexCastRule) {
        val id = rule.id.ifBlank { UUID.randomUUID().toString() }
        appDb.regexCastRuleDao.upsertRule(rule.copy(id = id, name = rule.name.trim(), pattern = rule.pattern.trim()))
    }

    suspend fun deleteRule(id: String) {
        appDb.regexCastRuleDao.deleteRule(id)
    }
}

object BookCastStore {

    suspend fun listCharacters(bookUrl: String): List<CastCharacter> =
        if (bookUrl.isBlank()) appDb.castCharacterDao.getAllGlobal()
        else appDb.castCharacterDao.getByBook(bookUrl)

    suspend fun saveCharacter(character: CastCharacter) {
        val id = character.id.ifBlank { UUID.randomUUID().toString() }
        appDb.castCharacterDao.upsert(
            character.copy(id = id, updatedAt = System.currentTimeMillis())
        )
        VoiceEffectStore.invalidateCharacters()
    }

    suspend fun deleteCharacter(id: String) {
        appDb.castCharacterDao.deleteById(id)
        VoiceEffectStore.forgetCharacter(id)
    }

    suspend fun listMemory(bookUrl: String): List<BookCastMemory> =
        appDb.castCharacterDao.getMemoryByBook(bookUrl)

    suspend fun saveMemory(memory: BookCastMemory) {
        appDb.castCharacterDao.upsertMemory(memory.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveChapterAssignments(
        bookUrl: String,
        chapterIndex: Int,
        assignments: List<ChapterRoleAssignment>,
    ) {
        appDb.castCharacterDao.clearChapterAssignments(bookUrl, chapterIndex)
        if (assignments.isNotEmpty()) {
            appDb.castCharacterDao.upsertAssignments(assignments)
        }
    }

    suspend fun getChapterAssignments(bookUrl: String, chapterIndex: Int): List<ChapterRoleAssignment> =
        appDb.castCharacterDao.getChapterAssignments(bookUrl, chapterIndex)
}

object BgmPoolStore {

    fun defaultPools(): List<BgmPoolEntity> = listOf(
        BgmPoolEntity(name = "日常", sortOrder = 0, volume = 0.22f),
        BgmPoolEntity(name = "战斗", sortOrder = 1, volume = 0.28f),
        BgmPoolEntity(name = "悬疑", sortOrder = 2, volume = 0.25f),
        BgmPoolEntity(name = "抒情", sortOrder = 3, volume = 0.22f),
    )

    suspend fun listPools(): List<BgmPoolEntity> {
        if (appDb.bgmPoolDao.poolCount() == 0) {
            defaultPools().forEach { appDb.bgmPoolDao.insertPoolIgnore(it) }
        }
        return appDb.bgmPoolDao.getAllPools()
    }

    suspend fun savePool(pool: BgmPoolEntity) {
        val clean = pool.name.trim()
        if (clean.isEmpty()) return
        appDb.bgmPoolDao.upsertPool(pool.copy(name = clean, volume = pool.volume.coerceIn(0f, 1f)))
    }

    suspend fun deletePool(name: String) {
        appDb.bgmPoolDao.deleteMembersByPool(name)
        appDb.bgmPoolDao.deletePool(name)
    }

    suspend fun listMembers(poolName: String): List<BgmPoolMember> =
        appDb.bgmPoolDao.getMembers(poolName)

    suspend fun addMember(poolName: String, audioUri: String, title: String) {
        appDb.bgmPoolDao.upsertMember(
            BgmPoolMember(poolName = poolName, audioUri = audioUri.trim(), title = title.trim())
        )
    }

    suspend fun removeMember(poolName: String, audioUri: String) {
        appDb.bgmPoolDao.deleteMember(poolName, audioUri)
    }

    suspend fun markScene(bookUrl: String, chapterIndex: Int, paragraphIndex: Int, poolName: String) {
        appDb.bgmPoolDao.upsertSceneMark(
            BgmSceneMark(
                bookUrl = bookUrl,
                chapterIndex = chapterIndex,
                paragraphIndex = paragraphIndex,
                poolName = poolName,
            )
        )
    }

    suspend fun getSceneMarks(bookUrl: String, chapterIndex: Int): List<BgmSceneMark> =
        appDb.bgmPoolDao.getSceneMarks(bookUrl, chapterIndex)
}
