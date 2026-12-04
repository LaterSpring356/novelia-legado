package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.api.NoveliaApiConfig
import io.novelia.app.domain.novelia.NoveliaContentKind

/**
 * Local [io.novelia.app.data.entities.Book] mirror conventions for Novelia cloud favorites.
 *
 * - [ORIGIN_WEB] / [ORIGIN_WENKU] mark cloud-bound books for bookshelf tabs.
 * - [bookUrl] is stable and points at the upstream detail API used by the built-in source (P2).
 */
object NoveliaBookMirror {
    const val ORIGIN_WEB = "novelia.web"
    const val ORIGIN_WENKU = "novelia.wenku"
    /** 文库分卷阅读实体：本地 EPUB + notShelf，不进云同步 / 书架 */
    const val ORIGIN_WENKU_VOLUME = "novelia.wenku.volume"
    const val ORIGIN_NAME = "Novelia"
    const val LEGACY_READ_RECORD_KEY_PREFIX = "legacy:"

    /** Stored on [io.novelia.app.data.entities.Book.variable] for bilingual card rendering. */
    const val VAR_TITLE_JP = "noveliaTitleJp"
    const val VAR_TITLE_ZH = "noveliaTitleZh"
    const val VAR_ATTENTIONS = "noveliaAttentions"
    const val VAR_KEYWORDS = "noveliaKeywords"
    const val VAR_STATUS = "noveliaStatus"
    const val VAR_INTRO_JP = "noveliaIntroJp"
    const val VAR_INTRO_ZH = "noveliaIntroZh"
    const val VAR_POINTS = "noveliaPoints"
    const val VAR_TOTAL_CHARS = "noveliaTotalChars"
    const val VAR_VISITED = "noveliaVisited"
    const val VAR_SYNC_AT = "noveliaSyncAt"
    const val VAR_TR_JP = "noveliaTrJp"
    const val VAR_TR_BAIDU = "noveliaTrBaidu"
    const val VAR_TR_YOUDAO = "noveliaTrYoudao"
    const val VAR_TR_GPT = "noveliaTrGpt"
    const val VAR_TR_SAKURA = "noveliaTrSakura"
    const val VAR_CHAPTER_TITLE_JP = "noveliaChapterTitleJp"
    const val VAR_CHAPTER_TITLE_ZH = "noveliaChapterTitleZh"
    const val VAR_ARTISTS = "noveliaArtists"
    const val VAR_PUBLISHER = "noveliaPublisher"
    const val VAR_IMPRINT = "noveliaImprint"
    const val VAR_LEVEL = "noveliaLevel"
    const val VAR_WEB_IDS = "noveliaWebIds"
    const val VAR_WENKU_VOLUMES = "noveliaWenkuVolumes"
    /** 父书：最近阅读卷 */
    const val VAR_LAST_VOLUME_INDEX = "noveliaLastVolumeIndex"
    const val VAR_LAST_VOLUME_BOOK_URL = "noveliaLastVolumeBookUrl"
    const val VAR_LAST_VOLUME_FILENAME = "noveliaLastVolumeFilename"
    /** 卷 Book → 父书 / 分卷身份 */
    const val VAR_PARENT_BOOK_URL = "noveliaParentBookUrl"
    const val VAR_VOLUME_NOVEL_ID = "noveliaVolumeNovelId"
    const val VAR_VOLUME_FILENAME = "noveliaVolumeFilename"
    const val VAR_VOLUME_INDEX = "noveliaVolumeIndex"
    const val VAR_VOLUME_ASIN = "noveliaVolumeAsin"
    const val VAR_VOLUME_TITLE = "noveliaVolumeTitle"
    /** 卷 Book 当前缓存的显示变体指纹（jp 或 mode|translationsMode|engines） */
    const val VAR_VOLUME_FILE_FINGERPRINT = "noveliaWenkuActiveFingerprint"
    /**
     * 历史字段：旧版「挂载本地 epub」写在父书 / 卷 Book variable 上。
     * 卷仓已改为仅云端缓存；读写路径忽略这些 key，开读时会清掉卷上的 URI 标记。
     */
    const val VAR_LOCAL_EPUB_SOURCES = "noveliaLocalEpubSources"
    const val VAR_LOCAL_SOURCE_URI = "noveliaLocalSourceUri"
    /** 云收藏夹 id（旁路建模，不写 book_groups / Book.group） */
    const val VAR_FAVORED_ID = "noveliaFavoredId"

    private val webUrlRegex =
        Regex("""^https://n\.novelia\.cc/api/novel/([^/]+)/([^/]+)/?$""")
    private val wenkuUrlRegex =
        Regex("""^https://n\.novelia\.cc/api/wenku/([^/]+)/?$""")

    fun origin(kind: NoveliaContentKind): String =
        if (kind == NoveliaContentKind.Web) ORIGIN_WEB else ORIGIN_WENKU

    fun isCloudOrigin(origin: String): Boolean =
        origin == ORIGIN_WEB || origin == ORIGIN_WENKU

    /** 可上架的 Novelia 产品书（网络 / 文库父书）；不含技术卷 */
    fun isProductShelfOrigin(origin: String): Boolean = isCloudOrigin(origin)

    /** 文库分卷技术实体（notShelf 本地仓，不进书架） */
    fun isTechnicalVolumeOrigin(origin: String): Boolean =
        origin == ORIGIN_WENKU_VOLUME

    /** 任意 Novelia 书（网络 / 文库父书 / 文库卷） */
    fun isNoveliaOrigin(origin: String): Boolean =
        origin == ORIGIN_WEB || origin == ORIGIN_WENKU || origin == ORIGIN_WENKU_VOLUME

    /** 启动 purge 时保留：产品书 + 文库卷；独立本地与第三方书源书不保留 */
    fun isRetainedThroughPurge(origin: String): Boolean = isNoveliaOrigin(origin)

    fun purgeUnsupportedBooks() {
        val victims = io.novelia.app.data.appDb.bookDao.all.filterNot {
            isRetainedThroughPurge(it.origin)
        }
        if (victims.isEmpty()) return
        victims.forEach { book ->
            io.novelia.app.model.localBook.LocalBook.deleteBook(book, deleteOriginal = false)
            io.novelia.app.data.appDb.bookChapterDao.delByBook(book.bookUrl)
            io.novelia.app.data.appDb.bookDao.delete(book)
        }
        runCatching { io.novelia.app.data.appDb.searchBookDao.clearExpired(System.currentTimeMillis()) }
    }

    /**
     * 阅读页可即时切换的 Novelia 显示面板。
     * 仅网络书：段级组装便宜。文库需整卷重下 EPUB，改在详情页选版本。
     */
    fun isDisplayOrigin(origin: String): Boolean =
        origin == ORIGIN_WEB

    /** 可能出现主辅字排版的内容源（网络组装 / 文库双语 EPUB） */
    fun isBilingualContentOrigin(origin: String): Boolean =
        origin == ORIGIN_WEB || origin == ORIGIN_WENKU_VOLUME

    fun webBookUrl(providerId: String, novelId: String): String =
        "${NoveliaApiConfig.BusinessBaseUrl.trimEnd('/')}/novel/$providerId/$novelId"

    fun wenkuBookUrl(novelId: String): String =
        "${NoveliaApiConfig.BusinessBaseUrl.trimEnd('/')}/wenku/$novelId"

    fun stableId(kind: NoveliaContentKind, providerOrId: String, novelId: String? = null): String =
        when (kind) {
            NoveliaContentKind.Web -> "$providerOrId:${novelId.orEmpty()}"
            NoveliaContentKind.Wenku -> "wenku:$providerOrId"
        }

    /**
     * Stable reading-history identity for a Novelia book URL.
     *
     * The provider/novel pair survives title, author and local book-source changes.
     * Non-Novelia URLs return null so callers can retain old data under a legacy key.
     */
    fun readRecordKey(origin: String, bookUrl: String): String? = when (origin) {
        ORIGIN_WEB -> parseWebBookUrl(bookUrl)?.let { (providerId, novelId) ->
            stableId(NoveliaContentKind.Web, providerId, novelId)
        }
        ORIGIN_WENKU -> parseWenkuBookUrl(bookUrl)?.let { novelId ->
            stableId(NoveliaContentKind.Wenku, novelId)
        }
        else -> null
    }

    fun legacyReadRecordKey(bookName: String, bookAuthor: String): String =
        "$LEGACY_READ_RECORD_KEY_PREFIX${bookName}|${bookAuthor}"

    fun bookUrlForReadRecordKey(recordKey: String): String? = when {
        recordKey.startsWith(LEGACY_READ_RECORD_KEY_PREFIX) -> null
        recordKey.startsWith("wenku:") -> recordKey.substringAfter("wenku:")
            .takeIf { it.isNotBlank() }
            ?.let(::wenkuBookUrl)
        else -> recordKey.split(':', limit = 2)
            .takeIf { it.size == 2 && it[0].isNotBlank() && it[1].isNotBlank() }
            ?.let { (providerId, novelId) -> webBookUrl(providerId, novelId) }
    }

    fun parseWebBookUrl(bookUrl: String): Pair<String, String>? {
        val match = webUrlRegex.matchEntire(bookUrl.trim()) ?: return null
        return match.groupValues[1] to match.groupValues[2]
    }

    fun parseWenkuBookUrl(bookUrl: String): String? {
        val match = wenkuUrlRegex.matchEntire(bookUrl.trim()) ?: return null
        return match.groupValues[1]
    }

    /** Upstream comment `site` for a web novel: `web-{providerId}-{novelId}`. */
    fun webCommentSite(providerId: String, novelId: String): String =
        "web-$providerId-$novelId"

    /** Upstream comment `site` for a wenku novel: `wenku-{novelId}`. */
    fun wenkuCommentSite(novelId: String): String = "wenku-$novelId"
}

