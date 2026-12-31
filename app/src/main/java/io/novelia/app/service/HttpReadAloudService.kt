package io.novelia.app.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.offline.DefaultDownloaderFactory
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.Downloader
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.script.ScriptException
import io.novelia.app.R
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.PreferKey
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.entities.HttpTTS
import io.novelia.app.exception.NoStackTraceException
import io.novelia.app.feature.reader.core.readaloud.isBlankReadAloudUnit
import io.novelia.app.feature.reader.core.readaloud.readAloudSpeechText
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.ContentProcessor
import io.novelia.app.help.readaloud.effect.VoiceEffectAudio
import io.novelia.app.help.readaloud.effect.VoiceEffectStore
import io.novelia.app.help.readaloud.playback.PlaybackSpeedLimits
import io.novelia.app.help.readaloud.playback.SpeechLevelProcessor
import io.novelia.app.help.coroutine.Coroutine
import io.novelia.app.help.exoplayer.InputStreamDataSource
import io.novelia.app.help.http.okHttpClient
import io.novelia.app.model.ReadAloud
import io.novelia.app.model.ReadAloudLanguagePolicy
import io.novelia.app.model.TtsReadLanguage
import io.novelia.app.model.analyzeRule.AnalyzeUrl
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.MD5Utils
import io.novelia.app.utils.observeSharedPreferences
import io.novelia.app.utils.printOnDebug
import io.novelia.app.utils.servicePendingIntent
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Response
import org.mozilla.javascript.WrappedException
import splitties.init.appCtx
import java.io.File
import java.io.InputStream
import java.net.ConnectException
import java.net.SocketTimeoutException

/**
 * 在线朗读
 */
@SuppressLint("UnsafeOptInUsageError")
class HttpReadAloudService : BaseReadAloudService(),
    Player.Listener {
    private val speechLevels = SpeechLevelProcessor(ReadConfig.readAloudLoudnessBalance)

    private val exoPlayer: ExoPlayer by lazy {
        val renderers = object : DefaultRenderersFactory(this) {
            // Keep in sync with DefaultRenderersFactory.buildAudioSink when updating Media3.
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ) = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(speechLevels))
                .build()
        }
        ExoPlayer.Builder(this, renderers).build()
    }
    private val voiceEffectAudio = VoiceEffectAudio()

    // 改为外部存储
    private val ttsFolderPath: String by lazy {
        val baseDir = externalCacheDir ?: cacheDir
        baseDir.absolutePath + File.separator + "httpTTS" + File.separator
    }

    private val cache by lazy {
        val baseDir = externalCacheDir ?: cacheDir
        SimpleCache(
            File(baseDir, "httpTTS_cache"),
            LeastRecentlyUsedCacheEvictor(128 * 1024 * 1024),
            StandaloneDatabaseProvider(appCtx)
        )
    }
    private val cacheDataSinkFactory by lazy {
        CacheDataSink.Factory()
            .setCache(cache)
    }
    private val loadErrorHandlingPolicy by lazy {
        CustomLoadErrorHandlingPolicy()
    }
    private var speechRate: Int = currentHttpSpeechRate()
    private var downloadTask: Coroutine<*>? = null
    private var playIndexJob: Job? = null
    private var downloadErrorNo: Int = 0
    private var playErrorNo = 0
    private val downloadTaskActiveLock = Mutex()
    @Volatile
    private var queueGeneration = 0L

    private fun currentHttpSpeechRate(): Int =
        PlaybackSpeedLimits.clampSliderValue(
            ReadConfig.speechRatePlay + 5,
            PlaybackSpeedLimits.EXOPLAYER_MAX,
        )

    override fun onCreate() {
        super.onCreate()
        observeSharedPreferences { _, key ->
            if (key == PreferKey.readAloudLoudnessBalance) {
                speechLevels.enabled = ReadConfig.readAloudLoudnessBalance
            }
        }
        exoPlayer.addListener(this)
        // 上游 6a89fcc80465：removeCacheFile 只挂在 onDestroy 上，进程被杀、划掉最近任务、
        // 崩溃都跳过它，上一轮（含整本听书下载）的音频就永久留在缓存目录里。起手先扫残留。
        Coroutine.async { sweepBurnAfterReadLeftovers() }
    }

    override fun onDestroy() {
        super.onDestroy()
        downloadTask?.cancel()
        voiceEffectAudio.release()
        exoPlayer.release()
        cache.release()
        Coroutine.async {
            removeCacheFile()
        }
    }

    override fun play() {
        if (isPreparing || !isRun) return
        pageChanged = false
        exoPlayer.stop()
        if (!requestFocus()) return
        if (contentList.isEmpty() || !isPlaybackCurrent) {
            AppLog.putDebug("朗读列表为空")
            preparePlayback()
        } else {
            super.play()
            if (ReadConfig.streamReadAloudAudio) {
                downloadAndPlayAudiosStream()
            } else {
                downloadAndPlayAudios()
            }
        }
    }

    override fun playStop() {
        queueGeneration++
        downloadTask?.cancel()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        playIndexJob?.cancel()
    }

    private fun updateNextPos(natural: Boolean = true) {
        paragraphStartPos = 0
        if (nowSpeak < contentList.lastIndex) {
            nowSpeak++
            // 绝对位置表重算：length+1 累加在有过滤段/内联图/独立图段时单调漂移（A6）
            composeParagraphPositions.getOrNull(nowSpeak)?.let { readAloudNumber = it }
        } else {
            if (natural) completeCurrentChapter() else nextChapter()
        }
    }

    private fun downloadAndPlayAudios() {
        exoPlayer.clearMediaItems()
        downloadTask?.cancel()
        val generation = ++queueGeneration
        val queue = contentList
        val startIndex = nowSpeak
        val startOffset = paragraphStartPos
        downloadTask = execute {
            downloadTaskActiveLock.withLock {
                ensureActive()
                val httpTts = ReadAloud.httpTTS ?: throw NoStackTraceException("tts is null")

                // 空队列兜底（对齐 TTS isAddedText==false 路径，A3）：游标越过全部条目
                // （章尾锚定/整章被过滤）时无 media item 入队，ExoPlayer 永不结束→静默挂死
                if (startIndex >= queue.size) {
                    AppLog.putDebug("朗读队列为空，跳至下一章")
                    withContext(Main) {
                        if (generation == queueGeneration && isRun && isPlaybackCurrent) completeCurrentChapter()
                    }
                    return@execute
                }
                var addedCount = 0
                queue.forEachIndexed { index, content ->
                    ensureActive()
                    if (generation != queueGeneration || !isRun || !isPlaybackCurrent) return@execute
                    if (index < startIndex) return@forEachIndexed
                    var text = content
                    if (startOffset > 0 && index == startIndex) {
                        text = text.substring(startOffset)
                    }
                    // 计算文件名时，会自动调用修正后的 md5SpeakFileName
                    val fileName = md5SpeakFileName(text)
                    val speakText = text.readAloudSpeechText()
                    if (speakText.isEmpty()) {
                        AppLog.put("阅读段落内容为空，使用无声音频代替。\n朗读文本：$text")
                        createSilentSound(fileName)
                    } else if (!hasSpeakFile(fileName)) {
                        runCatching {
                            val inputStream = getSpeakStream(httpTts, speakText)
                            if (inputStream != null) {
                                createSpeakFile(fileName, inputStream)
                            } else {
                                createSilentSound(fileName)
                            }
                        }.onFailure {
                            when (it) {
                                is CancellationException -> Unit
                                else -> withContext(Main) {
                                    if (generation == queueGeneration && isRun) pauseReadAloud()
                                }
                            }
                            return@execute
                        }
                    }
                    val file = getSpeakFileAsMd5(fileName)
                    val mediaItem = MediaItem.Builder().setUri(Uri.fromFile(file))
                        .setMediaId(generation.toString()).build()
                    withContext(Main) {
                        if (generation == queueGeneration && isRun && isPlaybackCurrent) exoPlayer.addMediaItem(mediaItem)
                    }
                    addedCount++
                }
                if (addedCount == 0) {
                    withContext(Main) {
                        if (generation == queueGeneration && isRun && isPlaybackCurrent) completeCurrentChapter()
                    }
                    return@execute
                }
                preDownloadAudios(httpTts)
            }
        }.onError {
            AppLog.put("朗读下载出错\n${it.localizedMessage}", it, true)
        }
    }

    /**
     * 预下载章节的朗读段落（灾区 A-6）：直接从处理后的正文构建（parser 空间，
     * 与播放侧 buildComposeReadAloudParagraphs 同源），不再依赖已退役的 View 排版链
     * （此前 ChapterProvider 排版在零视口下异常被吞，预下载整体失效）。
     * 返回 章原始标题 to 段落文本列表（与播放侧逐字节一致，缓存文件名才能命中）。
     */
    private suspend fun getPreDownloadChapter(
        book: Book,
        chapter: BookChapter,
    ): Pair<String, List<String>>? {
        val content = BookHelp.getContent(book, chapter) ?: return null
        val contentProcessor = ContentProcessor.get(book.name, book.origin)
        val processedContent = contentProcessor.getContent(
            book,
            chapter,
            content,
            includeTitle = false,
        )
        val source = io.novelia.app.feature.reader.core.source.ReaderChapterSourceParser.parse(
            chapterIndex = chapter.index,
            title = "",
            paragraphs = processedContent.textList,
            includeTitle = false,
            adaptSpecialStyle = ReadConfig.adaptSpecialStyle,
            // 辅行下标与播放侧同源：缺了它预下载侧语言过滤失效，白拉被跳过的辅行段（A9）
            secondaryParagraphIndexes = processedContent.secondaryParagraphIndexes,
        )
        val paragraphs = io.novelia.app.feature.reader.host.buildComposeReadAloudParagraphs(source)
            // 与播放队列同一过滤（朗读语言 + 全标点段）：被跳过的段落播放侧永不取流，不预下载
            .filter { paragraph ->
                !paragraph.text.isBlankReadAloudUnit() &&
                        ReadAloudLanguagePolicy.shouldRead(
                            paragraph.isSecondary,
                            ReadAloudLanguagePolicy.bookLanguageMode(book),
                            TtsReadLanguage.fromWire(ReadConfig.ttsReadLanguage),
                        )
            }
        if (paragraphs.isEmpty()) return null
        return chapter.title to paragraphs.map { it.text }
    }

    private suspend fun preDownloadAudios(httpTts: HttpTTS) {
        val book = bookSession.book ?: return
        val currentIdx = bookSession.chapterIndex
        val limit = ReadConfig.audioPreDownloadNum
        
        try {
            for (i in 1..limit) {
                currentCoroutineContext().ensureActive()

                val targetIndex = currentIdx + i
                val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, targetIndex) ?: break

                val (chapterTitle, preDownloadList) =
                    getPreDownloadChapter(book, chapter) ?: continue

                preDownloadList.forEach { content ->
                    currentCoroutineContext().ensureActive()

                    val fileName = md5SpeakFileName(content, chapterTitle)
                    
                    val speakText = content.readAloudSpeechText()
                    if (speakText.isEmpty()) {
                        createSilentSound(fileName)
                    } else if (!hasSpeakFile(fileName)) {
                        runCatching {
                            val inputStream = getSpeakStream(httpTts, speakText)
                            if (inputStream != null) {
                                createSpeakFile(fileName, inputStream)
                            } else {
                                createSilentSound(fileName)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            AppLog.put("听书预下载异常: ${e.localizedMessage}", e)
        }
    }

    private fun downloadAndPlayAudiosStream() {
        exoPlayer.clearMediaItems()
        downloadTask?.cancel()
        val generation = ++queueGeneration
        val queue = contentList
        val startIndex = nowSpeak
        val startOffset = paragraphStartPos
        downloadTask = execute {
            downloadTaskActiveLock.withLock {
                ensureActive()
                val httpTts = ReadAloud.httpTTS ?: throw NoStackTraceException("tts is null")
                val downloaderChannel = Channel<Downloader>()
                launch {
                    for (downloader in downloaderChannel) {
                        downloader.download(null)
                    }
                }
                // 空队列兜底（A3，同非流式）：游标越过全部条目时无音源入队，静默挂死
                if (startIndex >= queue.size) {
                    AppLog.putDebug("朗读队列为空，跳至下一章")
                    withContext(Main) {
                        if (generation == queueGeneration && isRun && isPlaybackCurrent) completeCurrentChapter()
                    }
                    return@execute
                }
                var addedCount = 0
                queue.forEachIndexed { index, content ->
                    ensureActive()
                    if (generation != queueGeneration || !isRun || !isPlaybackCurrent) return@execute
                    if (index < startIndex) return@forEachIndexed
                    var text = content
                    if (startOffset > 0 && index == startIndex) {
                        text = text.substring(startOffset)
                    }
                    val speakText = text.readAloudSpeechText()
                    if (speakText.isEmpty()) {
                        AppLog.put("阅读段落内容为空，使用无声音频代替。\n朗读文本：$speakText")
                    }
                    val fileName = md5SpeakFileName(text)
                    val dataSourceFactory = createDataSourceFactory(httpTts, speakText)
                    val downloader = createDownloader(dataSourceFactory, fileName)
                    downloaderChannel.send(downloader)
                    val mediaSource = createMediaSource(dataSourceFactory, fileName, generation)
                    withContext(Main) {
                        if (generation == queueGeneration && isRun && isPlaybackCurrent) exoPlayer.addMediaSource(mediaSource)
                    }
                    addedCount++
                }
                if (addedCount == 0) {
                    withContext(Main) {
                        if (generation == queueGeneration && isRun && isPlaybackCurrent) completeCurrentChapter()
                    }
                    return@execute
                }
                preDownloadAudiosStream(httpTts, downloaderChannel)
            }
        }.onError {
            AppLog.put("朗读下载出错\n${it.localizedMessage}", it, true)
        }
    }

    private suspend fun preDownloadAudiosStream(
        httpTts: HttpTTS,
        downloaderChannel: Channel<Downloader>
    ) {
        val book = bookSession.book ?: return
        val currentIdx = bookSession.chapterIndex
        val limit = ReadConfig.audioPreDownloadNum
        
        try {
            for (i in 1..limit) {
                currentCoroutineContext().ensureActive()
                val targetIndex = currentIdx + i
                val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, targetIndex) ?: break

                val (chapterTitle, preDownloadList) =
                    getPreDownloadChapter(book, chapter) ?: continue

                preDownloadList.forEach { content ->
                    currentCoroutineContext().ensureActive()
                    val fileName = md5SpeakFileName(content, chapterTitle)
                    
                    val speakText = content.readAloudSpeechText()
                    val dataSourceFactory = createDataSourceFactory(httpTts, speakText)
                    val downloader = createDownloader(dataSourceFactory, fileName)
                    downloaderChannel.send(downloader)
                }
            }
        } catch (e: Exception) {
            AppLog.put("听书流式预下载异常: ${e.localizedMessage}", e)
        }
    }

    private fun createDataSourceFactory(
        httpTts: HttpTTS,
        speakText: String
    ): CacheDataSource.Factory {
        val generation = queueGeneration
        val upstreamFactory = DataSource.Factory {
            InputStreamDataSource {
                if (speakText.isEmpty()) {
                    null
                } else {
                    kotlin.runCatching {
                        runBlocking(lifecycleScope.coroutineContext[Job]!!) {
                            getSpeakStream(httpTts, speakText)
                        }
                    }.onFailure {
                        when (it) {
                            is InterruptedException,
                            is CancellationException -> Unit

                            else -> lifecycleScope.launch(Main) {
                                if (generation == queueGeneration && isRun && isPlaybackCurrent) pauseReadAloud()
                            }
                        }
                    }.getOrThrow()
                } ?: resources.openRawResource(R.raw.silent_sound)
            }
        }
        val factory = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setCacheWriteDataSinkFactory(cacheDataSinkFactory)
        return factory
    }

    private fun createDownloader(factory: CacheDataSource.Factory, fileName: String): Downloader {
        val uri = fileName.toUri()
        val request = DownloadRequest.Builder(fileName, uri).build()
        return DefaultDownloaderFactory(factory, okHttpClient.dispatcher.executorService)
            .createDownloader(request)
    }

    private fun createMediaSource(factory: DataSource.Factory, fileName: String, generation: Long): MediaSource {
        return DefaultMediaSourceFactory(this)
            .setDataSourceFactory(factory)
            .setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
            .createMediaSource(MediaItem.Builder().setUri(fileName).setMediaId(generation.toString()).build())
    }

    private suspend fun getSpeakStream(
        httpTts: HttpTTS,
        speakText: String
    ): InputStream? {
        while (true) {
            try {
                val analyzeUrl = AnalyzeUrl(
                    httpTts.url,
                    speakText = speakText,
                    speakSpeed = speechRate,
                    source = httpTts,
                    readTimeout = 300 * 1000L,
                    coroutineContext = currentCoroutineContext()
                )
                var response = analyzeUrl.getResponseAwait()
                currentCoroutineContext().ensureActive()
                val checkJs = httpTts.loginCheckJs
                if (checkJs?.isNotBlank() == true) {
                    response = analyzeUrl.evalJS(checkJs, response) as Response
                }
                response.headers["Content-Type"]?.let { contentType ->
                    val contentType = contentType.substringBefore(";")
                    val ct = httpTts.contentType
                    if (contentType == "application/json" || contentType.startsWith("text/")) {
                        throw NoStackTraceException(response.body.string())
                    } else if (ct?.isNotBlank() == true) {
                        if (!contentType.matches(ct.toRegex())) {
                            throw NoStackTraceException(
                                "TTS服务器返回错误：" + response.body.string()
                            )
                        }
                    }
                }
                currentCoroutineContext().ensureActive()
                response.body.byteStream().let { stream ->
                    downloadErrorNo = 0
                    return stream
                }
            } catch (e: Exception) {
                when (e) {
                    is CancellationException -> throw e
                    is ScriptException, is WrappedException -> {
                        AppLog.put("js错误\n${e.localizedMessage}", e, true)
                        e.printOnDebug()
                        throw e
                    }

                    is SocketTimeoutException, is ConnectException -> {
                        downloadErrorNo++
                        if (downloadErrorNo > 5) {
                            val msg = "tts超时或连接错误超过5次\n${e.localizedMessage}"
                            AppLog.put(msg, e, true)
                            throw e
                        }
                    }

                    else -> {
                        downloadErrorNo++
                        val msg = "tts下载错误\n${e.localizedMessage}"
                        AppLog.put(msg, e)
                        e.printOnDebug()
                        if (downloadErrorNo > 5) {
                            val msg1 = "TTS服务器连续5次错误，已暂停阅读。"
                            AppLog.put(msg1, e, true)
                            throw e
                        } else {
                            AppLog.put("TTS下载音频出错，使用无声音频代替。\n朗读文本：$speakText")
                            break
                        }
                    }
                }
            }
        }
        return null
    }

    /**
     * 生成音频文件名
     */
    /**
     * 音频缓存文件名：章标题 + 语音配置 + 文本的 MD5。章标题两侧必须同源
     * （播放侧 readAloudChapterTitle / 预下载侧 chapter.title，均为 DB chapter.title），
     * 否则预下载永不命中——此前 Compose 门控下播放侧 textChapter 为 null 退化成 MD5("")。
     */
    private fun md5SpeakFileName(content: String, chapterTitle: String? = readAloudChapterTitle.ifEmpty { null }): String {
        val titleToUse = chapterTitle ?: ""
        return MD5Utils.md5Encode16(titleToUse) + "_" +
                MD5Utils.md5Encode16("${ReadAloud.httpTTS?.url}-|-$speechRate-|-$content")
    }

    private fun createSilentSound(fileName: String) {
        val file = createSpeakFile(fileName)
        file.writeBytes(resources.openRawResource(R.raw.silent_sound).readBytes())
    }

    private fun hasSpeakFile(name: String): Boolean {
        val file = File("${ttsFolderPath}$name.mp3")
        // 残缺文件（0 字节）不算命中：上一次写盘中断留下的空文件会让整段永久跳过重合成，
        // 之后每次都拿损坏缓存去播放（上游 b866e2511f20 的原子写入配套语义）。
        return file.exists() && file.length() > 0
    }

    private fun getSpeakFileAsMd5(name: String): File {
        return File("${ttsFolderPath}$name.mp3")
    }

    private fun createSpeakFile(name: String): File {
        return FileUtils.createFileIfNotExist("${ttsFolderPath}$name.mp3")
    }

    private fun createSpeakFile(name: String, inputStream: InputStream) {
        // 上游 b866e2511f20：先写 .part，成功后原子改名。中途失败或协程取消只留下临时文件，
        // 不会让残缺音频变成"缓存命中"，否则后续永久跳过重新合成。
        val target = File("${ttsFolderPath}$name.mp3")
        val part = File("${ttsFolderPath}$name.mp3.part")
        try {
            part.outputStream().use { out ->
                inputStream.use {
                    it.copyTo(out)
                }
            }
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
        } catch (e: Throwable) {
            part.delete()
            throw e
        }
    }

    /**
     * 即听即焚（保留时间 0）的残留清扫，只在服务起手时跑。
     * 保留一段时间的模式不在这里动手，避免把当前章的缓存在开播前删掉、逼出整章重复合成。
     */
    private fun sweepBurnAfterReadLeftovers() {
        if (ReadConfig.audioCacheCleanTime > 0) return
        FileUtils.listDirsAndFiles(ttsFolderPath)?.forEach {
            FileUtils.delete(it.absolutePath)
        }
    }

    /**
     * 移除缓存文件
     * 如果时间设置为0，则不再保护当前章节，退出即全删。
     */
    private fun removeCacheFile() {
        val keepTime = ReadConfig.audioCacheCleanTime
        // 只有当时间大于0时，才需要保护当前章节。如果为0，说明用户想彻底不留缓存。
        val protectCurrentChapter = keepTime > 0
        // Compose 门控下 textChapter 为 null：回落当前朗读章原始标题，否则保护前缀
        // 退化成 MD5("") 会把当前章缓存一并删掉
        val titleMd5 = if (protectCurrentChapter) {
            MD5Utils.md5Encode16(readAloudChapterTitle.ifEmpty { null } ?: "")
        } else ""

        FileUtils.listDirsAndFiles(ttsFolderPath)?.forEach {
            val isSilentSound = it.length() == 2160L

            // 判断逻辑：
            // 1. 如果是无声文件 -> 删
            // 2. 如果保留时间设为0 -> 删 (不管是不是当前章节)
            // 3. 如果保留时间>0 -> 保护当前章节，且只删过期的
            val shouldDelete = if (keepTime == 0L) {
                // 模式：即听即焚 (保留时间0)
                true
            } else {
                // 模式：保留一段时间
                // 条件：(不是当前章节) 且 (时间过期了)
                !it.name.startsWith(titleMd5) && (System.currentTimeMillis() - it.lastModified() > keepTime)
            }

            if (shouldDelete || isSilentSound) {
                FileUtils.delete(it.absolutePath)
            }
        }
    }


    override fun pauseReadAloud(abandonFocus: Boolean) {
        super.pauseReadAloud(abandonFocus)
        kotlin.runCatching {
            playIndexJob?.cancel()
            exoPlayer.pause()
        }
    }

    override fun resumeReadAloud() {
        super.resumeReadAloud()
        if (isPreparing) return
        if (!isPlaybackCurrent || contentList.isEmpty()) {
            preparePlayback()
            return
        }
        kotlin.runCatching {
            if (pageChanged) {
                play()
            } else {
                exoPlayer.play()
                upPlayPos()
            }
        }
    }

    private fun upPlayPos() {
        playIndexJob?.cancel()
        // C4 桥：句级进度游标写 durChapterPos（Compose State）——画布跟随 + 进度持久化
        if (composeParagraphPositions.getOrNull(nowSpeak) == null) return
        playIndexJob = lifecycleScope.launch {
            upTtsProgress(readAloudNumber + 1)
            if (exoPlayer.duration <= 0) {
                return@launch
            }
            val speakTextLength = contentList[nowSpeak].length
            if (speakTextLength <= 0) {
                return@launch
            }
            val sleep = exoPlayer.duration / speakTextLength
            val start = speakTextLength * exoPlayer.currentPosition / exoPlayer.duration
            for (i in start..contentList[nowSpeak].length) {
                upComposeReadAloudPosFor(nowSpeak, i.toInt())
                upTtsProgress(readAloudNumber + i.toInt())
                delay(sleep)
            }
        }
    }

    /**
     * 更新朗读速度
     */
    override fun upSpeechRate(reset: Boolean) {
        downloadTask?.cancel()
        exoPlayer.stop()
        speechRate = currentHttpSpeechRate()
        if (ReadConfig.streamReadAloudAudio) {
            downloadAndPlayAudiosStream()
        } else {
            downloadAndPlayAudios()
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        super.onPlaybackStateChanged(playbackState)
        if (!isRun || isPreparing || !isPlaybackCurrent ||
            exoPlayer.currentMediaItem?.mediaId != queueGeneration.toString()) return
        when (playbackState) {
            Player.STATE_IDLE -> {
                // 空闲
            }

            Player.STATE_BUFFERING -> {
                // 缓冲中
            }

            Player.STATE_READY -> {
                // 准备好
                if (pause) return
                applyActiveVoiceEffect()
                exoPlayer.play()
                upPlayPos()
            }

            Player.STATE_ENDED -> {
                // 结束
                playErrorNo = 0
                updateNextPos()
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
            }
        }
    }

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        if (!isRun || isPreparing || !isPlaybackCurrent) return
        when (reason) {
            Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED -> {
                if (!timeline.isEmpty && exoPlayer.playbackState == Player.STATE_IDLE) {
                    exoPlayer.prepare()
                }
            }

            else -> {}
        }
    }

    override fun onAudioSessionIdChanged(audioSessionId: Int) {
        voiceEffectAudio.attach(audioSessionId)
    }

    private fun applyActiveVoiceEffect() {
        Coroutine.async { VoiceEffectStore.refresh() }
        val preset = VoiceEffectStore.activePreset()
        exoPlayer.playbackParameters = VoiceEffectAudio.parameters(
            preset = preset,
            baseSpeed = 1f,
            maxSpeed = PlaybackSpeedLimits.EXOPLAYER_MAX,
        )
        voiceEffectAudio.attach(exoPlayer.audioSessionId)
        voiceEffectAudio.apply(preset)
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (!isRun || isPreparing || !isPlaybackCurrent || mediaItem?.mediaId != queueGeneration.toString()) return
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) return
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
            playErrorNo = 0
        }
        applyActiveVoiceEffect()
        updateNextPos()
        upPlayPos()
        upMediaMetadata(showContent = true)
    }

    override fun onPlayerError(error: PlaybackException) {
        super.onPlayerError(error)
        if (!isRun || isPreparing || !isPlaybackCurrent) return
        AppLog.put("朗读错误\n${contentList.getOrNull(nowSpeak).orEmpty()}", error)
        deleteCurrentSpeakFile()
        playErrorNo++
        if (playErrorNo >= 5) {
        toastOnUi(
            getString(
                R.string.ui_msg_read_aloud_repeated_error,
                error.localizedMessage ?: getString(R.string.unknown_error),
            )
        )
            AppLog.put("朗读连续5次错误, 最后一次错误代码(${error.localizedMessage})", error)
            pauseReadAloud()
        } else {
            if (exoPlayer.hasNextMediaItem()) {
                exoPlayer.seekToNextMediaItem()
                exoPlayer.prepare()
            } else {
                exoPlayer.clearMediaItems()
                updateNextPos(natural = false)
            }
        }
    }

    private fun deleteCurrentSpeakFile() {
        if (ReadConfig.streamReadAloudAudio) {
            return
        }
        val mediaItem = exoPlayer.currentMediaItem ?: return
        val filePath = mediaItem.localConfiguration!!.uri.path!!
        File(filePath).delete()
    }

    override fun aloudServicePendingIntent(actionStr: String): PendingIntent? {
        return servicePendingIntent<HttpReadAloudService>(actionStr)
    }

    class CustomLoadErrorHandlingPolicy : DefaultLoadErrorHandlingPolicy(0) {
        override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            return C.TIME_UNSET
        }
    }

}

