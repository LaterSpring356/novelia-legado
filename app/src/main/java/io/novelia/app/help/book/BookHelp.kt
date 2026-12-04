package io.novelia.app.help.book

import android.graphics.BitmapFactory
import android.os.ParcelFileDescriptor
import android.system.Os
import androidx.documentfile.provider.DocumentFile
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.AppPattern
import io.novelia.app.constant.EventBus
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.NoveliaChapterAssembler
import io.novelia.app.data.novelia.NoveliaChapterTracks
import io.novelia.app.model.analyzeRule.AnalyzeUrl
import io.novelia.app.model.localBook.LocalBook
import io.novelia.app.model.localBook.TextFile
import io.novelia.app.ui.config.otherConfig.OtherConfig
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.utils.ArchiveUtils
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.HtmlFormatter
import io.novelia.app.utils.MD5Utils
import io.novelia.app.utils.NetworkUtils
import io.novelia.app.utils.StringUtils
import io.novelia.app.utils.SvgUtils
import io.novelia.app.utils.UrlUtil
import io.novelia.app.utils.createFileIfNotExist
import io.novelia.app.utils.exists
import io.novelia.app.utils.externalFiles
import io.novelia.app.utils.getFile
import io.novelia.app.utils.isContentScheme
import io.novelia.app.utils.onEachParallel
import io.novelia.app.utils.postEvent
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.commons.text.similarity.JaccardSimilarity
import splitties.init.appCtx
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern
import java.util.zip.ZipFile
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Suppress("unused", "ConstPropertyName")
object BookHelp {
    private val downloadDir: File = appCtx.externalFiles
    private const val cacheFolderName = "book_cache"
    private const val CACHED_CONTENT_PREFIX_LENGTH = 1_024
    private const val cacheImageFolderName = "images"
    private const val cacheEpubFolderName = "epub"
    private val downloadImages = ConcurrentHashMap<String, Mutex>()
    private val imageDownloadSlots = Semaphore(2)

    val cachePath = FileUtils.getPath(downloadDir, cacheFolderName)

    fun clearCache() {
        FileUtils.delete(
            FileUtils.getPath(downloadDir, cacheFolderName)
        )
    }

    fun clearCache(book: Book) {
        val filePath = FileUtils.getPath(downloadDir, cacheFolderName, book.getFolderName())
        FileUtils.delete(filePath)
    }

    fun updateCacheFolder(oldBook: Book, newBook: Book) {
        val oldFolderName = oldBook.getFolderNameNoCache()
        val newFolderName = newBook.getFolderNameNoCache()
        if (oldFolderName == newFolderName) return
        val oldFolderPath = FileUtils.getPath(
            downloadDir,
            cacheFolderName,
            oldFolderName
        )
        val newFolderPath = FileUtils.getPath(
            downloadDir,
            cacheFolderName,
            newFolderName
        )
        FileUtils.move(oldFolderPath, newFolderPath)
    }

    /**
     * 清除已删除书的缓存 解压缓存
     */
    suspend fun clearInvalidCache() {
        withContext(IO) {
            val bookFolderNames = hashSetOf<String>()
            val originNames = hashSetOf<String>()
            appDb.bookDao.all.forEach {
                clearComicCache(it)
                bookFolderNames.add(it.getFolderName())
                if (it.isEpub) originNames.add(it.originName)
            }
            downloadDir.getFile(cacheFolderName)
                .listFiles()?.forEach { bookFile ->
                    if (!bookFolderNames.contains(bookFile.name)) {
                        FileUtils.delete(bookFile.absolutePath)
                    }
                }
            downloadDir.getFile(cacheEpubFolderName)
                .listFiles()?.forEach { epubFile ->
                    if (!originNames.contains(epubFile.name)) {
                        FileUtils.delete(epubFile.absolutePath)
                    }
                }
            FileUtils.delete(ArchiveUtils.TEMP_PATH)
            val filesDir = appCtx.filesDir
            FileUtils.delete("$filesDir/shareBookSource.json")
            FileUtils.delete("$filesDir/books.json")
        }
    }

    //清除已经看过的漫画数据
    private fun clearComicCache(book: Book) {
        //只处理漫画
        //为0的时候，不清除已缓存数据
        if (!book.isImage || ReadConfig.imageRetainNum == 0) {
            return
        }
        //向前保留设定数量，向后保留预下载数量
        val startIndex = book.durChapterIndex - ReadConfig.imageRetainNum
        val endIndex = book.durChapterIndex + ReadConfig.preDownloadNum
        val chapterList = appDb.bookChapterDao.getChapterList(book.bookUrl, startIndex, endIndex)
        val imgNames = hashSetOf<String>()
        //获取需要保留章节的图片信息
        chapterList.forEach {
            val content = getContent(book, it)
            if (content != null) {
                val matcher = AppPattern.imgPattern.matcher(content)
                while (matcher.find()) {
                    val src = matcher.group(1) ?: continue
                    val mSrc = NetworkUtils.getAbsoluteURL(it.url, src)
                    imgNames.add("${MD5Utils.md5Encode16(mSrc)}.${getImageSuffix(mSrc)}")
                }
            }
        }
        downloadDir.getFile(
            cacheFolderName,
            book.getFolderName(),
            cacheImageFolderName
        ).listFiles()?.forEach { imgFile ->
            if (!imgNames.contains(imgFile.name)) {
                imgFile.delete()
            }
        }
    }

    fun saveContent(
        book: Book,
        bookChapter: BookChapter,
        content: String
    ) {
        try {
            saveText(book, bookChapter, content)
            postEvent(EventBus.SAVE_CONTENT, Pair(book, bookChapter))
        } catch (e: Exception) {
            e.printStackTrace()
            AppLog.put("保存正文失败 ${book.name} ${bookChapter.title}", e)
        }
    }

    fun saveText(
        book: Book,
        bookChapter: BookChapter,
        content: String,
        saveToSource: Boolean = false
    ) {
        if (content.isEmpty()) return
        if (book.isLocalTxt && saveToSource) {
            try {
                saveToLocalTxt(book, bookChapter, content)
                TextFile.clear()
            } catch (e: Exception) {
                AppLog.put("修改本地TXT失败: ${e.localizedMessage}", e)
            }
        }
        // 保存阅读缓存文本(.nb)
        FileUtils.createFileIfNotExist(
            downloadDir,
            cacheFolderName,
            book.getFolderName(),
            bookChapter.getFileName(),
        ).writeText(content)
        if (book.isOnLineTxt && ReadConfig.tocCountWords) {
            // 正文里携带的 <img src="data:base64">、内联 SVG 等富文本源码会把章节字数虚抬
            // 几倍（3 页正文显示 3000+ 字）。这里剔除标签/Base64 后按可读纯文本计数。
            val wordCount = StringUtils.wordCountFormat(HtmlFormatter.countReadableTextLength(content))
            bookChapter.wordCount = wordCount
            appDb.bookChapterDao.update(bookChapter)
        }
    }

    /**
     * 只统计已经落盘的章节缓存（`.nb`），不读本地书源、不触发网络请求。
     * 全书页码估算用：拿得到真实长度的章节不必吃「全书平均章长」兜底。
     */
    fun getCachedContentInfo(book: Book, bookChapter: BookChapter): CachedContentInfo? {
        val file = downloadDir.getFile(
            cacheFolderName,
            book.getFolderName(),
            bookChapter.getFileName()
        )
        if (!file.isFile) return null
        return try {
            var length = 0L
            val prefix = StringBuilder(CACHED_CONTENT_PREFIX_LENGTH)
            file.bufferedReader().use { reader ->
                val buffer = CharArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val readCount = reader.read(buffer)
                    if (readCount < 0) break
                    length += readCount
                    if (prefix.length < CACHED_CONTENT_PREFIX_LENGTH) {
                        prefix.append(
                            buffer,
                            0,
                            min(readCount, CACHED_CONTENT_PREFIX_LENGTH - prefix.length),
                        )
                    }
                    if (length > Int.MAX_VALUE) {
                        return CachedContentInfo(Int.MAX_VALUE, prefix.toString())
                    }
                }
            }
            length.toInt().takeIf { it > 0 }?.let { CachedContentInfo(it, prefix.toString()) }
        } catch (_: IOException) {
            null
        }
    }

    data class CachedContentInfo(
        val contentLength: Int,
        val prefix: String,
    )

    private fun saveToLocalTxt(book: Book, bookChapter: BookChapter, content: String) {
        val start = bookChapter.start ?: return
        val end = bookChapter.end ?: return
        val uri = book.getLocalUri()
        val charset = book.fileCharset()
        val oldTitle = bookChapter.title

        val pfd = if (uri.isContentScheme()) {
            appCtx.contentResolver.openFileDescriptor(uri, "rw")
        } else {
            ParcelFileDescriptor.open(File(uri.path!!), ParcelFileDescriptor.MODE_READ_WRITE)
        }

        pfd?.use {
            val fd = it.fileDescriptor
            try {
                val totalLength = Os.fstat(fd).st_size

                // 尝试保留章节末尾的换行符
                val oldLength = end - start
                val readLen = if (oldLength > 32) 32 else oldLength.toInt()
                var gap = ""
                if (readLen > 0) {
                    val lastBytes = ByteArray(readLen)
                    Os.pread(fd, lastBytes, 0, readLen, end - readLen)
                    val lastString = String(lastBytes, charset)
                    gap = lastString.takeLastWhile { c -> c == '\n' || c == '\r' }
                }

                val newContent = oldTitle + "\n" + content + gap
                val newBytes = newContent.toByteArray(charset)
                val diff = newBytes.size - oldLength

                if (diff != 0L) {
                    val remaining = totalLength - end
                    if (remaining > 0) {
                        val buffer = ByteArray(1024 * 1024)
                        var pos = totalLength
                        while (pos > end) {
                            val readSize =
                                if (pos - end > buffer.size) buffer.size else (pos - end).toInt()
                            Os.pread(fd, buffer, 0, readSize, pos - readSize)
                            Os.pwrite(fd, buffer, 0, readSize, pos - readSize + diff)
                            pos -= readSize
                        }
                    }
                    if (diff < 0) {
                        Os.ftruncate(fd, totalLength + diff)
                    }
                }

                Os.pwrite(fd, newBytes, 0, newBytes.size, start)

                // 更新数据库中的偏移量
                if (diff != 0L) {
                    appDb.bookChapterDao.updateOffsets(book.bookUrl, bookChapter.index, diff)
                }
                bookChapter.end = start + newBytes.size
                appDb.bookChapterDao.update(bookChapter)
            } catch (e: Exception) {
                throw e
            }
        }
    }

    fun flowImages(bookChapter: BookChapter, content: String): Flow<String> {
        return flow {
            val matcher = AppPattern.imgPattern.matcher(content)
            while (matcher.find()) {
                val src = matcher.group(1) ?: continue
                val mSrc = NetworkUtils.getAbsoluteURL(bookChapter.url, src)
                emit(mSrc)
            }
        }
    }

    /**
     * @return 失败的图片数量（0 表示全部成功或无需下载）
     */
    suspend fun saveImages(
        book: Book,
        bookChapter: BookChapter,
        content: String,
        concurrency: Int = OtherConfig.threadCount
    ): Int = coroutineScope {
        val progressMutex = Mutex()
        var failures = 0
        flowImages(bookChapter, content).onEachParallel(concurrency) { mSrc ->
            val ok = saveImage(book, mSrc, bookChapter)
            progressMutex.withLock {
                if (!ok) failures++
            }
        }.collect()
        failures
    }

    /**
     * @return true 表示图片已存在，或本次下载且校验通过。
     * 数据异常时仍会落盘（避免反复拉坏图），但返回 false 以便调用方记失败。
     */
    suspend fun saveImage(
        book: Book,
        src: String,
        chapter: BookChapter? = null
    ): Boolean {
        if (isImageExist(book, src)) {
            return true
        }
        val mutex = synchronized(this) {
            downloadImages.getOrPut(src) { Mutex() }
        }
        mutex.lock()
        try {
            if (isImageExist(book, src)) {
                return true
            }
            imageDownloadSlots.acquire()
            try {
                val analyzeUrl = AnalyzeUrl(
                    src, coroutineContext = currentCoroutineContext()
                )
                analyzeUrl.getInputStreamAwait().use { writeImage(book, src, it) }
                return true
            } finally {
                imageDownloadSlots.release()
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            val msg = "${book.name} ${chapter?.title} 图片 $src 下载失败\n${e.localizedMessage}"
            AppLog.put(msg, e)
            return false
        } finally {
            downloadImages.remove(src)
            mutex.unlock()
        }
    }

    fun getImage(book: Book, src: String): File {
        return downloadDir.getFile(
            cacheFolderName,
            book.getFolderName(),
            cacheImageFolderName,
            "${MD5Utils.md5Encode16(src)}.${getImageSuffix(src)}"
        )
    }

    @Synchronized
    fun writeImage(book: Book, src: String, bytes: ByteArray) {
        getImage(book, src).createFileIfNotExist().writeBytes(bytes)
    }

    private fun writeImage(book: Book, src: String, inputStream: InputStream) {
        val image = getImage(book, src)
        val parent = image.parentFile ?: return
        parent.mkdirs()
        val temp = File(parent, "${image.name}.${System.nanoTime()}.tmp")
        try {
            FileOutputStream(temp).use { output ->
                inputStream.copyTo(output, 16 * 1024)
            }
            if (!checkImage(temp)) {
                AppLog.put("${book.name} 图片 $src 下载错误 数据异常")
            }
            if (image.exists()) {
                image.delete()
            }
            if (!temp.renameTo(image)) {
                image.createFileIfNotExist().outputStream().use { output ->
                    temp.inputStream().use { input ->
                        input.copyTo(output, 16 * 1024)
                    }
                }
                temp.delete()
            }
        } catch (e: Exception) {
            temp.delete()
            throw e
        }
    }

    @Synchronized
    fun isImageExist(book: Book, src: String): Boolean {
        return getImage(book, src).exists()
    }

    fun getImageSuffix(src: String): String {
        return UrlUtil.getSuffix(src, "jpg")
    }

    @Throws(IOException::class, FileNotFoundException::class)
    fun getEpubFile(book: Book): ZipFile {
        val uri = book.getLocalUri()
        if (uri.isContentScheme()) {
            FileUtils.createFolderIfNotExist(downloadDir, cacheEpubFolderName)
            val path = FileUtils.getPath(downloadDir, cacheEpubFolderName, book.originName)
            val file = File(path)
            val doc = DocumentFile.fromSingleUri(appCtx, uri)
                ?: throw IOException("文件不存在")
            if (!file.exists() || doc.lastModified() > book.latestChapterTime) {
                LocalBook.getBookInputStream(book).use { inputStream ->
                    FileOutputStream(file).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }
            }
            return ZipFile(file)
        }
        return ZipFile(uri.path)
    }

    /**
     * 获取本地书籍文件的ParcelFileDescriptor
     *
     * @param book
     * @return
     */
    @Throws(IOException::class, FileNotFoundException::class)
    fun getBookPFD(book: Book): ParcelFileDescriptor? {
        val uri = book.getLocalUri()
        return if (uri.isContentScheme()) {
            appCtx.contentResolver.openFileDescriptor(uri, "r")
        } else {
            ParcelFileDescriptor.open(File(uri.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
        }
    }

    /**
     * 文库 EPUB 分卷缓存（按 novelId 稳定路径，与卷 Book.bookUrl 一致）。
     * `{cache}/wenku-epub/{novelId}/{md5(filename)}.epub`
     */
    fun getWenkuEpubFile(novelId: String, filename: String): File {
        val dir = FileUtils.createFolderIfNotExist(
            downloadDir,
            cacheFolderName, "wenku-epub", novelId,
        )
        return File(dir, MD5Utils.md5Encode(filename) + ".epub")
    }

    fun clearWenkuEpubCache(novelId: String) {
        FileUtils.delete(
            FileUtils.getPath(downloadDir, cacheFolderName, "wenku-epub", novelId),
            deleteRootDir = true,
        )
    }

    fun getChapterFiles(book: Book): HashSet<String> {
        val fileNames = hashSetOf<String>()
        if (book.isLocalTxt) {
            return fileNames
        }
        FileUtils.createFolderIfNotExist(
            downloadDir,
            subDirs = arrayOf(cacheFolderName, book.getFolderName())
        ).list()?.let {
            fileNames.addAll(it)
        }
        return fileNames
    }

    /**
     * 检测该章节是否下载
     */
    fun hasContent(book: Book, bookChapter: BookChapter): Boolean {
        return if (book.isLocalTxt ||
            (bookChapter.isVolume && bookChapter.url.startsWith(bookChapter.title))
        ) {
            true
        } else {
            val hasText = downloadDir.exists(
                cacheFolderName,
                book.getFolderName(),
                bookChapter.getFileName()
            )
            if (hasText) {
                true
            } else {
                // Web：多轨 tracks 也算已缓存（正文按当前语言现装）
                book.origin == NoveliaBookMirror.ORIGIN_WEB &&
                    getNoveliaTracksFile(book, bookChapter).exists()
            }
        }
    }

    /**
     * UI 用：章节缓存是否完整。本地书只需正文落盘；网络书要求正文与插图齐备，
     * 半成品缓存（正文在、插图缺）不算已缓存。
     */
    fun isChapterCacheComplete(book: Book, bookChapter: BookChapter): Boolean {
        return if (book.isLocal) {
            hasContent(book, bookChapter)
        } else {
            hasImageFilesCached(book, bookChapter)
        }
    }

    /**
     * UI/队列用：仅检查图片文件是否都存在，不做 bitmap 解码校验。
     */
    fun hasImageFilesCached(book: Book, bookChapter: BookChapter): Boolean {
        if (!hasContent(book, bookChapter)) {
            return false
        }
        var ret = true
        forEachImageSrc(book, bookChapter) { src ->
            if (!isImageExist(book, src)) {
                ret = false
                return@forEachImageSrc
            }
        }
        return ret
    }

    /**
     * 检测图片是否下载
     */
    fun hasImageContent(book: Book, bookChapter: BookChapter): Boolean {
        if (!hasContent(book, bookChapter)) {
            return false
        }
        var ret = true
        val op = BitmapFactory.Options()
        op.inJustDecodeBounds = true
        forEachImageSrc(book, bookChapter) { src ->
            val image = getImage(book, src)
            if (!image.exists()) {
                ret = false
                return@forEachImageSrc
            }
            BitmapFactory.decodeFile(image.absolutePath, op)
            if (op.outWidth < 1 && op.outHeight < 1) {
                if (SvgUtils.getSize(image.absolutePath) != null) {
                    return@forEachImageSrc
                }
                ret = false
                image.delete()
            }
        }
        return ret
    }

    private inline fun forEachImageSrc(
        book: Book,
        bookChapter: BookChapter,
        action: (String) -> Unit
    ) {
        val file = downloadDir.getFile(
            cacheFolderName,
            book.getFolderName(),
            bookChapter.getFileName()
        )
        if (file.exists()) {
            forEachImageSrc(file, action)
            return
        }
        getContent(book, bookChapter)?.let { content ->
            val matcher = AppPattern.imgPattern.matcher(content)
            while (matcher.find()) {
                action(matcher.group(1) ?: continue)
            }
        }
    }

    private inline fun forEachImageSrc(file: File, action: (String) -> Unit) {
        val chars = CharArray(8192)
        val buffer = StringBuilder()
        file.bufferedReader().use { reader ->
            while (true) {
                val readSize = reader.read(chars)
                if (readSize < 0) break
                buffer.append(chars, 0, readSize)
                consumeImageSrcMatches(buffer, action)
                trimImageScanBuffer(buffer)
            }
            consumeImageSrcMatches(buffer, action)
        }
    }

    private inline fun consumeImageSrcMatches(
        buffer: StringBuilder,
        action: (String) -> Unit
    ) {
        val matcher = AppPattern.imgPattern.matcher(buffer)
        var lastEnd = 0
        while (matcher.find()) {
            action(matcher.group(1) ?: continue)
            lastEnd = matcher.end()
        }
        if (lastEnd > 0) {
            buffer.delete(0, lastEnd)
        }
    }

    private fun trimImageScanBuffer(buffer: StringBuilder) {
        val maxBufferSize = 16 * 1024
        if (buffer.length <= maxBufferSize) return
        val partialImgStart = buffer.lastIndexOf("<img")
        val keepFrom = when {
            partialImgStart >= 0 -> partialImgStart
            else -> max(buffer.length - 1024, 0)
        }
        buffer.delete(0, keepFrom)
    }

    private fun checkImage(bytes: ByteArray): Boolean {
        val op = BitmapFactory.Options()
        op.inJustDecodeBounds = true
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, op)
        if (op.outWidth < 1 && op.outHeight < 1) {
            return SvgUtils.getSize(ByteArrayInputStream(bytes)) != null
        }
        return true
    }

    private fun checkImage(file: File): Boolean {
        val op = BitmapFactory.Options()
        op.inJustDecodeBounds = true
        BitmapFactory.decodeFile(file.absolutePath, op)
        if (op.outWidth < 1 && op.outHeight < 1) {
            return SvgUtils.getSize(file.absolutePath) != null
        }
        return true
    }

    /**
     * 读取章节内容
     */
    fun getContent(book: Book, bookChapter: BookChapter): String? {
        // Web 小说：tracks 是多语源真相，按当前显示设置现装，避免语言切换后仍读旧 .nb
        if (book.origin == NoveliaBookMirror.ORIGIN_WEB) {
            getNoveliaTracks(book, bookChapter)?.let { tracks ->
                return NoveliaChapterAssembler.assemble(
                    tracks,
                    book.getNoveliaWebReaderSettings(),
                ).text
            }
        }
        // 文库卷：同路径热换 EPUB + opacity→辅字 mark，跳过章缓存以免读到旧正文
        val skipChapterCache = book.origin == NoveliaBookMirror.ORIGIN_WENKU_VOLUME
        val file = downloadDir.getFile(
            cacheFolderName,
            book.getFolderName(),
            bookChapter.getFileName()
        )
        if (!skipChapterCache && file.exists()) {
            val string = file.readText()
            if (string.isEmpty()) {
                return null
            }
            return string
        }
        if (book.isLocal) {
            val string = LocalBook.getContent(book, bookChapter)
            if (string != null && book.isEpub && !skipChapterCache) {
                saveText(book, bookChapter, string)
            }
            return string
        }
        return null
    }

    /**
     * 删除章节内容
     */
    fun delContent(book: Book, bookChapter: BookChapter) {
        FileUtils.createFileIfNotExist(
            downloadDir,
            cacheFolderName,
            book.getFolderName(),
            bookChapter.getFileName()
        ).delete()
        getNoveliaTracksFile(book, bookChapter).delete()
    }

    /**
     * 语言/译源设置变更后：清掉全书已组装 .nb，tracks 保留。
     */
    fun clearAssembledContent(book: Book) {
        if (book.origin != NoveliaBookMirror.ORIGIN_WEB) return
        val folder = downloadDir.getFile(cacheFolderName, book.getFolderName())
        if (!folder.isDirectory) return
        folder.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".nb")) {
                file.delete()
            }
        }
    }

    fun saveNoveliaTracks(book: Book, bookChapter: BookChapter, tracks: NoveliaChapterTracks) {
        val file = getNoveliaTracksFile(book, bookChapter)
        file.createFileIfNotExist().writeText(
            Json { ignoreUnknownKeys = true; encodeDefaults = true }
                .encodeToString(NoveliaChapterTracks.serializer(), tracks)
        )
    }

    /**
     * 章节内容的轻量指纹（文件 mtime+size）：排版缓存命中路径的便宜校验用，
     * 避免每次跨章为 identity 校验读入整章正文（文库卷更涉及 EPUB 全量重解析）。
     * 0 = 内容文件不存在。
     */
    fun contentStamp(book: Book, bookChapter: BookChapter): Long {
        return try {
            val file = when {
                book.origin == NoveliaBookMirror.ORIGIN_WEB -> getNoveliaTracksFile(book, bookChapter)
                else -> downloadDir.getFile(
                    cacheFolderName,
                    book.getFolderName(),
                    bookChapter.getFileName()
                )
            }
            if (file.exists()) 31 * file.lastModified() + file.length() else 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun getNoveliaTracks(book: Book, bookChapter: BookChapter): NoveliaChapterTracks? {
        val file = getNoveliaTracksFile(book, bookChapter)
        if (!file.exists()) return null
        return runCatching {
            Json { ignoreUnknownKeys = true; isLenient = true }
                .decodeFromString(NoveliaChapterTracks.serializer(), file.readText())
        }.getOrNull()
    }

    private fun getNoveliaTracksFile(book: Book, bookChapter: BookChapter): File {
        return downloadDir.getFile(
            cacheFolderName,
            book.getFolderName(),
            bookChapter.getFileName("novelia.tracks.json"),
        )
    }

    /**
     * 设置是否禁用正文的去除重复标题,针对单个章节
     */
    fun setRemoveSameTitle(book: Book, bookChapter: BookChapter, removeSameTitle: Boolean) {
        val fileName = bookChapter.getFileName("nr")
        val contentProcessor = ContentProcessor.get(book)
        if (removeSameTitle) {
            val path = FileUtils.getPath(
                downloadDir,
                cacheFolderName,
                book.getFolderName(),
                fileName
            )
            contentProcessor.removeSameTitleCache.remove(fileName)
            File(path).delete()
        } else {
            FileUtils.createFileIfNotExist(
                downloadDir,
                cacheFolderName,
                book.getFolderName(),
                fileName
            )
            contentProcessor.removeSameTitleCache.add(fileName)
        }
    }

    /**
     * 获取是否去除重复标题
     */
    fun removeSameTitle(book: Book, bookChapter: BookChapter): Boolean {
        val path = FileUtils.getPath(
            downloadDir,
            cacheFolderName,
            book.getFolderName(),
            bookChapter.getFileName("nr")
        )
        return !File(path).exists()
    }

    /**
     * 格式化书名
     */
    fun formatBookName(name: String): String {
        return name
            .replace(AppPattern.nameRegex, "")
            .trim { it <= ' ' }
    }

    /**
     * 格式化作者
     */
    fun formatBookAuthor(author: String): String {
        return author
            .replace(AppPattern.authorRegex, "")
            .trim { it <= ' ' }
    }

    private val jaccardSimilarity by lazy {
        JaccardSimilarity()
    }

    /**
     * 根据目录名获取当前章节
     */
    fun getDurChapter(
        oldDurChapterIndex: Int,
        oldDurChapterName: String?,
        newChapterList: List<BookChapter>,
        oldChapterListSize: Int = 0
    ): Int {
        if (oldDurChapterIndex <= 0) return 0
        if (newChapterList.isEmpty()) return oldDurChapterIndex
        val oldChapterNum = getChapterNum(oldDurChapterName)
        val oldName = getPureChapterName(oldDurChapterName)
        val newChapterSize = newChapterList.size
        val durIndex =
            if (oldChapterListSize == 0) oldDurChapterIndex
            else oldDurChapterIndex * oldChapterListSize / newChapterSize
        val min = max(0, min(oldDurChapterIndex, durIndex) - 10)
        val max = min(newChapterSize - 1, max(oldDurChapterIndex, durIndex) + 10)
        var nameSim = 0.0
        var newIndex = 0
        var newNum = 0
        if (oldName.isNotEmpty()) {
            for (i in min..max) {
                val newName = getPureChapterName(newChapterList[i].title)
                val temp = jaccardSimilarity.apply(oldName, newName)
                if (temp > nameSim) {
                    nameSim = temp
                    newIndex = i
                }
            }
        }
        if (nameSim < 0.96 && oldChapterNum > 0) {
            for (i in min..max) {
                val temp = getChapterNum(newChapterList[i].title)
                if (temp == oldChapterNum) {
                    newNum = temp
                    newIndex = i
                    break
                } else if (abs(temp - oldChapterNum) < abs(newNum - oldChapterNum)) {
                    newNum = temp
                    newIndex = i
                }
            }
        }
        return if (nameSim > 0.96 || abs(newNum - oldChapterNum) < 1) {
            newIndex
        } else {
            min(max(0, newChapterList.size - 1), oldDurChapterIndex)
        }
    }

    fun getDurChapter(
        oldBook: Book,
        newChapterList: List<BookChapter>
    ): Int {
        return oldBook.run {
            getDurChapter(durChapterIndex, durChapterTitle, newChapterList, totalChapterNum)
        }
    }

    private val chapterNamePattern1 by lazy {
        Pattern.compile(
            ".*?第([\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+)[章节篇回集话]"
        )
    }

    @Suppress("RegExpSimplifiable")
    private val chapterNamePattern2 by lazy {
        Pattern.compile(
            "^(?:[\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+[,:、])*([\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+)(?:[,:、]|\\.[^\\d])"
        )
    }

    private val regexA by lazy {
        return@lazy "\\s".toRegex()
    }

    private fun getChapterNum(chapterName: String?): Int {
        chapterName ?: return -1
        val chapterName1 = StringUtils.fullToHalf(chapterName).replace(regexA, "")
        return StringUtils.stringToInt(
            (
                    chapterNamePattern1.matcher(chapterName1).takeIf { it.find() }
                        ?: chapterNamePattern2.matcher(chapterName1).takeIf { it.find() }
                    )?.group(1)
                ?: "-1"
        )
    }

    private val regexOther by lazy {
        // 所有非字母数字中日韩文字 CJK区+扩展A-F区
        @Suppress("RegExpDuplicateCharacterInClass")
        return@lazy "[^\\w\\u4E00-\\u9FEF〇\\u3400-\\u4DBF\\u20000-\\u2A6DF\\u2A700-\\u2EBEF]".toRegex()
    }

    @Suppress("RegExpUnnecessaryNonCapturingGroup", "RegExpSimplifiable")
    private val regexB by lazy {
        //章节序号，排除处于结尾的状况，避免将章节名替换为空字串
        return@lazy "^.*?第(?:[\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+)[章节篇回集话](?!$)|^(?:[\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+[,:、])*(?:[\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+)(?:[,:、](?!$)|\\.(?=[^\\d]))".toRegex()
    }

    private val regexC by lazy {
        //前后附加内容，整个章节名都在括号中时只剔除首尾括号，避免将章节名替换为空字串
        return@lazy "(?!^)(?:[〖【《〔\\[{(][^〖【《〔\\[{()〕》》】〗\\]}]+)?[)〕》》】〗\\]}]$|^[〖【《〔\\[{(](?:[^〖【《〔\\[{()〕》》】〗\\]}]+[〕》》】〗\\]})])?(?!$)".toRegex()
    }

    private fun getPureChapterName(chapterName: String?): String {
        return if (chapterName == null) "" else StringUtils.fullToHalf(chapterName)
            .replace(regexA, "")
            .replace(regexB, "")
            .replace(regexC, "")
            .replace(regexOther, "")
    }

}

