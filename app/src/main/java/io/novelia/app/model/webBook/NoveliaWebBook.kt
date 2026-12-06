package io.novelia.app.model.webBook

import io.novelia.app.R
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.novelia.AssembledChapter
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.NoveliaChapterAssembler
import io.novelia.app.data.novelia.NoveliaChapterTitles
import io.novelia.app.data.novelia.WenkuVolumeBooks
import io.novelia.app.data.novelia.WenkuVolumeStorage
import io.novelia.app.data.novelia.WenkuVolumeStored
import io.novelia.app.domain.novelia.NoveliaContentRepository
import io.novelia.app.domain.novelia.NoveliaShelfRepository
import io.novelia.app.exception.NoStackTraceException
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.ContentProcessor
import io.novelia.app.help.book.simulatedTotalChapterNum
import kotlinx.coroutines.ensureActive
import org.koin.core.context.GlobalContext
import splitties.init.appCtx
import kotlin.coroutines.coroutineContext

/**
 * Native Novelia API adapter for cloud mirror origins.
 *
 * 文库父书只负责详情/分卷元数据；正文在 [WenkuVolumeBooks] 创建的本地 EPUB 卷 Book 上阅读。
 */
object NoveliaWebBook {

    private const val CHAPTER_PREFIX = "chapter/"
    private const val VOLUME_PREFIX = "volume/"

    private val contentRepository: NoveliaContentRepository
        get() = GlobalContext.get().get()

    private val shelfRepository: NoveliaShelfRepository
        get() = GlobalContext.get().get()

    fun isNoveliaBook(book: Book): Boolean =
        NoveliaBookMirror.isCloudOrigin(book.origin)

    suspend fun getBookInfo(book: Book, canReName: Boolean = true): Book {
        when (book.origin) {
            NoveliaBookMirror.ORIGIN_WEB -> applyWebDetail(book, canReName)
            NoveliaBookMirror.ORIGIN_WENKU -> applyWenkuDetail(book, canReName)
            else -> throw NoStackTraceException("非 Novelia 书籍")
        }
        return book
    }

    suspend fun getChapterList(book: Book): List<BookChapter> {
        val list = when (book.origin) {
            NoveliaBookMirror.ORIGIN_WEB -> webChapters(book)
            NoveliaBookMirror.ORIGIN_WENKU -> {
                // 父书不再维护章级目录；清掉旧 wenku-volume/chap 残留
                WenkuVolumeBooks.scrubLegacyParentChapters(book)
                emptyList()
            }
            else -> throw NoStackTraceException("非 Novelia 书籍")
        }
        if (book.origin == NoveliaBookMirror.ORIGIN_WEB) {
            applyChapterListMeta(book, list)
        }
        return list
    }

    suspend fun getContent(
        book: Book,
        bookChapter: BookChapter,
        needSave: Boolean = true,
    ): String {
        if (bookChapter.isVolume) {
            return bookChapter.tag.orEmpty()
        }
        val content = when (book.origin) {
            NoveliaBookMirror.ORIGIN_WEB -> webContent(book, bookChapter)
            NoveliaBookMirror.ORIGIN_WENKU ->
                throw NoStackTraceException("文库请从详情分卷进入阅读")
            else -> throw NoStackTraceException("非 Novelia 书籍")
        }
        if (needSave) {
            BookHelp.saveContent(book, bookChapter, content)
        }
        return content
    }

    private suspend fun applyWebDetail(book: Book, canReName: Boolean) {
        val (providerId, novelId) = NoveliaBookMirror.parseWebBookUrl(book.bookUrl)
            ?: throw NoStackTraceException("无效的 Novelia Web 书籍地址")
        val detail = contentRepository.getWebNovelDetail(providerId, novelId)
        if (canReName || book.name.isBlank()) {
            book.name = detail.displayTitle
        }
        if (canReName || book.author.isBlank()) {
            book.author = detail.authors.joinToString(", ")
        }
        book.intro = detail.displayIntro
        book.kind = detail.keywords.joinToString(",").ifBlank { detail.type }
        book.wordCount = detail.totalCharacters?.takeIf { it > 0 }?.let { chars ->
            when {
                chars >= 10_000 -> {
                    val wan = chars / 10000.0
                    val text = if (wan >= 10) wan.toInt().toString() else String.format("%.1f", wan)
                    "${text.trimEnd('0').trimEnd('.')}万字"
                }
                else -> "${chars}字"
            }
        }
        book.coverUrl = null
        book.customCoverUrl = null
        book.tocUrl = book.bookUrl
        book.totalChapterNum = detail.toc.count { !it.isVolume }
        book.latestChapterTitle = detail.type
        val syncAtMs = detail.syncAt?.takeIf { it > 0L }?.let { raw ->
            if (raw < 10_000_000_000L) raw * 1000L else raw
        } ?: detail.toc.mapNotNull { it.createAt }.maxOrNull()?.let { raw ->
            if (raw < 10_000_000_000L) raw * 1000L else raw
        }
        if (syncAtMs != null) {
            book.latestChapterTime = syncAtMs
        }
        book.putVariable(NoveliaBookMirror.VAR_TITLE_JP, detail.titleJp.takeIf { it.isNotBlank() })
        book.putVariable(NoveliaBookMirror.VAR_TITLE_ZH, detail.titleZh?.takeIf { it.isNotBlank() })
        book.putVariable(NoveliaBookMirror.VAR_INTRO_JP, detail.introductionJp?.takeIf { it.isNotBlank() })
        book.putVariable(NoveliaBookMirror.VAR_INTRO_ZH, detail.introductionZh?.takeIf { it.isNotBlank() })
        book.putVariable(NoveliaBookMirror.VAR_STATUS, detail.type?.takeIf { it.isNotBlank() })
        book.putVariable(
            NoveliaBookMirror.VAR_ATTENTIONS,
            detail.attentions.takeIf { it.isNotEmpty() }?.joinToString(","),
        )
        book.putVariable(
            NoveliaBookMirror.VAR_KEYWORDS,
            detail.keywords.takeIf { it.isNotEmpty() }?.joinToString(","),
        )
        book.putVariable(NoveliaBookMirror.VAR_POINTS, detail.points?.toString())
        book.putVariable(NoveliaBookMirror.VAR_TOTAL_CHARS, detail.totalCharacters?.toString())
        book.putVariable(NoveliaBookMirror.VAR_VISITED, detail.visited?.toString())
        book.putVariable(NoveliaBookMirror.VAR_SYNC_AT, detail.syncAt?.toString())
        book.putVariable(NoveliaBookMirror.VAR_TR_JP, detail.jp.toString())
        book.putVariable(NoveliaBookMirror.VAR_TR_BAIDU, detail.baidu.toString())
        book.putVariable(NoveliaBookMirror.VAR_TR_YOUDAO, detail.youdao.toString())
        book.putVariable(NoveliaBookMirror.VAR_TR_GPT, detail.gpt.toString())
        book.putVariable(NoveliaBookMirror.VAR_TR_SAKURA, detail.sakura.toString())
    }

    private suspend fun applyWenkuDetail(book: Book, canReName: Boolean) {
        val novelId = NoveliaBookMirror.parseWenkuBookUrl(book.bookUrl)
            ?: throw NoStackTraceException("无效的 Novelia 文库书籍地址")
        val detail = contentRepository.getWenkuDetail(novelId)
        if (canReName || book.name.isBlank()) {
            book.name = detail.displayTitle
        }
        if (canReName || book.author.isBlank()) {
            book.author = detail.authors.joinToString(", ")
        }
        book.intro = detail.introduction
        book.coverUrl = detail.cover?.takeIf { it.isNotBlank() } ?: book.coverUrl
        book.kind = detail.keywords.joinToString(",").ifBlank { detail.level }
        book.tocUrl = book.bookUrl
        // 父书 totalChapterNum 仅作「卷数」展示，阅读走独立卷 Book
        book.totalChapterNum = detail.volumes.size
        book.latestChapterTitle = detail.level
        val publishMs = detail.latestPublishAt?.takeIf { it > 0L }?.let { raw ->
            if (raw < 10_000_000_000L) raw * 1000L else raw
        }
        if (publishMs != null) {
            book.latestChapterTime = publishMs
        }
        book.putVariable(NoveliaBookMirror.VAR_TITLE_JP, detail.title.takeIf { it.isNotBlank() })
        book.putVariable(NoveliaBookMirror.VAR_TITLE_ZH, detail.titleZh?.takeIf { it.isNotBlank() })
        book.putVariable(NoveliaBookMirror.VAR_INTRO_ZH, detail.introduction?.takeIf { it.isNotBlank() })
        book.putVariable(
            NoveliaBookMirror.VAR_KEYWORDS,
            detail.keywords.takeIf { it.isNotEmpty() }?.joinToString(","),
        )
        book.putVariable(
            NoveliaBookMirror.VAR_ARTISTS,
            detail.artists.takeIf { it.isNotEmpty() }?.joinToString(","),
        )
        book.putVariable(NoveliaBookMirror.VAR_PUBLISHER, detail.publisher?.takeIf { it.isNotBlank() })
        book.putVariable(NoveliaBookMirror.VAR_IMPRINT, detail.imprint?.takeIf { it.isNotBlank() })
        book.putVariable(NoveliaBookMirror.VAR_LEVEL, detail.level?.takeIf { it.isNotBlank() })
        book.putVariable(NoveliaBookMirror.VAR_STATUS, detail.level?.takeIf { it.isNotBlank() })
        book.putVariable(NoveliaBookMirror.VAR_VISITED, detail.visited?.toString())
        book.putVariable(NoveliaBookMirror.VAR_SYNC_AT, detail.latestPublishAt?.toString())
        book.putVariable(
            NoveliaBookMirror.VAR_WEB_IDS,
            detail.webIds.takeIf { it.isNotEmpty() }?.joinToString(","),
        )
        val volumesJson = WenkuVolumeStorage.encode(
            detail.volumes.map { volume ->
                WenkuVolumeStored(
                    asin = volume.asin,
                    title = volume.title,
                    cover = volume.cover,
                    coverHires = volume.coverHires,
                    publishAt = volume.publishAt,
                    translated = volume.translated,
                    total = volume.total,
                    baidu = volume.baidu,
                    youdao = volume.youdao,
                    gpt = volume.gpt,
                    sakura = volume.sakura,
                    filename = volume.filename,
                )
            },
        )
        book.putVariable(NoveliaBookMirror.VAR_WENKU_VOLUMES, volumesJson)
        WenkuVolumeBooks.scrubLegacyParentChapters(book)
    }

    private suspend fun webChapters(book: Book): List<BookChapter> {
        val (providerId, novelId) = NoveliaBookMirror.parseWebBookUrl(book.bookUrl)
            ?: throw NoStackTraceException("无效的 Novelia Web 书籍地址")
        val detail = contentRepository.getWebNovelDetail(providerId, novelId)
        return detail.toc.mapIndexed { index, item ->
            val jp = item.titleJp?.trim().orEmpty()
            val zh = item.titleZh?.trim().orEmpty()
            val (primary, secondary) = bilingualChapterTitles(jp, zh)
            BookChapter(
                url = if (item.isVolume) {
                    "$VOLUME_PREFIX$index"
                } else {
                    "$CHAPTER_PREFIX${item.chapterId}"
                },
                title = primary.ifBlank {
                    appCtx.getString(R.string.ui_msg_chapter_title_fallback, index + 1)
                },
                isVolume = item.isVolume,
                baseUrl = book.bookUrl,
                bookUrl = book.bookUrl,
                index = index,
                // 卷名也挂中文 tag，供目录语言切换走 rawZh 回退
                tag = secondary,
            ).also { chapter ->
                if (jp.isNotBlank()) {
                    chapter.putVariable(NoveliaBookMirror.VAR_CHAPTER_TITLE_JP, jp)
                }
                if (zh.isNotBlank() && zh != jp) {
                    chapter.putVariable(NoveliaBookMirror.VAR_CHAPTER_TITLE_ZH, zh)
                }
            }
        }
    }

    private fun bilingualChapterTitles(titleJp: String, titleZh: String): Pair<String, String?> {
        return when {
            titleJp.isNotEmpty() && titleZh.isNotEmpty() && titleZh != titleJp -> titleJp to titleZh
            titleJp.isNotEmpty() -> titleJp to null
            titleZh.isNotEmpty() -> titleZh to null
            else -> "" to null
        }
    }

    private suspend fun webContent(book: Book, bookChapter: BookChapter): String {
        val chapterId = bookChapter.url.removePrefix(CHAPTER_PREFIX).takeIf {
            bookChapter.url.startsWith(CHAPTER_PREFIX) && it.isNotBlank()
        } ?: throw NoStackTraceException("无效的章节地址")
        val (providerId, novelId) = NoveliaBookMirror.parseWebBookUrl(book.bookUrl)
            ?: throw NoStackTraceException("无效的 Novelia Web 书籍地址")
        val tracks = contentRepository.getWebChapterTracks(providerId, novelId, chapterId)
        BookHelp.saveNoveliaTracks(book, bookChapter, tracks)
        val assembled = NoveliaChapterAssembler.assemble(tracks, book.getNoveliaWebReaderSettings())
        runCatching {
            shelfRepository.updateWebReadHistory(providerId, novelId, chapterId)
        }
        return assembled.text
    }

    /**
     * Re-assemble cached multi-track chapter for current book settings without network.
     * @return null if tracks cache missing.
     */
    fun reassembleCachedContent(book: Book, bookChapter: BookChapter): AssembledChapter? {
        val tracks = BookHelp.getNoveliaTracks(book, bookChapter) ?: return null
        val assembled = NoveliaChapterAssembler.assemble(tracks, book.getNoveliaWebReaderSettings())
        BookHelp.saveText(book, bookChapter, assembled.text)
        return assembled
    }

    /**
     * Force re-download chapter tracks from Novelia API and assemble with current settings.
     * Use when cache lacks usable translation for the requested display mode.
     */
    suspend fun refreshWebChapter(book: Book, bookChapter: BookChapter): AssembledChapter {
        val chapterId = bookChapter.url.removePrefix(CHAPTER_PREFIX).takeIf {
            bookChapter.url.startsWith(CHAPTER_PREFIX) && it.isNotBlank()
        } ?: throw NoStackTraceException("无效的章节地址")
        val (providerId, novelId) = NoveliaBookMirror.parseWebBookUrl(book.bookUrl)
            ?: throw NoStackTraceException("无效的 Novelia Web 书籍地址")
        val tracks = contentRepository.getWebChapterTracks(providerId, novelId, chapterId)
        BookHelp.saveNoveliaTracks(book, bookChapter, tracks)
        val assembled = NoveliaChapterAssembler.assemble(tracks, book.getNoveliaWebReaderSettings())
        BookHelp.saveText(book, bookChapter, assembled.text)
        return assembled
    }

    private suspend fun applyChapterListMeta(book: Book, list: List<BookChapter>) {
        if (list.isEmpty()) {
            throw NoStackTraceException("目录为空")
        }
        val replaceRules = ContentProcessor.get(book).getTitleReplaceRules()
        val language = book.getNoveliaWebReaderSettings().language
        fun chapterTitle(chapter: BookChapter): String {
            return NoveliaChapterTitles.layout(
                jp = NoveliaChapterTitles.rawJp(chapter),
                zh = NoveliaChapterTitles.rawZh(chapter),
                language = language,
            ).first.ifBlank {
                chapter.getDisplayTitle(replaceRules, book.getUseReplaceRule())
            }
        }
        book.durChapterTitle = chapterTitle(list.getOrElse(book.durChapterIndex) { list.last() })
        if (book.totalChapterNum < list.size) {
            book.lastCheckCount = list.size - book.totalChapterNum
            book.latestChapterTime = System.currentTimeMillis()
        }
        book.lastCheckTime = System.currentTimeMillis()
        book.totalChapterNum = list.size
        book.latestChapterTitle =
            chapterTitle(list.getOrElse(book.simulatedTotalChapterNum() - 1) { list.last() })
        coroutineContext.ensureActive()
    }
}
