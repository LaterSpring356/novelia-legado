package io.novelia.app.help

import io.novelia.app.data.appDb
import io.novelia.app.data.entities.DictRule
import io.novelia.app.data.entities.HttpTTS
import io.novelia.app.data.entities.KeyboardAssist
import io.novelia.app.data.entities.ReplaceRule
import io.novelia.app.data.entities.TxtTocRule
import io.novelia.app.data.tagdict.TagDictDatabase
import io.novelia.app.data.tagdict.TagDictEntity
import io.novelia.app.data.tagdict.TagDictJsonParser
import io.novelia.app.data.tagdict.TagDictSourceEntity
import io.novelia.app.domain.tagdict.TagDictRepository
import io.novelia.app.help.config.LocalConfig
import io.novelia.app.help.config.ThemeConfigStore
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.parseReadStyleConfigList
import io.novelia.app.help.coroutine.Coroutine
import io.novelia.app.model.BookCover
import io.novelia.app.utils.GSON
import io.novelia.app.utils.fromJsonArray
import io.novelia.app.utils.fromJsonObject
import io.novelia.app.utils.printOnDebug
import org.koin.java.KoinJavaComponent.get
import splitties.init.appCtx
import java.io.File

object DefaultData {

    private const val BUILT_IN_TAG_DICT_SOURCE_ID = "novelia.builtin.tags"
    private const val BUILT_IN_TAG_DICT_NAME = "Novelia 内置标签词典"

    fun upVersion() {
        if (!hasPendingMigration) return
        Coroutine.async {
            migrateIfNeeded(
                needed = LocalConfig.needUpHttpTTS,
                import = ::importDefaultHttpTTS,
                markUpToDate = LocalConfig::markHttpTTSUpToDate,
            )
            migrateIfNeeded(
                needed = LocalConfig.needUpTxtTocRule,
                import = ::importDefaultTocRules,
                markUpToDate = LocalConfig::markTxtTocRuleUpToDate,
            )
            migrateIfNeeded(
                needed = LocalConfig.needUpDictRule,
                import = ::importDefaultDictRules,
                markUpToDate = LocalConfig::markDictRuleUpToDate,
            )
            migrateIfNeeded(
                needed = LocalConfig.needUpTagDict,
                import = ::importDefaultTagDict,
                markUpToDate = LocalConfig::markTagDictUpToDate,
            )
        }.onError {
            it.printOnDebug()
        }
    }

    internal val hasPendingMigration: Boolean
        get() = LocalConfig.needUpHttpTTS || LocalConfig.needUpTxtTocRule ||
                LocalConfig.needUpDictRule || LocalConfig.needUpTagDict

    /** A failed import must leave its marker pending so the next cold start can retry it. */
    internal fun migrateIfNeeded(
        needed: Boolean,
        import: () -> Unit,
        markUpToDate: () -> Unit,
    ) {
        if (!needed) return
        runCatching(import)
            .onSuccess { markUpToDate() }
            .onFailure { it.printOnDebug() }
    }

    val httpTTS: List<HttpTTS> by lazy {
        val json =
            String(
                appCtx.assets.open("defaultData${File.separator}httpTTS.json")
                    .readBytes()
            )
        HttpTTS.fromJsonArray(json).getOrElse {
            emptyList()
        }
    }

    val readConfigs: List<ReadBookConfig.Config> by lazy {
        val json = String(
            appCtx.assets.open("defaultData${File.separator}${ReadBookConfig.configFileName}")
                .readBytes()
        )
        parseReadStyleConfigList(GSON, json).getOrNull()
            ?: emptyList()
    }

    val txtTocRules: List<TxtTocRule> by lazy {
        val json = String(
            appCtx.assets.open("defaultData${File.separator}txtTocRule.json")
                .readBytes()
        )
        GSON.fromJsonArray<TxtTocRule>(json).getOrNull() ?: emptyList()
    }

    val themeConfigs: List<ThemeConfigStore.Config> by lazy {
        val json = String(
            appCtx.assets.open("defaultData${File.separator}${ThemeConfigStore.configFileName}")
                .readBytes()
        )
        GSON.fromJsonArray<ThemeConfigStore.Config>(json).getOrNull() ?: emptyList()
    }

    val coverRule: BookCover.CoverRule by lazy {
        val json = String(
            appCtx.assets.open("defaultData${File.separator}coverRule.json")
                .readBytes()
        )
        GSON.fromJsonObject<BookCover.CoverRule>(json).getOrThrow()
    }

    val dictRules: List<DictRule> by lazy {
        val json = String(
            appCtx.assets.open("defaultData${File.separator}dictRules.json")
                .readBytes()
        )
        GSON.fromJsonArray<DictRule>(json).getOrThrow()
    }

    val tagDict: List<TagDictEntity> by lazy {
        val json = appCtx.assets.open(
            "defaultData${File.separator}tagDict.json"
        ).bufferedReader(Charsets.UTF_8).use { it.readText() }
        TagDictJsonParser.parse(json).map {
            it.copy(sourceId = BUILT_IN_TAG_DICT_SOURCE_ID)
        }
    }

    val keyboardAssists: List<KeyboardAssist> by lazy {
        val json = String(
            appCtx.assets.open("defaultData${File.separator}keyboardAssists.json")
                .readBytes()
        )
        GSON.fromJsonArray<KeyboardAssist>(json).getOrThrow()
    }

    fun importDefaultHttpTTS() {
        appDb.httpTTSDao.deleteDefault()
        appDb.httpTTSDao.insert(*httpTTS.toTypedArray())
    }

    fun importDefaultTocRules() {
        appDb.txtTocRuleDao.deleteDefault()
        appDb.txtTocRuleDao.insert(*txtTocRules.toTypedArray())
    }

    fun importDefaultDictRules() {
        appDb.dictRuleDao.insert(*dictRules.toTypedArray())
    }

    fun importDefaultTagDict() {
        val dao = TagDictDatabase.db.tagDictDao
        dao.deleteBySource(BUILT_IN_TAG_DICT_SOURCE_ID)
        dao.upsertAll(tagDict)
        dao.upsertSource(
            TagDictSourceEntity(
                id = BUILT_IN_TAG_DICT_SOURCE_ID,
                name = BUILT_IN_TAG_DICT_NAME,
                url = "",
                enabled = true,
                entryCount = tagDict.size,
                lastUpdate = System.currentTimeMillis(),
                sortOrder = -1,
            )
        )
        val repository: TagDictRepository = get(TagDictRepository::class.java)
        repository.invalidate()
    }

}
