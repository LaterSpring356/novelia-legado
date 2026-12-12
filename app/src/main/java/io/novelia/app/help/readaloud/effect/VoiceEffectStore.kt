// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.readaloud.effect

import io.novelia.app.data.appDb
import io.novelia.app.data.entities.VoiceEffectPreset
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.utils.GSON

/**
 * 变声器的读写出口（管理页与朗读服务都只经这里，不直连 DAO）。
 *
 * 1. 首次进入时灌入内置的四个免费预设（魔王/哥布林/机器人/心声混响），用户删干净后下次读取会补回；
 * 2. 提供同步可读的内存快照，供非挂起上下文的 ExoPlayer/TTS 回调安全读取；
 * 3. M1 支持通过 [ReadConfig.voiceEffectPreset] 选定全局生效预设，并预留 M3 角色级/段级覆盖入口。
 */
object VoiceEffectStore {

    /** 平台混响预设号（AudioEffect.PRESET_*），0 = 不加混响。 */
    const val REVERB_NONE = 0
    const val REVERB_SMALL_ROOM = 1
    const val REVERB_MEDIUM_ROOM = 2
    const val REVERB_LARGE_ROOM = 3
    const val REVERB_MEDIUM_HALL = 4
    const val REVERB_LARGE_HALL = 5
    const val REVERB_PLATE = 6

    /** 每次写库 +1，朗读侧据此决定要不要重取快照。 */
    @Volatile
    var version: Int = 0
        private set

    /** 「无变声」选项的取值。 */
    const val NONE = ""

    /** 内置「心声混响」预设名（供后续 M3 角色分配复用）。 */
    const val THOUGHT_EFFECT = "心声混响"

    /** 内置预设：全部用平台音高/混响/带通组合出来的免费方案，不引第三方库。 */
    fun builtins(): List<VoiceEffectPreset> = listOf(
        VoiceEffectPreset(
            name = "魔王",
            pitch = 0.62f,
            speed = 0.92f,
            reverbPreset = REVERB_LARGE_HALL,
            builtin = true,
        ),
        VoiceEffectPreset(
            name = "哥布林",
            pitch = 1.9f,
            speed = 1.25f,
            builtin = true,
        ),
        VoiceEffectPreset(
            name = "机器人",
            pitch = 1.08f,
            metal = true,
            builtin = true,
        ),
        VoiceEffectPreset(
            name = "心声混响",
            pitch = 0.97f,
            speed = 0.95f,
            reverbPreset = REVERB_MEDIUM_ROOM,
            builtin = true,
        ),
    )

    @Volatile
    private var presets: Map<String, VoiceEffectPreset> = emptyMap()

    @Volatile
    private var effectsOfCharacter: Map<String, String> = emptyMap()

    @Volatile
    private var loadedVersion = -1

    suspend fun list(): List<VoiceEffectPreset> {
        if (appDb.voiceEffectDao.count() == 0) seedBuiltins()
        return appDb.voiceEffectDao.getAll().also {
            presets = it.associateBy { p -> p.name }
            loadedVersion = version
        }
    }

    suspend fun enabledNames(): List<String> = list().filter { it.enabled }.map { it.name }

    suspend fun usableName(name: String): String =
        if (name in enabledNames()) name else NONE

    private suspend fun seedBuiltins() {
        builtins().forEachIndexed { index, preset ->
            appDb.voiceEffectDao.insertIgnore(preset.copy(order = index))
        }
    }

    suspend fun save(preset: VoiceEffectPreset) {
        val old = appDb.voiceEffectDao.getOne(preset.name)
        if (old == null) {
            appDb.voiceEffectDao.insert(
                preset.copy(
                    order = (list().maxOfOrNull { it.order } ?: 0) + 1,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        } else {
            appDb.voiceEffectDao.update(
                preset.copy(
                    builtin = old.builtin,
                    createdAt = old.createdAt,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
        bump()
    }

    suspend fun setEnabled(name: String, enabled: Boolean) {
        appDb.voiceEffectDao.getOne(name)?.let {
            it.enabled = enabled
            it.updatedAt = System.currentTimeMillis()
            appDb.voiceEffectDao.update(it)
            if (!enabled && ReadConfig.voiceEffectPreset == name) {
                ReadConfig.voiceEffectPreset = NONE
            }
        }
        bump()
    }

    suspend fun delete(name: String) {
        appDb.voiceEffectDao.deleteByName(name)
        if (ReadConfig.voiceEffectPreset == name) {
            ReadConfig.voiceEffectPreset = NONE
        }
        bump()
    }

    suspend fun restoreBuiltins() {
        builtins().forEachIndexed { index, preset ->
            appDb.voiceEffectDao.insertIgnore(preset.copy(order = -100 + index))
        }
        bump()
    }

    suspend fun exportText(): String = GSON.toJson(list())

    /** 导入：同名覆盖参数，新名字追加；返回导入条数，格式不对返回 0。 */
    suspend fun importText(json: String): Int {
        val rows = runCatching {
            GSON.fromJson(json, Array<VoiceEffectPreset>::class.java)?.toList()
        }.getOrNull().orEmpty().map { it.copy(name = it.name.trim()) }
            .filter { it.name.isNotEmpty() }
        if (rows.isEmpty()) return 0
        var nextOrder = (list().maxOfOrNull { it.order } ?: 0) + 1
        rows.forEach { row ->
            val old = appDb.voiceEffectDao.getOne(row.name)
            appDb.voiceEffectDao.insert(row.copy(order = old?.order ?: nextOrder++))
        }
        bump()
        return rows.size
    }

    // ---- 朗读侧（同步快照） ----

    /** 刷新预设与角色变声映射快照；版本没变且已加载时为空操作。 */
    suspend fun refresh() {
        if (loadedVersion == version && presets.isNotEmpty()) return
        if (appDb.voiceEffectDao.count() == 0) seedBuiltins()
        presets = appDb.voiceEffectDao.getAll().associateBy { it.name }
        effectsOfCharacter = appDb.castCharacterDao.getAllGlobal()
            .filter { it.voiceEffect.isNotBlank() }
            .associate { it.id to it.voiceEffect }
        loadedVersion = version
    }

    /** 这个名字的预设（停用的算没有）。 */
    fun byName(name: String): VoiceEffectPreset? =
        presets[name]?.takeIf { it.enabled }

    /** 当前全局选中的生效变声器预设（空串或已停用返回 null）。 */
    fun activePreset(): VoiceEffectPreset? {
        val name = ReadConfig.voiceEffectPreset
        if (name.isBlank()) return null
        return byName(name)
    }

    /** 选中/切换全局变声器预设（传入 [NONE] 即关闭）。 */
    fun selectActive(name: String) {
        ReadConfig.voiceEffectPreset = name
    }

    /** 这一层是不是会话级效果（混响 / 金属感）：仅 ExoPlayer 持有播放器会话时可挂接。 */
    fun needsSessionEffect(preset: VoiceEffectPreset?): Boolean =
        preset != null && (preset.reverbPreset != REVERB_NONE || preset.metal)

    /** 角色级变声器预设（未分配或预设已停用返回 null）。 */
    fun ofCharacter(characterId: String?): VoiceEffectPreset? {
        if (characterId.isNullOrBlank()) return null
        return byName(effectsOfCharacter[characterId] ?: return null)
    }

    /** 三层变声器优先级：段级 > 角色级 > 全局激活预设。 */
    fun ofSpeech(paragraphEffect: String? = null, characterId: String? = null): VoiceEffectPreset? =
        paragraphEffect?.takeIf { it.isNotBlank() }?.let(::byName)
            ?: ofCharacter(characterId)
            ?: activePreset()

    fun forgetCharacter(characterId: String) {
        if (effectsOfCharacter[characterId] == null) return
        effectsOfCharacter = effectsOfCharacter - characterId
        bump()
    }

    fun invalidateCharacters() {
        effectsOfCharacter = emptyMap()
        bump()
    }

    private fun bump() {
        version++
    }
}
