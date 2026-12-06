package io.novelia.app.data.repository

import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.novelia.NOVELIA_SECONDARY_MARK
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.NoveliaWebReaderSettings
import io.novelia.app.exception.RegexTimeoutException
import io.novelia.app.feature.reader.core.source.ReaderChapterSourceParser
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.ContentProcessor
import io.novelia.app.help.book.isLocal
import io.novelia.app.help.config.AppConfig
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.model.ReadBook
import io.novelia.app.ui.book.searchContent.SearchResult
import io.novelia.app.utils.RegexDeadlineSequence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class SearchContentRepository(
    private val titleModeProvider: () -> Int = { 0 },
    private val paragraphIndentProvider: () -> String = { ReadBookConfig.paragraphIndent },
) {

    private var lastSearchResults: List<SearchResult>? = null
    private var lastQueryKey: SearchKey? = null
    private var lastSearchSession: SearchSession? = null
    private val sessionLock = Any()
    private var searchGeneration = 0L

    data class SearchSession(
        val bookUrl: String,
        val query: String,
        val replaceEnabled: Boolean,
        val regexReplace: Boolean,
        val results: List<SearchResult>,
    )

    fun getLastSession(bookUrl: String): SearchSession? = synchronized(sessionLock) {
        lastSearchSession?.takeIf { it.bookUrl == bookUrl }
    }

    fun beginSearch(
        book: Book?,
        query: String,
        replaceEnabled: Boolean,
        regexReplace: Boolean,
    ) = synchronized(sessionLock) {
        searchGeneration++
        if (book != null) {
            cacheResults(book, query, replaceEnabled, regexReplace, emptyList())
        }
    }

    fun invalidateSearch() = synchronized(sessionLock) {
        searchGeneration++
    }

    fun clearSession(bookUrl: String) = synchronized(sessionLock) {
        searchGeneration++
        if (lastSearchSession?.bookUrl == bookUrl) {
            lastSearchResults = null
            lastQueryKey = null
            lastSearchSession = null
        }
    }

    fun getCache(
        book: Book?,
        query: String,
        replaceEnabled: Boolean,
        regexReplace: Boolean
    ): List<SearchResult>? = synchronized(sessionLock) {
        val key = book?.let { searchKey(it, query, replaceEnabled, regexReplace) }
        if (key != null && lastQueryKey == key) lastSearchResults else null
    }

    fun search(book: Book, query: String, replaceEnabled: Boolean, regexReplace: Boolean): Flow<List<SearchResult>> {
        // Capture at request creation: a cold flow collected after invalidation stays obsolete.
        val generation = synchronized(sessionLock) { searchGeneration }
        val key = searchKey(book, query, replaceEnabled, regexReplace)
        return searchFlow(book, query, replaceEnabled, regexReplace, generation, key)
    }

    private fun searchFlow(
        book: Book,
        query: String,
        replaceEnabled: Boolean,
        regexReplace: Boolean,
        generation: Long,
        key: SearchKey,
    ): Flow<List<SearchResult>> = flow {
        val chapters = appDb.bookChapterDao.getChapterList(book.bookUrl)
        val totalChapters = chapters.size
        val contentProcessor = ContentProcessor.get(book.name, book.origin)
        val cacheChapterNames = BookHelp.getChapterFiles(book).toHashSet()

        val allResults = mutableListOf<SearchResult>()
        fun publishCache() = synchronized(sessionLock) {
            if (generation == searchGeneration &&
                key == searchKey(book, query, replaceEnabled, regexReplace)
            ) {
                cacheResults(book, query, replaceEnabled, regexReplace, allResults, key)
            }
        }

        for (bookChapter in chapters) {

            currentCoroutineContext().ensureActive()

            if (book.isLocal || cacheChapterNames.contains(bookChapter.getFileName())) {
                val chapterResults = searchChapter(
                    query,
                    book,
                    bookChapter,
                    contentProcessor,
                    replaceEnabled,
                    regexReplace
                ).map {
                    if (totalChapters > 0) {
                        it.copy(progressPercent = (bookChapter.index + 1).toFloat() / totalChapters * 100f)
                    } else {
                        it
                    }
                }

                if (chapterResults.isNotEmpty()) {
                    allResults.addAll(chapterResults)
                    currentCoroutineContext().ensureActive()
                    publishCache()
                    emit(ArrayList(allResults))
                }
            }
        }
        currentCoroutineContext().ensureActive()
        publishCache()
        emit(ArrayList(allResults))
    }.flowOn(Dispatchers.Default)

    private fun cacheResults(
        book: Book,
        query: String,
        replaceEnabled: Boolean,
        regexReplace: Boolean,
        results: List<SearchResult>,
        key: SearchKey = searchKey(book, query, replaceEnabled, regexReplace),
    ) {
        val cachedResults = ArrayList(results)
        lastSearchResults = cachedResults
        lastQueryKey = key
        lastSearchSession = SearchSession(
            bookUrl = book.bookUrl,
            query = query,
            replaceEnabled = replaceEnabled,
            regexReplace = regexReplace,
            results = cachedResults,
        )
    }

    private fun searchKey(
        book: Book,
        query: String,
        replaceEnabled: Boolean,
        regexReplace: Boolean
    ) = SearchKey(
        bookUrl = book.bookUrl,
        query = query,
        replaceEnabled = replaceEnabled,
        regexReplace = regexReplace,
        titleMode = titleModeProvider(),
        chineseConverterType = AppConfig.chineseConverterType,
        useReplaceRule = book.getUseReplaceRule(),
        adaptSpecialStyle = AppConfig.adaptSpecialStyle,
        showImageLink = AppConfig.showImageLink,
        paragraphIndent = paragraphIndentProvider(),
        reSegment = book.getReSegment(),
        webReaderSettings = if (book.origin == NoveliaBookMirror.ORIGIN_WEB) {
            book.getNoveliaWebReaderSettings()
        } else null,
    )

    private data class SearchKey(
        val bookUrl: String,
        val query: String,
        val replaceEnabled: Boolean,
        val regexReplace: Boolean,
        val titleMode: Int,
        val chineseConverterType: Int,
        val useReplaceRule: Boolean,
        val adaptSpecialStyle: Boolean,
        val showImageLink: Boolean,
        val paragraphIndent: String,
        val reSegment: Boolean,
        val webReaderSettings: NoveliaWebReaderSettings?,
    )

    /**
     * 旧搜索会话结果重定位（灾区 C5）：按出现序号重跑目标章搜索，取回引擎空间
     * 结果及坐标（queryIndexInEngine）。出现序号失效（章节内容更新）时回落到章内位置
     * 最近的命中；仍无命中返回 null。
     */
    suspend fun relocateInEngine(
        book: Book,
        chapterIndex: Int,
        occurrence: Int,
        fallbackChapterPos: Int,
        query: String,
        replaceEnabled: Boolean,
        regexReplace: Boolean,
    ): SearchResult? = withContext(Dispatchers.Default) {
        val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, chapterIndex)
            ?: return@withContext null
        val processor = ContentProcessor.get(book.name, book.origin)
        val fresh = try {
            searchChapter(
                query = query,
                book = book,
                chapter = chapter,
                contentProcessor = processor,
                replaceEnabled = replaceEnabled,
                regexReplace = regexReplace,
                regexTimeoutMillis = 500L,
            )
        } catch (_: RegexTimeoutException) {
            return@withContext null
        }
        if (fresh.isEmpty()) return@withContext null
        fresh.getOrNull(occurrence)
            ?: fresh.minByOrNull {
                kotlin.math.abs(it.queryIndexInChapter - fallbackChapterPos)
            }
    }

    private suspend fun searchChapter(
        query: String,
        book: Book,
        chapter: BookChapter,
        contentProcessor: ContentProcessor,
        replaceEnabled: Boolean,
        regexReplace: Boolean,
        regexTimeoutMillis: Long = 3_000L,
    ): List<SearchResult> {
        val searchResultsWithinChapter: MutableList<SearchResult> = mutableListOf()
        val chapterContent = BookHelp.getContent(book, chapter) ?: return searchResultsWithinChapter

        val bodyContent = contentProcessor.getContent(
            book,
            chapter,
            chapterContent,
            includeTitle = false,
            useReplace = replaceEnabled
        )
        val includeTitle = ReadBookConfig.titleMode != 2 ||
                chapter.isVolume ||
                bodyContent.textList.isEmpty()
        // Use the reader's bilingual/title purification policy without mutating the DAO entity.
        val displayTitle = ReadBook.noveliaDisplayTitle(book, chapter, contentProcessor)
            .replace(NOVELIA_SECONDARY_MARK, "")
        // Search the same semantic body used by Canvas, including image/HTML/page-break units.
        val source = ReaderChapterSourceParser.parse(
            chapterIndex = chapter.index,
            title = displayTitle,
            paragraphs = bodyContent.textList,
            includeTitle = false,
            adaptSpecialStyle = AppConfig.adaptSpecialStyle,
        )
        val titlePrefix = if (includeTitle) "$displayTitle\n" else ""
        val mContent = titlePrefix + source.semanticContent.removeSuffix("\n")

        val matches = searchPosition(mContent, query, regexReplace, regexTimeoutMillis)

        matches.forEachIndexed { index, match ->
            val construct = getResultAndQueryIndex(mContent, match.position, match.length)
            val result = SearchResult(
                bookUrl = book.bookUrl,
                resultCountWithinChapter = index,
                resultText = construct.second,
                chapterTitle = displayTitle,
                query = query,
                chapterIndex = chapter.index,
                queryIndexInResult = construct.first,
                queryIndexInChapter = match.position,
                queryIndexInEngine = (match.position - titlePrefix.length).coerceAtLeast(0),
                isTitleMatch = match.position < titlePrefix.length,
                matchLength = match.length,
                isRegex = regexReplace
            )
            searchResultsWithinChapter.add(result)
        }
        return searchResultsWithinChapter
    }

    private suspend fun searchPosition(
        content: String,
        pattern: String,
        regexReplace: Boolean,
        regexTimeoutMillis: Long,
    ): List<SearchMatch> {
        val positions: MutableList<SearchMatch> = mutableListOf()
        if (pattern.isEmpty()) return positions
        val context = currentCoroutineContext()
        if (regexReplace) { // 正则表达式搜索
            val regex = runCatching { Regex(pattern) }.getOrNull() ?: return positions
            val guarded = RegexDeadlineSequence(content, regexTimeoutMillis) { context.ensureActive() }
            var match = regex.find(guarded)
            while (match != null) {
                val length = match.range.last + 1 - match.range.first
                if (length > 0) positions.add(SearchMatch(match.range.first, length))
                match = match.next()
            }
        } else {
            var index = content.indexOf(pattern)
            while (index >= 0) {
                context.ensureActive()
                positions.add(SearchMatch(index, pattern.length))
                index = content.indexOf(pattern, index + pattern.length)
            }
        }
        return positions
    }

    private fun getResultAndQueryIndex(
        content: String,
        queryIndexInContent: Int,
        matchLength: Int
    ): Pair<Int, String> {
        val length = 12
        var po1 = (queryIndexInContent - length).coerceAtLeast(0)
        var po2 = (queryIndexInContent + matchLength + length).coerceAtMost(content.length)
        if (po1 in 1 until content.length && content[po1].isLowSurrogate()) po1--
        if (po2 in 1 until content.length && content[po2 - 1].isHighSurrogate()) po2++
        val queryIndexInResult = queryIndexInContent - po1
        val newText = content.substring(po1, po2)
        return queryIndexInResult to newText
    }

    private data class SearchMatch(
        val position: Int,
        val length: Int,
    )

}

