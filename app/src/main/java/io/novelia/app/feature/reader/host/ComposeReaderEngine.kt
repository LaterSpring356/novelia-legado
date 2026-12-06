package io.novelia.app.feature.reader.host

import io.novelia.app.data.appDb
import io.novelia.app.data.novelia.NOVELIA_SECONDARY_MARK
import io.novelia.app.data.entities.Book
import io.novelia.app.feature.reader.core.model.ReaderElement
import io.novelia.app.feature.reader.core.model.ReaderPage
import io.novelia.app.feature.reader.core.model.ReaderPageId
import io.novelia.app.feature.reader.core.model.ReaderPageWindow
import io.novelia.app.feature.reader.core.model.ReaderPadding
import io.novelia.app.feature.reader.core.model.ReaderRect
import io.novelia.app.feature.reader.core.settings.ReaderSettingsSnapshot
import io.novelia.app.feature.reader.core.source.ReaderChapterSourceParser
import io.novelia.app.feature.reader.platform.ReaderChapterLayoutIdentity
import io.novelia.app.feature.reader.platform.ReaderChapterPaginationResult
import io.novelia.app.feature.reader.platform.ReaderChapterPaginator
import io.novelia.app.feature.reader.platform.ReaderPaginationStyleResolver
import io.novelia.app.help.book.BookHelp
import io.novelia.app.feature.reader.platform.ReaderPageDecorationResolver
import io.novelia.app.help.book.ContentProcessor
import io.novelia.app.help.book.isEpub
import io.novelia.app.model.CacheBook
import io.novelia.app.model.ComposeReadAloudData
import io.novelia.app.model.ComposeReadAloudParagraph
import io.novelia.app.feature.reader.core.navigation.ReaderChapterPaginationSnapshot
import io.novelia.app.feature.reader.core.navigation.ReaderPageNavigator
import io.novelia.app.model.ReadBook
import io.novelia.app.ui.book.read.ReaderLayoutMode
import io.novelia.performance.PreloadPolicy
import io.novelia.performance.DevicePerformanceTier
import io.novelia.performance.PreloadEnvironment
import io.novelia.performance.PreloadMode
import io.novelia.performance.PreloadPolicyResolver
import kotlinx.coroutines.Dispatchers
import android.text.Layout
import android.text.StaticLayout
import io.novelia.app.utils.dpToPx
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// 正文下载失败时 downloadAwait 返回的错误字符串前缀（CacheBookModel.kt:579/609）
// 与"download canceled"(:604)——判别后映射为 null，防止错误串被当正文分页
private const val CONTENT_ERROR_PREFIX = "获取正文失败"

/**
 * 专项 C2b Compose 阅读器宿主引擎：把「真实内容链 + 桥分页 + 窗口状态机」组装成
 * canvas 可消费的 [ReaderPageWindow]，并持有翻页指针 [NoveliaReaderWindow]。
 *
 * 与 View 路径分工：本引擎只负责「翻页窗口」这一渲染面；菜单/选区/书签/听书等宿主
 * 能力仍由既有 ReadBookViewModel/Controller 承担（C3 逐项回挂）。内容获取走公开链
 * （`BookHelp.getContent` 命中缓存，未命中经 `CacheBook.getOrCreate().downloadAwait`
 * 下载），不依赖 View 排版路径（`loadContentAwait` 会驱动 ReadView，故不用）。
 *
 * 章节分页结果按章缓存；视口/避让内边距/配置变化时引擎重建。翻页后把位置写回 [ReadBook]
 * （durChapterIndex/durChapterPos + saveRead），保证退出续读与听书定位一致。
 *
 * [contentPadding] 是系统栏/刘海避让内边距（上游 `viewport.contentPadding`，由
 * [io.novelia.app.ui.book.read.ReaderContentAvoidancePolicy] 产出）：它参与排版几何，
 * 因此必须在引擎身份（宿主的 remember 键）里——变化即整窗作废重排（上游 environmentKey
 * 的等价物）。
 */
class ComposeReaderEngine(
    private val book: Book,
    private val viewportWidthPx: Int,
    private val viewportHeightPx: Int,
    private val contentPadding: ReaderPadding = ReaderPadding(),
    private val layoutMode: ReaderLayoutMode = ReaderLayoutMode.PAGED,
    settings: ReaderSettingsSnapshot,
    private val preloadPolicy: PreloadPolicy = PreloadPolicyResolver.resolve(
        mode = PreloadMode.BALANCED,
        environment = PreloadEnvironment(
            tier = DevicePerformanceTier.STANDARD,
            meteredNetwork = false,
            powerSaveMode = false,
        ),
        allowMeteredNetworkPrefetch = false,
    ),
) {
    private var settingsSnapshot: ReaderSettingsSnapshot = settings

    /** Latest app-boundary snapshot consumed by pagination and decoration. */
    internal val settings: ReaderSettingsSnapshot get() = settingsSnapshot

    /** Replace the immutable app-boundary snapshot before a forced style refresh. */
    internal fun updateSettings(updated: ReaderSettingsSnapshot) {
        settingsSnapshot = updated
    }

    private val pagesByChapter = mutableMapOf<Int, List<ReaderPage>>()
    // 章节身份表（上游 5e317d7a79/07be19e274 的意图移植）：缓存页时记录排版依据
    // （正文哈希 + 替换净化开关 + 标题），命中缓存先校验 identity，替换规则重载 /
    // 内容刷新后旧页自动失效，不再把按旧正文排出的页当成本章的页。
    private val identitiesByChapter = mutableMapOf<Int, ReaderChapterLayoutIdentity>()
    private val readAloudByChapter = mutableMapOf<Int, ComposeReadAloudData>()

    /** 各章内容便宜指纹（文件戳+规则签名+标题）：命中路径免去全量 identity 校验。 */
    private val contentStampByChapter = mutableMapOf<Int, Long>()
    private val streamingChapters = mutableSetOf<Int>()
    private val mutex = Mutex()
    private val bootstrapMutex = Mutex()
    private var chapterCount = 0
    private var host: NoveliaReaderWindow? = null

    /** 逐页流出回调：起始章排版期间每成型一页推送一次窗口（C5-P2 步骤 2）。 */
    var onStreamPage: ((ReaderPageWindow) -> Unit)? = null

    /** 当前窗口（canvas 每帧读取）。 */
    fun window(): ReaderPageWindow = host?.window() ?: ReaderPageWindow()

    /** 首次装配：起始章走流式分页（每成型一页即推送窗口，长章开章不等全章）。 */
    suspend fun bootstrap(): ReaderPageWindow? = bootstrapMutex.withLock {
        host?.let { h -> if (h.current() != null) return@withLock h.window() }
        bootstrapLocked()
    }

    private suspend fun bootstrapLocked(): ReaderPageWindow? {
        if (viewportWidthPx <= 0 || viewportHeightPx <= 0) return null
        // 换书窗口守卫：单例已被新书接管（或尚未就绪）时拒绝以旧书身份分页——
        // 防止残留旧书正文，也防止 persistPosition/saveRead 把旧书位置写进新书进度
        if (ReadBook.book?.bookUrl != book.bookUrl) return null
        chapterCount = withIo { appDb.bookChapterDao.getChapterCount(book.bookUrl) }
        if (chapterCount == 0) {
            // 目录晚于首帧（发现页未入架书）的正常竞态：等 chapterSize 变化后由宿主重跑
            io.novelia.app.constant.AppLog.put("Compose bootstrap：目录未就绪 url=${book.bookUrl}")
            return null
        }
        val chapter = ReadBook.durChapterIndex.coerceIn(0, chapterCount - 1)
        val h = NoveliaReaderWindow(pagesByChapter, chapterCount, chapter, 0)
        host = h
        val pages = ensureChapterStreaming(chapter, h) ?: return null
        ensureAdjacent(h)
        h.pageIndex = startPage(pages)
        persistPosition(h)
        return h.window()
    }

    /**
     * 同步推进翻页指针并返回窗口（canvas onNextPage/onPreviousPage 契约要求同步返回新窗口）。
     * 跨入未分页章时窗口 current 为 null，随后经 [settle] 补分页刷新。全书边界返回 null。
     */
    fun turnSync(next: Boolean): ReaderPageWindow? {
        val h = host ?: return null
        // 流式分页中：拒绝越过当前章已成型页的末尾（对照上游「拒绝越过还没成型的页」），
        // 防止流式期间提前跨入下一章；流完成后自动放行
        if (next && h.chapterIndex in streamingChapters) {
            val streamedCount = pagesByChapter[h.chapterIndex]?.size ?: 0
            if (h.pageIndex + 1 >= streamedCount) return null
        }
        // 跨入未装载章（占位窗口）后拒绝继续翻页：settle 补分页完成前再翻会把指针
        // 推过该章（连点两次无声跳整章）。settle 完成后窗口补全自然放行
        if (h.pendingLoadChapter != null) return null
        val before = h.window()
        val turned = (if (next) h.turnNext() else h.turnPrevious()) ?: return null
        persistPosition(h, pageChanged = true)
        if (turned.current != null) return turned

        // Keep the old chapter attached to the loading page while the adjacent chapter is
        // paginated. Returning an empty window makes the scroll surface replace both chapters
        // with a full-screen loading state, which reads as a jump instead of a continuous turn.
        val loadingPage = messagePage(
            message = splitties.init.appCtx.getString(io.novelia.app.R.string.data_loading),
            chapterTitle = ReadBook.composeChapterTitle,
            time = "",
            batteryPercent = 0,
            chapterPageCount = 1,
        ) ?: return turned
        return if (next) {
            ReaderPageWindow(previous = before.current, current = loadingPage, next = null)
        } else {
            ReaderPageWindow(previous = null, current = loadingPage, next = before.current)
        }
    }

    /** 动画前过闸：查询当前是否可以翻到下一页（流式/占位守卫，不实际翻页）*/
    fun canTurnNextNow(): Boolean {
        val h = host ?: return false
        if (h.chapterIndex in streamingChapters) {
            val streamedCount = pagesByChapter[h.chapterIndex]?.size ?: 0
            if (h.pageIndex + 1 >= streamedCount) return false
        }
        if (h.pendingLoadChapter != null) return false
        return h.canTurnNext()
    }

    /** 动画前过闸：查询当前是否可以翻到上一页（占位守卫，不实际翻页）*/
    fun canTurnPreviousNow(): Boolean {
        val h = host ?: return false
        if (h.pendingLoadChapter != null) return false
        return h.canTurnPrevious()
    }

    /** 邻章补分页后刷新窗口（翻页后异步稳定；跨章占位窗口的收口）。 */
    suspend fun settle(): ReaderPageWindow? {
        val h = host ?: return null
        h.pendingLoadChapter?.let { ensureChapter(it) }
        ensureAdjacent(h)
        return h.window()
    }

    /**
     * 内容刷新（替换规则变更/刷新本章/去重标题切换，经 UpContent 效果触发）：
     * 逐章比对 identity，排版依据变了的章（含所有邻章）失效重排；尽量保持阅读位置。
     * 若 ReadBook.durChapterIndex 已被外部改变（目录跳章/SeekToChapter），先跟随跳章——
     * 新章不在缓存中，jumpTo 会触发全新分页。
     *
     * [force] = true 时无视 identity 全量失效缓存页（排版/样式类配置变更：字号/行距/
     * 字体/边距/翻页动画等不进 identity，普通 identity 校验永远命中缓存），重排后按
     * durChapterPos 重新落页保持阅读位置。
     */
    suspend fun followAndRefresh(force: Boolean = false): ReaderPageWindow? {
        // 同 bootstrap：引擎尚绑旧书而单例已换新书时（换书窗口的 UpContent 竞态），
        // 拒绝把新书的章索引强套在旧书上分页
        if (ReadBook.book?.bookUrl != book.bookUrl) return null
        val h = host ?: return null
        if (ReadBook.durChapterIndex != h.chapterIndex) {
            return jumpTo(ReadBook.durChapterIndex, ReadBook.durChapterPos)
        }
        if (force) {
            mutex.withLock {
                pagesByChapter.clear()
                identitiesByChapter.clear()
                streamingChapters.clear()
                // readAloudByChapter 是内容派生数据且远章仍需朗读，不清
            }
        } else {
            invalidateStaleChapters()
        }
        val pages = ensureChapter(h.chapterIndex) ?: return h.window()
        h.pageIndex = if (force) {
            // 样式变了页几何全变，页序号无意义：按当前章内字符位置重新落页
            startPageIn(pages, ReadBook.durChapterPos)
        } else {
            h.pageIndex.coerceIn(0, pages.size - 1)
        }
        ensureAdjacent(h)
        // 朗读跟随运行中不回写：保持服务游标精度（页起点覆盖会抖动进度/书签落点）
        persistPosition(
            h,
            writeDurChapterPos = !ReadBook.isCurrentBookReadAloud ||
                    !ReadBook.readAloudFollowing,
        )
        return h.window()
    }

    /** 逐章校验 identity：正文/净化开关/标题变了的章清除缓存页与流出状态（对齐上游 07be19e274）。 */
    private suspend fun invalidateStaleChapters() {
        mutex.withLock {
            val stale = pagesByChapter.keys.filter { index ->
                val cached = identitiesByChapter[index] ?: return@filter true
                cached != buildLayoutIdentity(index)
            }
            stale.forEach { index ->
                pagesByChapter.remove(index)
                identitiesByChapter.remove(index)
                streamingChapters.remove(index)
                readAloudByChapter.remove(index)
                ReadBook.composeReadAloudDataByChapter.remove(index)
            }
        }
    }

    /** 章节身份：正文哈希 + 呈现参数，用来判断"这一章的排版依据是否变了"。 */
    private suspend fun buildLayoutIdentity(index: Int): ReaderChapterLayoutIdentity? {
        val chapter = withIo { appDb.bookChapterDao.getChapter(book.bookUrl, index) } ?: return null
        val processor = ContentProcessor.get(book.name, book.origin)
        val raw = withIo { BookHelp.getContent(book, chapter) } ?: return null
        val processed = processor.getContent(book, chapter, raw, includeTitle = false)
        return ReaderChapterLayoutIdentity(
            chapterIndex = index,
            chapterUrl = chapter.url,
            chapterBaseUrl = chapter.baseUrl,
            // 与 paginateChapter 的标题同源：语言模式切换会改双语标题组装，需触发重排
            displayTitle = ReadBook.noveliaDisplayTitle(book, chapter, processor),
            isVolume = chapter.isVolume,
            contentHash = processed.textList.hashCode(),
            contentProcessesHash = book.getUseReplaceRule().hashCode(),
            sourceHash = 0,
            bookUrl = book.bookUrl,
            bookOrigin = book.origin,
        )
    }

    /** 前进/后退翻页（同步推进 + 异步补邻章分页）；全书边界返回 null（指针不动）。 */
    suspend fun turn(next: Boolean): ReaderPageWindow? {
        val turned = turnSync(next) ?: return null
        settle()?.let { if (it.current != null) return it }
        return turned
    }

    /** 跳章（绝对索引），供菜单/音量键与 tap 动作复用。 */
    suspend fun jumpChapter(index: Int): ReaderPageWindow? {
        val h = host ?: return null
        val target = index.coerceIn(0, (chapterCount - 1).coerceAtLeast(0))
        if (ensureChapter(target) == null) return null
        h.chapterIndex = target
        h.pageIndex = 0
        ensureAdjacent(h)
        persistPosition(h, pageChanged = true)
        return h.window()
    }

    /**
     * 跳到指定章内字符位置（全文搜索命中导航，C5-P2 步骤 2）：定位包含该位置的页
     * （与 [startPage] 同法），必要时跨章。命中不存在（章未装载失败/位置越界）返回 null。
     */
    suspend fun jumpTo(chapterIndex: Int, charPos: Int): ReaderPageWindow? {
        val h = host ?: return null
        val target = chapterIndex.coerceIn(0, (chapterCount - 1).coerceAtLeast(0))
        val pages = ensureChapter(target) ?: return null
        var best = 0
        pages.forEachIndexed { index, page ->
            val first = page.elements.mapNotNull { it.chapterPositionOrNull() }.minOrNull()
            if (first != null && first <= charPos) best = index
        }
        h.chapterIndex = target
        h.pageIndex = best
        ensureAdjacent(h)
        // Preserve the caller-provided character anchor (search hit / restored visible text).
        persistPosition(h, pageChanged = true, writeDurChapterPos = false)
        return h.window()
    }

    val hasNextChapter: Boolean get() = (host?.chapterIndex ?: 0) + 1 < chapterCount
    val hasPreviousChapter: Boolean get() = (host?.chapterIndex ?: 0) > 0

    /** 当前窗口章 index（宿主未就绪为 -1）；位置跟随判定「跨入了未分页章」用。 */
    val currentChapterIndex: Int get() = host?.chapterIndex ?: -1

    /**
     * 章内容的便宜指纹：内容文件戳 + 替换规则签名 + 排版标题（语言模式变化会改标题）。
     * -1 = 章行缺失。与全量 identity 语义等价的前置守卫：指纹未变则 identity 必不变
     * （正文内容由文件与规则决定性地生成）。
     */
    private suspend fun cheapContentStamp(index: Int): Long {
        val chapter = withIo { appDb.bookChapterDao.getChapter(book.bookUrl, index) }
            ?: return -1L
        val processor = ContentProcessor.get(book.name, book.origin)
        var h = withIo { BookHelp.contentStamp(book, chapter) }
        h = 31 * h + processor.contentRulesSignature()
        h = 31 * h + book.getUseReplaceRule().hashCode()
        h = 31 * h + settings.chineseConverterType
        h = 31 * h + settings.bookConfig.titleMode
        h = 31 * h + ReadBook.noveliaDisplayTitle(book, chapter, processor).hashCode()
        return h
    }

    /**
     * 目录更新后同步章节数：chapterCount 只在 bootstrap 抓取，作者更新/换源后旧值会把
     * 翻页与跳章钳在旧末章（jumpChapter/jumpTo 的 coerceIn）、并把旧值反向污染
     * ReadBook.chapterSize。由宿主在 upToc/onChapterListUpdated/换源后调用。
     * 返回 true 表示章节数确实变了（宿主可据此刷新窗口）。
     */
    suspend fun refreshChapterCount(): Boolean {
        val next = withIo { appDb.bookChapterDao.getChapterCount(book.bookUrl) }
        val changed = next != chapterCount
        if (next > chapterCount) {
            // 只增不减：目录被清空（0）时不能把进行中的阅读打回无书状态
            chapterCount = next
            host?.let { it.chapterCount = next }
        }
        return changed
    }

    /**
     * 居中消息页（移植上游 centeredReaderMessagePage）：页高取内容区高度、StaticLayout
     * 折行后逐行水平居中、整块内容区垂直居中，滚动模式堆叠高度与普通页一致——由画布按
     * 普通页渲染（chrome 保留），对照旧 View TextPage.format 的 isMsgPage 分支。
     */
    fun messagePage(
        message: String,
        chapterTitle: String,
        time: String,
        batteryPercent: Int,
        chapterPageCount: Int,
    ): ReaderPage? {
        if (viewportWidthPx <= 0 || viewportHeightPx <= 0) return null
        val paginationStyle = ReaderPaginationStyleResolver.create(settings)
        // 正文区内边距 = 排版边距 + 页眉/页脚带高 + 系统栏/刘海避让量：与分页器
        // （ReaderChapterPaginator 的 paddingX + contentPaddingX + headerExtentPx）
        // 同一算法，消息页与普通页几何一致（上游 centeredReaderMessagePage 取
        // viewport.contentPadding 的等价物；本分支正文区原点另含 ReadBookConfig 排版边距）。
        val padL = settings.bookConfig.paddingLeft.dpToPx() + contentPadding.left
        val padT = settings.bookConfig.paddingTop.dpToPx() +
            ReaderPageDecorationResolver.headerExtentPx(settings) + contentPadding.top
        val padR = settings.bookConfig.paddingRight.dpToPx() + contentPadding.right
        val padB = settings.bookConfig.paddingBottom.dpToPx() +
            ReaderPageDecorationResolver.footerExtentPx(settings, contentPadding.bottom)
        val contentTop = padT.toFloat()
        val contentBottom = viewportHeightPx - padB
        if (contentBottom - contentTop <= 0f) return null
        val contentWidth = (viewportWidthPx - padL - padR).coerceAtLeast(1)
        val layout = StaticLayout.Builder
            .obtain(message, 0, message.length, paginationStyle.bodyPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1f)
            .setIncludePad(false)
            .build()
        val blockTop = contentTop + ((contentBottom - contentTop - layout.height) / 2f).coerceAtLeast(0f)
        val lineBox = paginationStyle.bodyTextHeightPx
        val elements = (0 until layout.lineCount).map { lineIndex ->
            val lineTop = blockTop + layout.getLineTop(lineIndex)
            val lineWidth = layout.getLineMax(lineIndex)
            val x = padL + ((contentWidth - lineWidth) / 2f).coerceAtLeast(0f)
            ReaderElement.Text(
                bounds = ReaderRect(x, lineTop, x + lineWidth, lineTop + lineBox),
                baselinePx = blockTop + layout.getLineBaseline(lineIndex),
                value = message.substring(layout.getLineStart(lineIndex), layout.getLineEnd(lineIndex)),
                style = paginationStyle.bodyStyle,
                selected = false,
                emphasized = true,
                chapterPosition = 0,
            )
        }
        val page = ReaderPage(
            id = ReaderPageId(ReadBook.durChapterIndex, 0),
            chapterTitle = chapterTitle,
            text = message,
            widthPx = viewportWidthPx,
            heightPx = viewportHeightPx,
            contentTopPx = contentTop,
            contentBottomPx = contentBottom,
            elements = elements,
            revision = 1L,
            scrollExtentPx = contentBottom - contentTop,
            isPlaceholder = true,
            contentLeftPx = padL.toFloat(),
            contentRightPx = (viewportWidthPx - padR).toFloat(),
        )
        // 消息页/占位页即普通 TextPage：页眉页脚、页码照常，须生成 decoration，
        // 否则画布只画空 decoration → 这些页的 chrome 整体消失。
        // contentPadding* 是系统栏避让内边距（上游取 viewport.contentPadding），
        // 不是 padL/padT/padR/padB 这类正文区原点；误传会让页眉页脚整体偏移。
        return page.copy(
            decoration = ReaderPageDecorationResolver.create(
                settings = settings,
                bookName = book.name,
                chapterCount = chapterCount,
                page = page,
                chapterPageCount = chapterPageCount,
                time = time,
                batteryPercent = batteryPercent,
                hasBookmark = false,
                contentPaddingLeftPx = contentPadding.left,
                contentPaddingTopPx = contentPadding.top,
                contentPaddingRightPx = contentPadding.right,
                contentPaddingBottomPx = contentPadding.bottom,
            ),
        )
    }

    /** 指定章已成型页数：宿主 decoration 的 chapterPageCount 输入（页脚进度行）。 */
    /**
     * 窗口内已成型的章分页快照（全书页码「逐章精确」的输入）。
     * 跳过流式半成品章与纯占位页：它们不是分页结果，当成整章快照会以 pageCount=1 污染估算。
     */
    fun paginationSnapshotsFor(
        chapterIndices: List<Int>,
        generation: Long,
    ): List<ReaderChapterPaginationSnapshot> = chapterIndices.mapNotNull { index ->
        if (index in streamingChapters) return@mapNotNull null
        val pages = pagesByChapter[index].orEmpty()
        if (pages.isEmpty() || pages.all { it.isPlaceholder }) return@mapNotNull null
        val contentEnd = ReaderPageNavigator.pageContext(pages, pages.lastIndex)?.endPosition
            ?: return@mapNotNull null
        ReaderChapterPaginationSnapshot(
            chapterIndex = index,
            pageStarts = pages.map(ReaderPageNavigator::pageStart),
            contentEnd = contentEnd,
            generation = generation,
        )
    }

    fun chapterPageCountOf(chapterIndex: Int): Int =
        pagesByChapter[chapterIndex]?.size ?: 0

    /** 流式补页/重排时保留几何未变页的 layoutRevision：绘制缓存与 remember 键不失效（D4，
     *  对照上游宿主批次落地时的 hasSameGeometryAs 保留）。 */
    private fun preserveLayoutRevisions(
        previous: List<ReaderPage>?,
        fresh: List<ReaderPage>,
    ): List<ReaderPage> {
        val oldById = previous?.associateBy { it.id } ?: return fresh
        return fresh.map { page ->
            oldById[page.id]?.takeIf { page.hasSameGeometryAs(it) }
                ?.let { page.copy(layoutRevision = it.layoutRevision) }
                ?: page
        }
    }

    fun messageWindow(page: ReaderPage): ReaderPageWindow =
        ReaderPageWindow(previous = page, current = page, next = page, nextPlus = page)

    /** 当前页的章内字符范围 [startPos, endPos)（对照 View 的 page.chapterPosition..下一页起点），供滑动书签。 */
    fun currentPageRange(): Pair<Int, Int>? {
        val window = host?.window() ?: return null
        val current = window.current ?: return null
        val start = current.elements.mapNotNull { it.chapterPositionOrNull() }.minOrNull()
            ?: return null
        // 优先用窗口内同章下一页起点作 endPos（精确对齐 View getPage(i+1).chapterPosition）；
        // 跨章的 next 位置会归零不可用，末章末页无下一页——均退回 start+正文长度
        // （对照 View 的 startPos+charSize）。
        val nextStart = window.next
            ?.takeIf { it.id.chapterIndex == current.id.chapterIndex }
            ?.elements?.mapNotNull { it.chapterPositionOrNull() }?.minOrNull()
        val end = nextStart ?: (start + current.text.length.coerceAtLeast(1))
        return start to end.coerceAtLeast(start + 1)
    }

    private fun startPage(pages: List<ReaderPage>): Int {
        val pos = ReadBook.durChapterPos
        var best = 0
        pages.forEachIndexed { index, page ->
            val first = page.elements.minOfOrNull { it.chapterPositionOrNull() ?: Int.MAX_VALUE }
            if (first != null && first <= pos) best = index
        }
        return best
    }

    private suspend fun ensureAdjacent(h: NoveliaReaderWindow) {
        val neighborChapters = preloadPolicy.readerNeighborChapters.coerceAtLeast(0)
        if (neighborChapters >= 1) {
            if (h.chapterIndex > 0) ensureChapter(h.chapterIndex - 1)
            if (h.chapterIndex < chapterCount - 1) ensureChapter(h.chapterIndex + 1)
        }
        // EPUB 滚动模式的第四槽可能跨过“只有一页”的下一章，继续落到下下章首页。
        // 译制模式不预取，避免翻译/双语内容改变后续页数时提前排版无用的原文章。
        if (
            preloadPolicy.readerScrollLookahead >= 1 &&
            prefetchEpubScrollLookahead &&
            h.chapterIndex + 2 < chapterCount
        ) {
            ensureChapter(h.chapterIndex + 2)
        }
    }

    private val prefetchEpubScrollLookahead: Boolean
        get() = book.isEpub && !book.getTranslationMode() && layoutMode == ReaderLayoutMode.SCROLL

    private suspend fun ensureChapter(index: Int): List<ReaderPage>? {
        pagesByChapter[index]?.let { cached ->
            // 命中缓存先校验排版依据是否变化。全量 identity（读入整章正文做哈希）成本
            // O(章长)、文库卷更含 EPUB 重解析——先用便宜指纹（内容文件 mtime+size、
            // 替换规则签名、标题）短路：指纹未变 → 正文/净化/标题必然未变，直接命中
            val stamp = cheapContentStamp(index)
            if (stamp != -1L && contentStampByChapter[index] == stamp) return cached
            val identity = buildLayoutIdentity(index)
            if (identity != null && identitiesByChapter[index] == identity) {
                contentStampByChapter[index] = stamp
                return cached
            }
            if (identity == null && index in identitiesByChapter) return cached
            mutex.withLock {
                identitiesByChapter.remove(index)
                pagesByChapter.remove(index)
                contentStampByChapter.remove(index)
            }
        }
        return mutex.withLock {
            pagesByChapter[index]?.let { return@withLock it }
            val identity = buildLayoutIdentity(index)
            val pages = paginateChapter(index) ?: return@withLock null
            pagesByChapter[index] = preserveLayoutRevisions(pagesByChapter[index], pages)
            identity?.let { identitiesByChapter[index] = it }
            contentStampByChapter[index] = cheapContentStamp(index)
            pages
        }
    }

    /**
     * 起始章流式分页（C5-P2 步骤 2）：[ReaderChapterPaginator.paginate] 的
     * `onPage` 每成型一页即更新缓存并推送窗口（copy-on-write，避免并发读列表）。
     * 流式期间 [streamingChapters] 标记当前章，[turnSync] 拒绝越过已成型页的末尾
     * （对照上游「拒绝越过还没成型的页」），流完成后自动放行。
     */
    private suspend fun ensureChapterStreaming(index: Int, h: NoveliaReaderWindow): List<ReaderPage>? {
        pagesByChapter[index]?.let { cached ->
            val stamp = cheapContentStamp(index)
            if (stamp != -1L && contentStampByChapter[index] == stamp) return cached
            val identity = buildLayoutIdentity(index)
            if (identity != null && identitiesByChapter[index] == identity) {
                contentStampByChapter[index] = stamp
                return cached
            }
            if (identity == null && index in identitiesByChapter) return cached
            mutex.withLock {
                identitiesByChapter.remove(index)
                pagesByChapter.remove(index)
                contentStampByChapter.remove(index)
            }
        }
        return mutex.withLock {
            pagesByChapter[index]?.let { return@withLock it }
            streamingChapters.add(index)
            val identity = buildLayoutIdentity(index)
            try {
                var streamed: List<ReaderPage> = emptyList()
                val pages = paginateChapter(index, onPage = { page ->
                    streamed = streamed + page
                    pagesByChapter[index] = preserveLayoutRevisions(pagesByChapter[index], streamed)
                    onStreamPage?.invoke(h.window())
                }) ?: return@withLock null
                pagesByChapter[index] = preserveLayoutRevisions(pagesByChapter[index], pages)
                identity?.let { identitiesByChapter[index] = it }
                contentStampByChapter[index] = cheapContentStamp(index)
                pages
            } finally {
                streamingChapters.remove(index)
            }
        }
    }

    private suspend fun paginateChapter(
        index: Int,
        onPage: ((ReaderPage) -> Unit)? = null,
    ): List<ReaderPage>? {
        val chapter = withIo { appDb.bookChapterDao.getChapter(book.bookUrl, index) } ?: run {
            io.novelia.app.constant.AppLog.put("Compose分页：章节不存在 chapter=$index url=${book.bookUrl}")
            return null
        }
        val raw = withIo { BookHelp.getContent(book, chapter) }
            ?: CacheBook.getOrCreate(book.bookUrl)?.let { cache ->
                runCatching { cache.downloadAwait(chapter) }
                    .onFailure { io.novelia.app.constant.AppLog.put("Compose分页：正文下载失败 chapter=$index", it) }
                    .getOrNull()
            }
        // 下载失败时 downloadAwait 返回"获取正文失败…"/"download canceled"错误串而非 null，
        // 不判别会被当正文分页。映射为 null 落入 isNullOrBlank → 返回 null → 宿主耐心等待
        if (raw != null && (raw.startsWith(CONTENT_ERROR_PREFIX) || raw == "download canceled")) {
            io.novelia.app.constant.AppLog.put("Compose分页：正文下载失败(错误串) chapter=$index")
            return null
        }
        if (raw.isNullOrBlank()) {
            io.novelia.app.constant.AppLog.put(
                "Compose分页：无正文 chapter=$index rawNull=${raw == null} origin=${book.origin}"
            )
            return null
        }
        val processor = ContentProcessor.get(book.name, book.origin)
        // 标题与旧 View 排版同源（noveliaDisplayTitle）：Novelia 书按语言显示模式组装双语
        // 标题（主行 + NOVELIA_SECONDARY_MARK 辅行）；非 Novelia 书回落 getDisplayTitle。
        // 之前用 chapter.getDisplayTitle 只剩单行主标题，辅行样式与语言设置全部丢失。
        val displayTitle = ReadBook.noveliaDisplayTitle(book, chapter, processor)
        val processed = processor.getContent(book, chapter, raw, includeTitle = false)
        // 分隔章（正文仅章节名对照行，如「前篇」「上篇」卷标）：按空章排版——
        // 章名主辅对照整页居中显示（对齐旧 View emptyContent 居中行为），
        // 不再以正文字号左上呈现
        val nameOnlyContent = processed.textList.isNotEmpty() && processed.textList.all { line ->
            val t = line.replace("　", "").trim()
            t.isEmpty() || displayTitle.replace(NOVELIA_SECONDARY_MARK, "").lines()
                .any { it.replace("　", "").trim() == t }
        }
        val effectiveContent = if (nameOnlyContent) {
            processed.copy(textList = emptyList())
        } else {
            processed
        }
        // 菜单派生数据桥（灾区 C）：curTextChapter 缺席时 syncFromReadBook 的章名/
        // 去重标题开关/替换徽标回落值。只写当前阅读章，邻章预分页不得覆盖。
        if (book.bookUrl == ReadBook.book?.bookUrl && index == ReadBook.durChapterIndex) {
            ReadBook.composeSameTitleRemoved = processed.sameTitleRemoved
            ReadBook.composeEffectiveReplaceCount = processed.effectiveReplaceRules?.size ?: 0
            ReadBook.composeEffectiveReplaceRules =
                processed.effectiveReplaceRules.orEmpty()
            ReadBook.composeRawChapterTitle = chapter.title
        }
        // C4 听书迁移桥：朗读段落改由 parser 空间的 source 块构建（与页面元素/durChapterPos
        // 同一坐标），图文混排/HTML/[newpage] 章不再错位（灾区 A-9）；章末位置供「上一章末尾」定位
        val paginationStyle = ReaderPaginationStyleResolver.create(settings)
        val source = ReaderChapterSourceParser.parse(
            chapterIndex = index,
            title = displayTitle,
            paragraphs = effectiveContent.textList,
            includeTitle = settings.bookConfig.titleMode != 2 || chapter.isVolume || effectiveContent.textList.isEmpty(),
            adaptSpecialStyle = settings.adaptSpecialStyle,
            titleSegmentation = paginationStyle.titleSegmentation,
            secondaryParagraphIndexes = effectiveContent.secondaryParagraphIndexes,
        )
        val readAloud = buildComposeReadAloudParagraphs(source)
        readAloudByChapter[index] = ComposeReadAloudData(index, readAloud)
        // 全章缓存：脱离模式语音章独立取数（服务重建队列按语音章，不锚阅读章）
        if (book.bookUrl == ReadBook.book?.bookUrl) {
            ReadBook.composeChapterEndPositions[index] = source.semanticContent.length
            ReadBook.composeReadAloudDataByChapter[index] = readAloudByChapter[index]!!
        }
        if (book.bookUrl == ReadBook.book?.bookUrl && index == ReadBook.durChapterIndex) {
            // 当前章朗读数据就绪：服务端重载段落表（章末续播/跳章重定位/就绪启动朗读）
            ReadBook.onComposeReadAloudDataReady?.invoke(index)
        }
        val result = ReaderChapterPaginator.paginate(
            book = book,
            chapter = chapter,
            displayTitle = displayTitle,
            content = effectiveContent,
            source = source,
            revision = 1,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            // 系统栏/刘海避让内边距：分页器按上游同法折叠（paddingX + contentPaddingX，
            // 页眉页脚带高不变），并进入 imageAvailableWidthPx / 页 contentTop/Bottom。
            contentPaddingLeftPx = contentPadding.left,
            contentPaddingTopPx = contentPadding.top,
            contentPaddingRightPx = contentPadding.right,
            contentPaddingBottomPx = contentPadding.bottom,
            paginationStyle = paginationStyle,
            settings = settings,
            highlightRules = withIo { appDb.highlightRuleDao.getEnabled() },
            onPage = onPage,
        )
        if (result !is ReaderChapterPaginationResult.Success) {
            // Unsupported 的原因（含被安全包装的异常类名）原先被静默吞掉，白屏无从排查
            io.novelia.app.constant.AppLog.put(
                "Compose分页失败 chapter=$index reason=${(result as? ReaderChapterPaginationResult.Unsupported)?.reason}"
            )
        }
        return (result as? ReaderChapterPaginationResult.Success)?.pages
    }

    private fun persistPosition(
        h: NoveliaReaderWindow,
        pageChanged: Boolean = false,
        writeDurChapterPos: Boolean = true,
    ) {
        if (book.bookUrl != ReadBook.book?.bookUrl) return
        val chapterChanged = ReadBook.durChapterIndex != h.chapterIndex
        // 章级桥数据先写：跨章占位窗口（current 为 null）也不能滞留旧章——朗读门控
        // （composeReadAloudData.chapterIndex == durChapterIndex）依赖它（灾区 A-10）
        ReadBook.durChapterIndex = h.chapterIndex
        ReadBook.chapterSize = chapterCount
        readAloudByChapter[h.chapterIndex]?.let { ReadBook.composeReadAloudData = it }
        val current = h.window().current ?: return
        // durChapterPos = 可见阅读位置。朗读跟随运行中由服务游标写（upComposeReadAloudPosFor，
        // 不经本函数）；手动翻页（turnSync）两模式都写——跟随模式作重启锚点，脱离模式记录
        // 用户页；writeDurChapterPos=false 供朗读跟随中的内容重排（followAndRefresh），
        // 保持朗读游标精度不被页起点覆盖
        if (writeDurChapterPos && (layoutMode != ReaderLayoutMode.SCROLL || chapterChanged)) {
            val pageStart = current.elements.minOfOrNull { it.chapterPositionOrNull() ?: Int.MAX_VALUE }
                ?.takeIf { it != Int.MAX_VALUE } ?: 0
            ReadBook.durChapterPos = pageStart
        } else if (writeDurChapterPos) {
        }
        val menuPageChanged = updateMenuPageState(h)
        ReadBook.saveRead(pageChanged)
        if (pageChanged) {
            ReadBook.onComposePageTurn()
        } else if (menuPageChanged) {
            ReadBook.callBack?.upMenuView()
        }
    }

    private fun updateMenuPageState(h: NoveliaReaderWindow): Boolean {
        if (book.bookUrl != ReadBook.book?.bookUrl) return false
        val current = h.window().current ?: return false
        val previousPageState = ReadBook.composePageState
        // 门控开时 curTextChapter 缺席，durPageIndex 原会恒 0——写入窗口页序号兜底，
        // 菜单进度条/书签 chapterPos 等消费方照常工作（View 路径该值被忽略）。
        ReadBook.composeDurPageIndex = current.id.pageIndex
        val chapterPages = pagesByChapter[h.chapterIndex] ?: emptyList()
        ReadBook.composePageBoundaries = chapterPages
            .mapNotNull { page -> page.elements.mapNotNull { it.chapterPositionOrNull() }.minOrNull() }
            .sorted()
        // C4 桥：当前页状态（页数/页内范围/页文本），进度条页模式与菜单书签回落使用
        currentPageRange()?.let { (start, end) ->
            ReadBook.composePageState = ReadBook.ComposePageState(
                chapterIndex = h.chapterIndex,
                pageCount = chapterPages.size.coerceAtLeast(1),
                pageIndex = current.id.pageIndex,
                rangeStart = start,
                rangeEnd = end,
                pageText = current.text,
            )
        }
        // 菜单派生数据桥（灾区 C）：章名/章 URL 回落（curTextChapter 缺席时菜单恒空）
        ReadBook.composeChapterTitle = current.chapterTitle
        val menuPageChanged = ReadBook.composePageState != previousPageState
        if (menuPageChanged) {
            ReadBook.composeChapterUrl = appDb.bookChapterDao.getChapter(
                book.bookUrl, h.chapterIndex
            )?.url ?: ReadBook.composeChapterUrl
        }
        return menuPageChanged
    }

    /**
     * 位置跟随（C4）：durChapterPos 由外部驱动（听书朗读游标、进度条页 seek）变化时，
     * 把窗口指针对齐到包含该位置的页。不回写 durChapterPos/持久化（位置权威在外部），仅移动窗口。
     */
    fun locatePage(chapterIndex: Int, charPos: Int): ReaderPageWindow? {
        val h = host ?: return null
        if (h.chapterIndex != chapterIndex) {
            val target = chapterIndex.coerceIn(0, (chapterCount - 1).coerceAtLeast(0))
            val pages = pagesByChapter[target] ?: return null
            h.chapterIndex = target
            h.pageIndex = startPageIn(pages, charPos)
        } else {
            val pages = pagesByChapter[h.chapterIndex] ?: return null
            h.pageIndex = startPageIn(pages, charPos)
        }
        // 缓存命中的跳章/页内定位也要发布新页状态，工具栏保持打开时才能同步进度。
        // 这里只同步显示数据，不覆盖朗读游标或重复触发翻页的持久化与预下载。
        if (updateMenuPageState(h)) {
            ReadBook.callBack?.upMenuView()
        }
        return h.window()
    }

    private fun startPageIn(pages: List<ReaderPage>, charPos: Int): Int {
        var best = 0
        pages.forEachIndexed { index, page ->
            val first = page.elements.mapNotNull { it.chapterPositionOrNull() }.minOrNull()
            if (first != null && first <= charPos) best = index
        }
        return best
    }
}

private suspend fun <T> withIo(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

/**
 * 从已解析章节源构建朗读段落（灾区 A-9 坐标统一）：位置用 parser/页面几何同一
 * chapterPosition 空间（图片=1 占位、HTML=语义长度、[newpage] 不占位），与
 * durChapterPos（页面元素位置）可比。引擎分页桥与 HttpTTS 预下载共用，保证
 * 两侧段落文本逐字节一致（音频缓存文件名以文本 MD5 为键）。
 * 标题块/PageBreak/独立图块不进朗读队列（对照旧 getNeedReadAloud 行为）。
 */
internal fun buildComposeReadAloudParagraphs(
    source: io.novelia.app.feature.reader.core.source.ReaderChapterSource,
): List<ComposeReadAloudParagraph> {
    val paragraphs = ArrayList<ComposeReadAloudParagraph>()
    for (block in source.blocks) {
        when (block) {
            is io.novelia.app.feature.reader.core.source.ReaderChapterSourceBlock.Paragraph -> {
                val text = block.items
                    .filterIsInstance<io.novelia.app.feature.reader.core.source.ReaderChapterInlineSource.Text>()
                    .joinToString("") { it.value }
                if (text.isNotBlank()) {
                    paragraphs += ComposeReadAloudParagraph(block.chapterPosition, text, block.isSecondary)
                }
            }

            is io.novelia.app.feature.reader.core.source.ReaderChapterSourceBlock.Html -> {
                // HTML 块的语义文本在 semanticContent 的 [chapterPosition, +semanticLength) 区间
                val text = runCatching {
                    source.semanticContent.substring(
                        block.chapterPosition.coerceAtMost(source.semanticContent.length),
                        (block.chapterPosition + block.semanticLength)
                            .coerceAtMost(source.semanticContent.length),
                    )
                }.getOrNull().orEmpty()
                if (text.isNotBlank()) {
                    paragraphs += ComposeReadAloudParagraph(block.chapterPosition, text)
                }
            }

            else -> Unit
        }
    }
    return paragraphs
}

/** 页内元素的章内起点（Action/ParagraphMarker/Rule 等装饰元素无位置）。 */
private fun ReaderElement.chapterPositionOrNull(): Int? = when (this) {
    is ReaderElement.Text -> chapterPosition
    is ReaderElement.Image -> chapterPosition
    is ReaderElement.Spacer -> chapterPosition
    else -> null
}
