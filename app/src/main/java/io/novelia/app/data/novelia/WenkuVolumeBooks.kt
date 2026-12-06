package io.novelia.app.data.novelia

import androidx.core.net.toUri
import io.novelia.app.constant.BookType
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.domain.novelia.NoveliaContentRepository
import io.novelia.app.exception.NoStackTraceException
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.addType
import io.novelia.app.model.localBook.EpubFile
import io.novelia.app.model.localBook.LocalBook
import org.koin.core.context.GlobalContext
import java.io.File

/**
 * 文库「按卷独立阅读」：每卷是 notShelf 本地 EPUB Book（App 私有缓存仓）。
 * 父书只负责收藏/详情/显示设置；卷 Book 负责 TOC/正文/进度。
 *
 * 卷文件仅来自云端下发/组装；显示变体：日文 = files-wenku 原文件；
 * 中/中日/日中 = 服务端 file 组装后覆盖同一路径。
 */
object WenkuVolumeBooks {

    data class VolumeRef(
        val index: Int,
        val filename: String,
        val title: String,
        val asin: String? = null,
        val cover: String? = null,
    )

    data class ReapplyResult(
        val fellBackToJp: Boolean,
        val fileChanged: Boolean,
    )

    private val contentRepository: NoveliaContentRepository
        get() = GlobalContext.get().get()

    fun isVolumeBook(book: Book): Boolean =
        book.origin == NoveliaBookMirror.ORIGIN_WENKU_VOLUME

    fun parentOf(volume: Book): Book? {
        if (!isVolumeBook(volume)) return null
        val parentUrl = volume.getVariable(NoveliaBookMirror.VAR_PARENT_BOOK_URL)
            .takeIf { it.isNotBlank() } ?: return null
        return appDb.bookDao.getBook(parentUrl)
    }

    /** 卷书读父书设置；父书/其它书读自身。 */
    fun readerSettingsOf(book: Book): NoveliaWebReaderSettings {
        val target = when {
            isVolumeBook(book) -> parentOf(book) ?: book
            book.origin == NoveliaBookMirror.ORIGIN_WENKU -> book
            else -> book
        }
        return target.getNoveliaWebReaderSettings()
    }

    fun saveReaderSettings(volume: Book, settings: NoveliaWebReaderSettings) {
        val parent = parentOf(volume)
            ?: throw NoStackTraceException("文库卷缺少父书，无法保存显示设置")
        saveParentReaderSettings(parent, settings)
    }

    fun saveParentReaderSettings(parent: Book, settings: NoveliaWebReaderSettings) {
        if (parent.origin != NoveliaBookMirror.ORIGIN_WENKU) {
            throw NoStackTraceException("仅文库父书可保存阅读版本")
        }
        parent.setNoveliaWebReaderSettings(settings)
        parent.save()
    }

    /**
     * 是否需要从云端 ensure 卷 EPUB。
     * 旧挂载 URI 残留一律视为未就绪，强制走云端缓存目录。
     */
    fun needsCloudEpubEnsure(
        epubExists: Boolean,
        epubLength: Long,
        currentFingerprint: String,
        desiredFingerprint: String,
        legacyLocalSourceUri: String? = null,
    ): Boolean {
        if (!legacyLocalSourceUri.isNullOrBlank()) return true
        return !epubExists || epubLength <= 0L || currentFingerprint != desiredFingerprint
    }

    fun fingerprintOf(settings: NoveliaWebReaderSettings): String {
        return when (settings.language) {
            NoveliaWebLanguageMode.Jp -> "jp"
            else -> buildString {
                append(settings.language.wire)
                append('|')
                append(settings.translationMode.wire)
                append('|')
                append(NoveliaWebEngine.encodeOrder(settings.effectiveEngines))
            }
        }
    }

    /** 当前卷在 volumeJp 上有进度的引擎（卷级）。 */
    fun availableEnginesOf(parent: Book, volume: VolumeRef): List<NoveliaWebEngine> {
        val stored = WenkuVolumeStorage.decode(
            parent.getVariable(NoveliaBookMirror.VAR_WENKU_VOLUMES),
        )
        val item = stored.firstOrNull { it.filename == volume.filename }
            ?: stored.getOrNull(volume.index)
            ?: return emptyList()
        return NoveliaWebEngine.defaultOrder.filter { engine ->
            when (engine) {
                NoveliaWebEngine.Sakura -> item.sakura > 0
                NoveliaWebEngine.Gpt -> item.gpt > 0
                NoveliaWebEngine.Youdao -> item.youdao > 0
                NoveliaWebEngine.Baidu -> item.baidu > 0
            }
        }
    }

    fun availableEnginesOf(volumeBook: Book): List<NoveliaWebEngine> {
        val parent = parentOf(volumeBook) ?: return emptyList()
        val filename = volumeBook.getVariable(NoveliaBookMirror.VAR_VOLUME_FILENAME)
        val index = volumeBook.getVariable(NoveliaBookMirror.VAR_VOLUME_INDEX).toIntOrNull() ?: 0
        val ref = volumesOf(parent).firstOrNull { it.filename == filename }
            ?: volumesOf(parent).firstOrNull { it.index == index }
            ?: return emptyList()
        return availableEnginesOf(parent, ref)
    }

    /** 详情页：全书任意卷有进度的引擎并集。 */
    fun availableEnginesAcrossVolumes(parent: Book): List<NoveliaWebEngine> {
        val stored = WenkuVolumeStorage.decode(
            parent.getVariable(NoveliaBookMirror.VAR_WENKU_VOLUMES),
        )
        if (stored.isEmpty()) return emptyList()
        return NoveliaWebEngine.defaultOrder.filter { engine ->
            stored.any { item ->
                when (engine) {
                    NoveliaWebEngine.Sakura -> item.sakura > 0
                    NoveliaWebEngine.Gpt -> item.gpt > 0
                    NoveliaWebEngine.Youdao -> item.youdao > 0
                    NoveliaWebEngine.Baidu -> item.baidu > 0
                }
            }
        }
    }

    /**
     * 云端 EPUB 是否已按**当前父书阅读版本**就绪（缓存存在 + fingerprint 匹配）。
     * 改版本后旧文件不算已缓存；旧挂载 URI 残留不算就绪。
     */
    fun isEpubReadyForCurrentSettings(parent: Book, filename: String): Boolean {
        val novelId = NoveliaBookMirror.parseWenkuBookUrl(parent.bookUrl) ?: return false
        if (filename.isBlank()) return false
        val book = appDb.bookDao.getBook(volumeBookUrl(novelId, filename)) ?: return false
        if (!isVolumeBook(book)) return false
        val desired = fingerprintOf(readerSettingsOf(parent))
        val actual = book.getVariable(NoveliaBookMirror.VAR_VOLUME_FILE_FINGERPRINT)
        if (actual != desired) return false
        if (book.getVariable(NoveliaBookMirror.VAR_LOCAL_SOURCE_URI).isNotBlank()) return false
        return isEpubCached(novelId, filename)
    }

    /**
     * 阅读历史按父书 name/author 聚合，避免「书名 · 卷标题」拆成多条。
     */
    fun readRecordIdentity(book: Book): Pair<String, String> {
        val owner = readRecordBook(book)
        return owner.name.ifBlank { book.name } to owner.author.ifBlank { book.author }
    }

    /** Stable reading-history identity; volumes resolve to their parent book first. */
    fun readRecordKey(book: Book): String {
        val owner = readRecordBook(book)
        val (name, author) = readRecordIdentity(book)
        return NoveliaBookMirror.readRecordKey(owner.origin, owner.bookUrl)
            ?: NoveliaBookMirror.legacyReadRecordKey(name, author)
    }

    /** 卷的记录与开关同属母书 URL，普通书仍按各自副本 URL 隔离。 */
    fun readRecordBook(book: Book): Book =
        if (isVolumeBook(book)) parentOf(book) ?: book else book

    fun epubFile(novelId: String, filename: String): File =
        BookHelp.getWenkuEpubFile(novelId, filename)

    /** 本地 EPUB 是否已就绪（存在且非空） */
    fun isEpubCached(novelId: String, filename: String): Boolean {
        if (novelId.isBlank() || filename.isBlank()) return false
        val file = epubFile(novelId, filename)
        return file.exists() && file.length() > 0L
    }

    fun volumeBookUrl(novelId: String, filename: String): String =
        epubFile(novelId, filename).toUri().toString()

    fun volumesOf(parent: Book): List<VolumeRef> {
        val stored = WenkuVolumeStorage.decode(
            parent.getVariable(NoveliaBookMirror.VAR_WENKU_VOLUMES),
        )
        return stored.mapIndexedNotNull { index, item ->
            val filename = item.filename?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
            VolumeRef(
                index = index,
                filename = filename,
                title = item.title.ifBlank { filename.removeSuffix(".epub") },
                asin = item.asin.takeIf { it.isNotBlank() },
                cover = item.cover,
            )
        }
    }

    fun resolveVolume(parent: Book, asin: String): VolumeRef? {
        val all = volumesOf(parent)
        all.firstOrNull { it.asin == asin }?.let { return it }
        val stored = WenkuVolumeStorage.decode(
            parent.getVariable(NoveliaBookMirror.VAR_WENKU_VOLUMES),
        )
        val idx = stored.indexOfFirst { it.asin == asin }
        if (idx < 0) return null
        return volumesOf(parent).firstOrNull { it.index == idx }
            ?: volumesOf(parent).getOrNull(idx)
    }

    fun lastOrFirstVolume(parent: Book): VolumeRef? {
        val all = volumesOf(parent)
        if (all.isEmpty()) return null
        val lastFilename = parent.getVariable(NoveliaBookMirror.VAR_LAST_VOLUME_FILENAME)
            .takeIf { it.isNotBlank() }
        if (lastFilename != null) {
            all.firstOrNull { it.filename == lastFilename }?.let { return it }
        }
        val lastIndex = parent.getVariable(NoveliaBookMirror.VAR_LAST_VOLUME_INDEX)
            .toIntOrNull()
        if (lastIndex != null) {
            all.firstOrNull { it.index == lastIndex }?.let { return it }
        }
        // 无 last 标记时：优先已打开过的卷（有本地进度），否则第一卷
        val novelId = NoveliaBookMirror.parseWenkuBookUrl(parent.bookUrl)
        val opened = if (novelId != null) {
            all.mapNotNull { ref ->
                val vol = appDb.bookDao.getBook(volumeBookUrl(novelId, ref.filename))
                    ?: return@mapNotNull null
                ref to vol.durChapterTime
            }.maxByOrNull { it.second }?.first
        } else {
            null
        }
        if (opened != null) return opened
        return all.first()
    }

    /**
     * 书架长按 / 阅读记录 / lastRead 等入口常传入文库**父书**。
     * 父书不可直读，解析为上次卷或第一卷的可阅读卷 Book；已是卷书则原样返回。
     */
    suspend fun resolveForReading(book: Book): Book {
        if (isVolumeBook(book)) return book
        if (book.origin != NoveliaBookMirror.ORIGIN_WENKU) return book
        val volume = lastOrFirstVolume(book)
            ?: throw NoStackTraceException("文库暂无分卷文件")
        return openOrCreate(book, volume)
    }

    fun nextVolume(parent: Book, current: Book): VolumeRef? {
        val all = volumesOf(parent)
        if (all.isEmpty()) return null
        val curIndex = current.getVariable(NoveliaBookMirror.VAR_VOLUME_INDEX).toIntOrNull()
            ?: all.indexOfFirst {
                it.filename == current.getVariable(NoveliaBookMirror.VAR_VOLUME_FILENAME)
            }.takeIf { it >= 0 }
            ?: return null
        return all.firstOrNull { it.index > curIndex }
            ?: all.getOrNull(all.indexOfFirst { it.index == curIndex } + 1)
    }

    /**
     * 已缓存的当前阅读版本直接打开；只有需要下载时才刷新分卷元数据。
     * 旧版可能把多卷指向同一文件，这种映射仍须先修正。
     */
    suspend fun openForReading(
        parent: Book,
        volume: VolumeRef?,
        refreshDetails: suspend () -> Unit,
    ): Book {
        fun resolve(): VolumeRef? = when {
            volume?.asin != null -> resolveVolume(parent, volume.asin)
            volume != null -> volumesOf(parent).firstOrNull { it.index == volume.index } ?: volume
            else -> lastOrFirstVolume(parent)
        }
        val cachedTarget = resolve()
        val cacheReady = cachedTarget != null &&
            volumesOf(parent).count { it.filename == cachedTarget.filename } == 1 &&
            isEpubReadyForCurrentSettings(parent, cachedTarget.filename)
        if (!cacheReady) refreshDetails()
        val target = resolve() ?: throw NoStackTraceException("文库暂无分卷文件")
        return openOrCreate(parent, target)
    }

    /**
     * 下载（若需要）并确保卷 Book + 章节目录就绪，返回可打开阅读的 Book。
     * 按父书显示设置选择原 JP 或服务端组装文件。
     */
    suspend fun openOrCreate(parent: Book, volume: VolumeRef): Book {
        val novelId = NoveliaBookMirror.parseWenkuBookUrl(parent.bookUrl)
            ?: throw NoStackTraceException("无效的文库书籍地址")
        val filename = volume.filename
        if (filename.isBlank()) {
            throw NoStackTraceException("该卷暂无 EPUB 文件")
        }
        val settings = readerSettingsOf(parent)
        val bookUrl = volumeBookUrl(novelId, filename)
        val existing = appDb.bookDao.getBook(bookUrl)
        val ensure = ensureActiveEpub(
            novelId = novelId,
            volume = volume,
            parent = parent,
            settings = settings,
            existingBook = existing?.takeIf { isVolumeBook(it) },
        )
        val epub = epubFile(novelId, filename)
        val volumeBook = if (existing != null && isVolumeBook(existing)) {
            syncVolumeIdentity(existing, parent, novelId, volume)
            existing
        } else {
            if (existing != null) {
                appDb.bookChapterDao.delByBook(bookUrl)
                appDb.bookDao.delete(existing)
            }
            createVolumeBook(parent, novelId, volume, bookUrl, epub)
        }
        volumeBook.putVariable(
            NoveliaBookMirror.VAR_VOLUME_FILE_FINGERPRINT,
            ensure.fingerprint,
        )
        // 清掉旧「挂载本地 epub」URI，阅读只认云端缓存路径
        volumeBook.putVariable(NoveliaBookMirror.VAR_LOCAL_SOURCE_URI, null)
        if (ensure.fileChanged || appDb.bookChapterDao.getChapterList(volumeBook.bookUrl).isEmpty()) {
            rebuildChapterList(volumeBook, keepIndex = volumeBook.durChapterIndex)
        } else {
            ensureChapterList(volumeBook)
            appDb.bookDao.update(volumeBook)
        }
        rememberLastVolume(parent, volumeBook, volume)
        return volumeBook
    }

    /**
     * 阅读中切换显示设置：写入父书 → 按需重下 EPUB → 重建目录，保持章节 index。
     */
    suspend fun reapplyReaderSettings(
        volume: Book,
        settings: NoveliaWebReaderSettings,
    ): ReapplyResult {
        if (!isVolumeBook(volume)) {
            throw NoStackTraceException("不是文库卷书")
        }
        saveReaderSettings(volume, settings)
        val parent = parentOf(volume)
            ?: throw NoStackTraceException("文库卷缺少父书")
        val novelId = volume.getVariable(NoveliaBookMirror.VAR_VOLUME_NOVEL_ID)
            .ifBlank { NoveliaBookMirror.parseWenkuBookUrl(parent.bookUrl).orEmpty() }
        if (novelId.isBlank()) throw NoStackTraceException("无效的文库 novelId")
        val filename = volume.getVariable(NoveliaBookMirror.VAR_VOLUME_FILENAME)
        if (filename.isBlank()) throw NoStackTraceException("该卷暂无 EPUB 文件")
        val index = volume.getVariable(NoveliaBookMirror.VAR_VOLUME_INDEX).toIntOrNull() ?: 0
        val ref = VolumeRef(
            index = index,
            filename = filename,
            title = volume.getVariable(NoveliaBookMirror.VAR_VOLUME_TITLE)
                .ifBlank { filename.removeSuffix(".epub") },
            asin = volume.getVariable(NoveliaBookMirror.VAR_VOLUME_ASIN).ifBlank { null },
            cover = volume.coverUrl,
        )
        val keepIndex = volume.durChapterIndex
        val ensure = ensureActiveEpub(
            novelId = novelId,
            volume = ref,
            parent = parent,
            settings = settings,
            existingBook = volume,
        )
        volume.putVariable(
            NoveliaBookMirror.VAR_VOLUME_FILE_FINGERPRINT,
            ensure.fingerprint,
        )
        volume.putVariable(NoveliaBookMirror.VAR_LOCAL_SOURCE_URI, null)
        if (ensure.fileChanged) {
            rebuildChapterList(volume, keepIndex = keepIndex)
        } else {
            appDb.bookDao.update(volume)
        }
        return ReapplyResult(
            fellBackToJp = ensure.fellBackToJp,
            fileChanged = ensure.fileChanged,
        )
    }

    private data class EnsureResult(
        val fingerprint: String,
        val fellBackToJp: Boolean,
        val fileChanged: Boolean,
    )

    private suspend fun ensureActiveEpub(
        novelId: String,
        volume: VolumeRef,
        parent: Book,
        settings: NoveliaWebReaderSettings,
        existingBook: Book?,
    ): EnsureResult {
        var effective = settings
        var fellBack = false
        val wantsZh = settings.language != NoveliaWebLanguageMode.Jp
        if (wantsZh &&
            !hasUsableTranslation(parent, volume, settings.effectiveEngines)
        ) {
            effective = settings.copy(language = NoveliaWebLanguageMode.Jp)
            fellBack = true
        }
        val fingerprint = fingerprintOf(effective)
        val epub = epubFile(novelId, volume.filename)
        val currentFp = existingBook
            ?.getVariable(NoveliaBookMirror.VAR_VOLUME_FILE_FINGERPRINT)
            .orEmpty()
        val legacyLocalUri = existingBook
            ?.getVariable(NoveliaBookMirror.VAR_LOCAL_SOURCE_URI)
            .orEmpty()
            .ifBlank { null }

        // 旧挂载标记一律丢弃；卷文件只走 App 私有云端缓存
        existingBook?.putVariable(NoveliaBookMirror.VAR_LOCAL_SOURCE_URI, null)

        if (!needsCloudEpubEnsure(
                epubExists = epub.exists(),
                epubLength = epub.length(),
                currentFingerprint = currentFp,
                desiredFingerprint = fingerprint,
                legacyLocalSourceUri = legacyLocalUri,
            )
        ) {
            return EnsureResult(fingerprint, fellBack, fileChanged = false)
        }
        // 释放同路径旧 PFD，否则覆盖后仍读旧 inode
        EpubFile.clear()
        epub.parentFile?.mkdirs()
        if (epub.exists()) {
            epub.delete()
        }
        runCatching {
            downloadVariant(novelId, volume.filename, epub, effective)
        }.onFailure {
            if (effective.language != NoveliaWebLanguageMode.Jp) {
                // 组装失败 → 回退日文原文件
                if (epub.exists()) epub.delete()
                contentRepository.downloadWenkuVolumeFile(novelId, volume.filename, epub)
                fellBack = true
                val jpFp = fingerprintOf(
                    effective.copy(language = NoveliaWebLanguageMode.Jp),
                )
                if (!epub.exists() || epub.length() == 0L) {
                    throw NoStackTraceException("EPUB 下载失败")
                }
                return EnsureResult(jpFp, fellBackToJp = true, fileChanged = true)
            }
            throw it
        }
        if (!epub.exists() || epub.length() == 0L) {
            throw NoStackTraceException("EPUB 下载失败")
        }
        return EnsureResult(
            fingerprint = if (fellBack) {
                fingerprintOf(effective.copy(language = NoveliaWebLanguageMode.Jp))
            } else {
                fingerprint
            },
            fellBackToJp = fellBack,
            fileChanged = true,
        )
    }

    private fun hasUsableTranslation(
        parent: Book,
        volume: VolumeRef,
        engines: List<NoveliaWebEngine>,
    ): Boolean {
        val available = availableEnginesOf(parent, volume).toSet()
        if (available.isEmpty()) return false
        return engines.any { it in available }
    }

    private suspend fun downloadVariant(
        novelId: String,
        volumeId: String,
        dest: File,
        settings: NoveliaWebReaderSettings,
    ) {
        when (settings.language) {
            NoveliaWebLanguageMode.Jp -> {
                contentRepository.downloadWenkuVolumeFile(novelId, volumeId, dest)
            }
            else -> {
                val engines = settings.effectiveEngines
                if (engines.isEmpty()) {
                    throw NoStackTraceException("未选择译源")
                }
                contentRepository.downloadWenkuAssembledFile(
                    novelId = novelId,
                    volumeId = volumeId,
                    mode = settings.language.wire,
                    translationsMode = settings.translationMode.wire,
                    translations = engines.map { it.wire },
                    destFile = dest,
                )
            }
        }
    }

    /** 已有卷 Book 时同步 asin/index/title，避免旧错误映射残留 */
    private fun syncVolumeIdentity(
        book: Book,
        parent: Book,
        novelId: String,
        volume: VolumeRef,
    ) {
        val displayName = "${parent.name} · ${volume.title}"
        var dirty = false
        if (book.name != displayName) {
            book.name = displayName
            dirty = true
        }
        fun putIfChanged(key: String, value: String?) {
            val next = value.orEmpty()
            if (book.getVariable(key) != next) {
                book.putVariable(key, value)
                dirty = true
            }
        }
        putIfChanged(NoveliaBookMirror.VAR_PARENT_BOOK_URL, parent.bookUrl)
        putIfChanged(NoveliaBookMirror.VAR_VOLUME_NOVEL_ID, novelId)
        putIfChanged(NoveliaBookMirror.VAR_VOLUME_FILENAME, volume.filename)
        putIfChanged(NoveliaBookMirror.VAR_VOLUME_INDEX, volume.index.toString())
        putIfChanged(NoveliaBookMirror.VAR_VOLUME_ASIN, volume.asin)
        putIfChanged(NoveliaBookMirror.VAR_VOLUME_TITLE, volume.title)
        if (dirty) {
            appDb.bookDao.update(book)
        }
    }

    fun findByNovelId(novelId: String): List<Book> {
        return appDb.bookDao.getBooksByOrigins(listOf(NoveliaBookMirror.ORIGIN_WENKU_VOLUME))
            .filter { it.getVariable(NoveliaBookMirror.VAR_VOLUME_NOVEL_ID) == novelId }
    }

    fun deleteByNovelId(novelId: String): Int {
        val volumes = findByNovelId(novelId)
        volumes.forEach { volume ->
            appDb.bookChapterDao.delByBook(volume.bookUrl)
            BookHelp.clearCache(volume)
            appDb.bookDao.delete(volume)
        }
        BookHelp.clearWenkuEpubCache(novelId)
        return volumes.size
    }

    /**
     * 删除单个分卷缓存，保留父书、收藏关系及其余分卷。
     * 返回被删除卷的 bookUrl，便于调用方清理对应的阅读态。
     */
    fun deleteVolume(parent: Book, volumeIndex: Int): String? {
        if (parent.origin != NoveliaBookMirror.ORIGIN_WENKU) return null
        val novelId = NoveliaBookMirror.parseWenkuBookUrl(parent.bookUrl) ?: return null
        val volume = volumesOf(parent).firstOrNull { it.index == volumeIndex } ?: return null
        val bookUrl = volumeBookUrl(novelId, volume.filename)
        appDb.bookDao.getBook(bookUrl)?.let { volumeBook ->
            appDb.bookChapterDao.delByBook(volumeBook.bookUrl)
            BookHelp.clearCache(volumeBook)
            appDb.bookDao.delete(volumeBook)
        }
        epubFile(novelId, volume.filename).delete()
        EpubFile.clear()
        return bookUrl
    }

    /** 把卷内进度镜像到父书，供书架卡片展示 */
    fun mirrorProgressToParent(volume: Book) {
        if (!isVolumeBook(volume)) return
        val parent = parentOf(volume) ?: return
        val volumeTitle = volume.getVariable(NoveliaBookMirror.VAR_VOLUME_TITLE)
            .ifBlank { volume.name.substringAfterLast(" · ").ifBlank { volume.name } }
        val chapterTitle = volume.durChapterTitle?.takeIf { it.isNotBlank() } ?: ""
        parent.durChapterTitle = listOf(volumeTitle, chapterTitle)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { volume.durChapterTitle }
        parent.durChapterTime = System.currentTimeMillis()
        parent.latestChapterTime = parent.durChapterTime
        parent.putVariable(
            NoveliaBookMirror.VAR_LAST_VOLUME_INDEX,
            volume.getVariable(NoveliaBookMirror.VAR_VOLUME_INDEX).ifBlank { null },
        )
        parent.putVariable(NoveliaBookMirror.VAR_LAST_VOLUME_BOOK_URL, volume.bookUrl)
        parent.putVariable(
            NoveliaBookMirror.VAR_LAST_VOLUME_FILENAME,
            volume.getVariable(NoveliaBookMirror.VAR_VOLUME_FILENAME).ifBlank { null },
        )
        appDb.bookDao.update(parent)
    }

    /** 后台朗读只写父书展示进度，避免整实体更新覆盖并发收藏/配置。 */
    fun mirrorReadAloudProgressToParent(volume: Book) {
        if (!isVolumeBook(volume)) return
        val parentUrl = volume.getVariable(NoveliaBookMirror.VAR_PARENT_BOOK_URL)
            .takeIf { it.isNotBlank() } ?: return
        val volumeTitle = volume.getVariable(NoveliaBookMirror.VAR_VOLUME_TITLE)
            .ifBlank { volume.name.substringAfterLast(" · ").ifBlank { volume.name } }
        val chapterTitle = volume.durChapterTitle?.takeIf { it.isNotBlank() }.orEmpty()
        val displayTitle = listOf(volumeTitle, chapterTitle)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { volume.durChapterTitle }
        appDb.bookDao.upWenkuParentProgress(
            bookUrl = parentUrl,
            title = displayTitle,
            updatedAt = volume.durChapterTime,
        )
    }

    /** 清掉父书上旧的 wenku-volume / wenku-chap 章节残留 */
    fun scrubLegacyParentChapters(parent: Book) {
        if (parent.origin != NoveliaBookMirror.ORIGIN_WENKU) return
        val chapters = appDb.bookChapterDao.getChapterList(parent.bookUrl)
        if (chapters.isEmpty()) return
        val legacy = chapters.any {
            it.url.startsWith("wenku-volume/") || it.url.startsWith("wenku-chap/")
        }
        if (legacy || chapters.isNotEmpty()) {
            appDb.bookChapterDao.delByBook(parent.bookUrl)
            val volumeCount = volumesOf(parent).size
            parent.totalChapterNum = volumeCount
            if (legacy) {
                parent.durChapterIndex = 0
                parent.durChapterPos = 0
            }
            appDb.bookDao.update(parent)
        }
    }

    private fun createVolumeBook(
        parent: Book,
        novelId: String,
        volume: VolumeRef,
        bookUrl: String,
        epub: File,
    ): Book {
        val originName = volume.filename.let { name ->
            if (name.endsWith(".epub", ignoreCase = true)) name else "$name.epub"
        }
        val book = Book(
            bookUrl = bookUrl,
            tocUrl = bookUrl,
            name = "${parent.name} · ${volume.title}",
            author = parent.author,
            origin = NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
            originName = originName,
            coverUrl = volume.cover ?: parent.coverUrl,
            customCoverUrl = parent.customCoverUrl,
            intro = parent.intro,
            type = BookType.text or BookType.local or BookType.notShelf,
            order = appDb.bookDao.minOrder - 1,
            latestChapterTime = epub.lastModified().takeIf { it > 0L }
                ?: System.currentTimeMillis(),
        )
        book.putVariable(NoveliaBookMirror.VAR_PARENT_BOOK_URL, parent.bookUrl)
        book.putVariable(NoveliaBookMirror.VAR_VOLUME_NOVEL_ID, novelId)
        book.putVariable(NoveliaBookMirror.VAR_VOLUME_FILENAME, volume.filename)
        book.putVariable(NoveliaBookMirror.VAR_VOLUME_INDEX, volume.index.toString())
        book.putVariable(NoveliaBookMirror.VAR_VOLUME_ASIN, volume.asin)
        book.putVariable(NoveliaBookMirror.VAR_VOLUME_TITLE, volume.title)
        book.addType(BookType.local, BookType.notShelf)
        val displayName = book.name
        runCatching { LocalBook.upBookInfo(book) }
        book.name = displayName
        book.addType(BookType.local, BookType.notShelf)
        appDb.bookDao.insert(book)
        return book
    }

    private fun rebuildChapterList(book: Book, keepIndex: Int) {
        // 同 bookUrl 覆盖 EPUB 后必须清单例，否则仍读旧 PFD/内存 TOC
        EpubFile.clear()
        BookHelp.clearCache(book)
        val chapters = LocalBook.getChapterList(book)
        appDb.bookChapterDao.delByBook(book.bookUrl)
        if (chapters.isNotEmpty()) {
            appDb.bookChapterDao.insert(*chapters.toTypedArray())
        }
        book.durChapterIndex = keepIndex.coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
        book.durChapterPos = 0
        if (chapters.isNotEmpty()) {
            book.durChapterTitle = chapters.getOrNull(book.durChapterIndex)?.title
        }
        book.latestChapterTime = System.currentTimeMillis()
        appDb.bookDao.update(book)
    }

    private fun ensureChapterList(book: Book) {
        val existing = appDb.bookChapterDao.getChapterList(book.bookUrl)
        if (existing.isNotEmpty() && book.totalChapterNum > 0) return
        val chapters = LocalBook.getChapterList(book)
        appDb.bookChapterDao.delByBook(book.bookUrl)
        appDb.bookChapterDao.insert(*chapters.toTypedArray())
        appDb.bookDao.update(book)
    }

    private fun rememberLastVolume(parent: Book, volumeBook: Book, volume: VolumeRef) {
        parent.putVariable(NoveliaBookMirror.VAR_LAST_VOLUME_INDEX, volume.index.toString())
        parent.putVariable(NoveliaBookMirror.VAR_LAST_VOLUME_BOOK_URL, volumeBook.bookUrl)
        parent.putVariable(NoveliaBookMirror.VAR_LAST_VOLUME_FILENAME, volume.filename)
        val now = System.currentTimeMillis()
        parent.durChapterTime = now
        parent.latestChapterTime = now
        if (parent.durChapterTitle.isNullOrBlank()) {
            parent.durChapterTitle = volume.title
        }
        appDb.bookDao.update(parent)
    }
}
