package io.novelia.app.data.repository

import io.novelia.app.constant.AppLog
import io.novelia.app.data.dao.BookChapterDao
import io.novelia.app.data.dao.BookDao
import io.novelia.app.data.entities.Book
import io.novelia.app.domain.gateway.BookCacheMaintenanceGateway
import io.novelia.app.domain.gateway.PrivateAccessGateway
import io.novelia.app.domain.model.CacheMaintenanceRules
import io.novelia.app.domain.model.DeletedChapterCache
import io.novelia.app.domain.model.OrphanedChapterGroup
import io.novelia.app.domain.model.OrphanRecoveryItem
import io.novelia.app.domain.model.OrphanRecoveryPreview
import io.novelia.app.domain.model.RecoveredChapterCache
import io.novelia.app.domain.model.RecountOutcome
import io.novelia.app.domain.model.WordCountRecountTarget
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.isLocal
import io.novelia.app.help.book.isOnLineTxt
import io.novelia.app.model.CacheBook
import io.novelia.app.model.ReadBook
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.HtmlFormatter
import io.novelia.app.utils.StringUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

class BookCacheMaintenanceRepository(
    private val bookDao: BookDao,
    private val bookChapterDao: BookChapterDao,
    private val privateAccess: PrivateAccessGateway? = null,
) : BookCacheMaintenanceGateway {

    override suspend fun scanOrphanedChapters(
        onProgress: (scanned: Int, total: Int) -> Unit,
    ): List<OrphanedChapterGroup> = withContext(Dispatchers.IO) {
        val books = bookDao.all.filterNot { it.isLocal }
        val busyUrls = busyBookUrls()
        val groups = mutableListOf<OrphanedChapterGroup>()
        books.forEachIndexed { index, book ->
            coroutineContext.ensureActive()
            onProgress(index + 1, books.size)
            if (book.bookUrl in busyUrls) return@forEachIndexed
            val orphans = collectOrphanEntries(book) ?: return@forEachIndexed
            if (orphans.isEmpty()) return@forEachIndexed
            groups += OrphanedChapterGroup(
                bookUrl = book.bookUrl,
                bookName = book.name,
                entryNames = orphans.map { it.name },
                bytes = orphans.sumOf(::lengthOf),
                containsImages = orphans.any { File(it, CacheMaintenanceRules.BookImageFolderName).exists() },
            )
        }
        groups
    }

    override suspend fun deleteOrphanedChapters(
        bookUrl: String,
        entryNames: Set<String>,
    ): DeletedChapterCache = withContext(Dispatchers.IO) {
        val book = bookDao.getBook(bookUrl) ?: return@withContext DeletedChapterCache(0, 0L)
        if (book.bookUrl in busyBookUrls()) {
            return@withContext DeletedChapterCache(0, 0L, skippedBooks = 1)
        }
        val currentOrphans = collectOrphanEntries(book)
            ?: return@withContext DeletedChapterCache(0, 0L, skippedBooks = 1)
        val safeNames = entryNames.intersect(currentOrphans.mapTo(hashSetOf()) { it.name })
        if (safeNames.isEmpty()) return@withContext DeletedChapterCache(0, 0L)

        val bookDir = bookDir(book)
        var deleted = 0
        var freed = 0L
        safeNames.forEach { name ->
            coroutineContext.ensureActive()
            val entry = File(bookDir, name)
            if (!entry.exists()) return@forEach
            val size = lengthOf(entry)
            if (FileUtils.delete(entry, true)) {
                deleted++
                freed += size
            }
        }
        DeletedChapterCache(deleted, freed)
    }

    override suspend fun previewOrphanRecovery(
        bookUrl: String,
        entryNames: Set<String>,
    ): OrphanRecoveryPreview = withContext(Dispatchers.IO) {
        val book = bookDao.getBook(bookUrl)
            ?: return@withContext OrphanRecoveryPreview(bookUrl, "", emptyList())
        val facts = bookDao.privateFacts(bookUrl)
        if (facts.isPrivate && !(privateAccess?.isGrantedNow(bookUrl, facts.groupMask) ?: false)) {
            return@withContext OrphanRecoveryPreview(bookUrl, book.name, emptyList(), privateLocked = true)
        }
        val chapters = bookChapterDao.getChapterList(bookUrl)
        val items = entryNames.sorted().mapNotNull { entryName ->
            coroutineContext.ensureActive()
            val source = File(bookDir(book), entryName)
            if (!source.exists()) return@mapNotNull null
            val chapter = recoveryChapterForEntry(chapters, entryName)
            val target = chapter?.let { recoveryTarget(book, it, entryName) }
            val conflict = target?.exists() == true || chapter == null
            val identical = conflict && target?.isFile == true &&
                source.isFile && source.readText() == target.readText()
            OrphanRecoveryItem(
                entryName = entryName,
                chapterIndex = chapter?.index,
                chapterTitle = chapter?.title,
                conflict = conflict,
                identical = identical,
                sourcePreview = source.takeIf { it.isFile && it.name.endsWith(".nb") }
                    ?.readText()
                    ?.take(140),
            )
        }
        OrphanRecoveryPreview(bookUrl, book.name, items)
    }

    override suspend fun recoverOrphanedChapters(
        bookUrl: String,
        entryNames: Set<String>,
    ): RecoveredChapterCache = withContext(Dispatchers.IO) {
        val book = bookDao.getBook(bookUrl)
            ?: return@withContext RecoveredChapterCache(0, entryNames.size, 0)
        if (book.bookUrl in busyBookUrls()) {
            return@withContext RecoveredChapterCache(0, entryNames.size, 0)
        }
        val facts = bookDao.privateFacts(bookUrl)
        if (facts.isPrivate && !(privateAccess?.isGrantedNow(bookUrl, facts.groupMask) ?: false)) {
            return@withContext RecoveredChapterCache(0, entryNames.size, 0)
        }
        val chapters = bookChapterDao.getChapterList(bookUrl)
        var restored = 0
        var skipped = 0
        var failed = 0
        entryNames.forEach { entryName ->
            coroutineContext.ensureActive()
            val source = File(bookDir(book), entryName)
            if (!source.exists()) {
                failed++
                return@forEach
            }
            val chapter = recoveryChapterForEntry(chapters, entryName)
            val target = chapter?.let { recoveryTarget(book, it, entryName) }
            if (target == null || target.exists()) {
                skipped++
                return@forEach
            }
            val copied = runCatching {
                target.parentFile?.mkdirs()
                if (source.isDirectory) {
                    source.copyRecursively(target, overwrite = false)
                } else {
                    source.copyTo(target, overwrite = false)
                }
                target.exists()
            }.getOrDefault(false)
            if (copied) {
                FileUtils.delete(source, true)
                restored++
            } else {
                failed++
            }
        }
        RecoveredChapterCache(restored, skipped, failed)
    }

    private fun recoveryChapterForEntry(
        chapters: List<io.novelia.app.data.entities.BookChapter>,
        entryName: String,
    ): io.novelia.app.data.entities.BookChapter? {
        val subject = CacheMaintenanceRules.subjectOfCachedEntry(entryName)
        val index = subject.substringBefore('-').toIntOrNull() ?: return null
        return chapters.firstOrNull { !it.isVolume && it.index == index }
    }

    private fun recoveryTarget(
        book: Book,
        chapter: io.novelia.app.data.entities.BookChapter,
        entryName: String,
    ): File {
        val name = when {
            entryName.endsWith(CacheMaintenanceRules.NoveliaTracksSuffix) ->
                chapter.getFileName("novelia.tracks.json")
            entryName.endsWith(CacheMaintenanceRules.ChapterContentSuffix) -> chapter.getFileName()
            else -> chapter.getFileName().removeSuffix(".${CacheMaintenanceRules.ChapterContentSuffix}")
        }
        return File(bookDir(book), name)
    }
    override suspend fun scanRecountTargets(
        onProgress: (scanned: Int, total: Int) -> Unit,
    ): List<WordCountRecountTarget> = withContext(Dispatchers.IO) {
        val books = bookDao.all.filter { it.isOnLineTxt && it.wordCount.isNullOrBlank() }
        val targets = mutableListOf<WordCountRecountTarget>()
        books.forEachIndexed { index, book ->
            coroutineContext.ensureActive()
            onProgress(index + 1, books.size)
            val stats = surveyWordCounts(book)
            if (stats.recountable > 0) {
                targets += WordCountRecountTarget(
                    bookUrl = book.bookUrl,
                    bookName = book.name,
                    recountableChapters = stats.recountable,
                    unsolvedChapters = stats.unsolved,
                )
            }
        }
        targets
    }

    override suspend fun recountWordCounts(
        bookUrls: Set<String>,
        onProgress: (scanned: Int, total: Int) -> Unit,
    ): RecountOutcome = withContext(Dispatchers.IO) {
        var updatedChapters = 0
        var updatedBooks = 0
        var skippedChapters = 0
        bookUrls.forEachIndexed { index, bookUrl ->
            coroutineContext.ensureActive()
            onProgress(index + 1, bookUrls.size)
            val book = bookDao.getBook(bookUrl) ?: return@forEachIndexed
            if (!book.isOnLineTxt) return@forEachIndexed
            val result = recountBook(book)
            updatedChapters += result.recounted
            updatedBooks += if (result.bookUpdated) 1 else 0
            skippedChapters += result.unsolved
        }
        RecountOutcome(updatedChapters, updatedBooks, skippedChapters)
    }

    /** Only write the total when every non-volume chapter has a trustworthy count. */
    private suspend fun recountBook(book: Book): RecountResult {
        val chapters = bookChapterDao.getChapterList(book.bookUrl).filterNot { it.isVolume }
        val resolved = HashMap<String, Int>(chapters.size)
        var recounted = 0
        var unsolved = 0
        for (chapter in chapters) {
            coroutineContext.ensureActive()
            val stored = CacheMaintenanceRules.parseStoredWordCount(chapter.wordCount)
            if (stored != null && stored > 0) {
                resolved[chapter.url] = stored
                continue
            }
            val length = HtmlFormatter.countReadableTextLength(BookHelp.getContent(book, chapter))
            if (length <= 0) {
                unsolved++
                continue
            }
            bookChapterDao.upWordCount(
                book.bookUrl,
                chapter.url,
                StringUtils.wordCountFormat(length),
            )
            resolved[chapter.url] = length
            recounted++
        }
        val bookUpdated = recounted > 0 && unsolved == 0
        if (bookUpdated) {
            coroutineContext.ensureActive()
            val total = CacheMaintenanceRules.sumWordCounts(resolved.values)
            bookDao.upWordCount(book.bookUrl, StringUtils.wordCountFormat(total))
        }
        return RecountResult(recounted, unsolved, bookUpdated)
    }

    private suspend fun surveyWordCounts(book: Book): RecountStats {
        val chapters = bookChapterDao.getChapterList(book.bookUrl).filterNot { it.isVolume }
        var recountable = 0
        var unsolved = 0
        for (chapter in chapters) {
            coroutineContext.ensureActive()
            val stored = CacheMaintenanceRules.parseStoredWordCount(chapter.wordCount)
            if (stored != null && stored > 0) continue
            if (BookHelp.hasContent(book, chapter)) recountable++ else unsolved++
        }
        return RecountStats(recountable, unsolved)
    }

    private fun collectOrphanEntries(book: Book): List<File>? {
        val legalSubjects = try {
            bookChapterDao.getChapterList(book.bookUrl)
                .mapTo(hashSetOf()) {
                    CacheMaintenanceRules.cacheSubjectOfChapterFileName(it.getFileName())
                }
        } catch (error: Exception) {
            AppLog.put("扫描孤立章节缓存失败，跳过该书: ${book.name}", error)
            return null
        }
        val entries = bookDir(book).listFiles() ?: return null
        val candidates = entries.filter { entry ->
            entry.isDirectory ||
                    entry.name.endsWith(CacheMaintenanceRules.ChapterContentSuffix) ||
                    entry.name.endsWith(CacheMaintenanceRules.NoveliaTracksSuffix)
        }
        val orphanNames = CacheMaintenanceRules.findOrphanSubjects(
            cachedEntryNames = candidates.map { it.name },
            legalSubjects = legalSubjects,
        )
        if (orphanNames.isEmpty()) return emptyList()
        val byName = entries.associateBy { it.name }
        return orphanNames.mapNotNull(byName::get)
    }

    private fun busyBookUrls(): Set<String> {
        val urls = CacheBook.downloadStateFlow.value.books.values
            .filter {
                it.waitingCount > 0 ||
                        it.runningIndices.isNotEmpty() ||
                        it.pausedIndices.isNotEmpty() ||
                        it.failedIndices.isNotEmpty()
            }
            .mapTo(mutableSetOf()) { it.bookUrl }
        ReadBook.book?.bookUrl?.let(urls::add)
        return urls
    }

    private fun bookDir(book: Book): File = File(BookHelp.cachePath, book.getFolderName())

    private fun lengthOf(entry: File): Long =
        if (entry.isFile) entry.length()
        else entry.listFiles()?.sumOf(::lengthOf) ?: 0L

    private data class RecountResult(
        val recounted: Int,
        val unsolved: Int,
        val bookUpdated: Boolean,
    )

    private data class RecountStats(
        val recountable: Int,
        val unsolved: Int,
    )
}
