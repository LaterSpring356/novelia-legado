package io.novelia.app.feature.reader.host

import android.app.Activity
import android.graphics.Bitmap
import android.util.LruCache
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.view.WindowInsetsCompat
import io.novelia.app.R
import io.novelia.app.core.performance.PreloadRuntimeProvider
import io.novelia.app.data.appDb
import io.novelia.app.data.novelia.NOVELIA_SECONDARY_MARK
import io.novelia.app.help.book.ContentProcessor
import io.novelia.app.help.config.ReadStyleResolver
import io.novelia.app.help.config.resolveReadStyleMode
import io.novelia.app.constant.PreferKey
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.Bookmark
import io.novelia.app.feature.reader.ReaderCanvasSurface
import io.novelia.app.feature.reader.core.gesture.ReaderTapAction
import io.novelia.app.feature.reader.core.gesture.ReaderTapActionGrid
import io.novelia.app.feature.reader.core.model.ReaderElement
import io.novelia.app.feature.reader.core.model.ReaderImageCachePolicy
import io.novelia.app.feature.reader.core.transition.ReaderTurnDirection
import io.novelia.app.feature.reader.core.model.ReaderPageWindow
import io.novelia.app.feature.reader.core.style.resolveReaderCanvasBackgroundArgb
import io.novelia.app.feature.reader.core.selection.ReaderSelection
import io.novelia.app.feature.reader.core.transition.ReaderTransitionMode
import io.novelia.app.model.ImageProvider
import io.novelia.app.model.ReadBook
import io.novelia.app.model.ReadAloud
import io.novelia.app.model.ReaderBookmarkState
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.book.read.ReaderContentAvoidancePolicy
import io.novelia.app.ui.book.read.ReaderBackgroundState
import io.novelia.app.feature.reader.core.navigation.ReaderReadAnchor
import io.novelia.app.ui.book.read.ReaderLayoutMode
import io.novelia.app.ui.book.read.ReaderRenderUiState
import io.novelia.app.ui.book.read.ReaderSettingsSnapshotFactory
import io.novelia.app.ui.book.read.ReaderViewport
import io.novelia.app.feature.reader.core.model.PageDirection
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.text.AppText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.utils.getPrefInt
import io.novelia.app.utils.startActivity
import io.novelia.app.utils.toastOnUi
import io.novelia.performance.PreloadPolicy
import org.koin.compose.koinInject
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map

/**
 * 专项 C2b：门控开启后的 Compose 内容层（替换 `AndroidView(ReadView)`）。
 *
 * 由 [ComposeReaderEngine] 驱动真实内容链分页并持有翻页窗口，渲染交给
 * [ReaderCanvasSurface]。菜单/搜索栏/弹窗等宿主浮层仍在 ReadBookRouteScreen 外层
 * 共享（与 View 路径同一套）。点按动作映射既有 [ReadBookIntent]/引擎翻页；选区菜单、
 * 音量键、自动翻页、滑动书签等宿主能力按 C3 计划逐项回挂（当前为 no-op，代码内注释）。
 */
/** Compose 门控下的按键/滚轮翻页句柄（音量键经 controller.keyPage 在 refs 缺席时回落）。 */
typealias ComposeKeyPageHandler = (PageDirection) -> Unit

/** 基础容量：纯文字章节不该因为阅读器缓存就占住大内存。 */
private const val READER_IMAGE_CACHE_BASE_BYTES = 32 * 1024 * 1024

/** 自适应扩容硬上限；LruCache.maxSize 只是上界，不预分配。 */
private const val READER_IMAGE_CACHE_MAX_BYTES = 128 * 1024 * 1024

@Composable
fun NoveliaComposeReaderScreen(
    composeReaderSession: ComposeReaderSession?,
    readerRenderState: ReaderRenderUiState,
    book: Book,
    onIntent: (ReadBookIntent) -> Unit,
    modifier: Modifier = Modifier,
    /** 自动翻页开关（VM 状态；canvas 自带翻页循环，门控开时 View autoPager 缺席）。 */
    autoPageActive: Boolean = false,
    /** 菜单可见时暂停自动翻页（对照 View autoPager.pause 语义）。 */
    autoPagePaused: Boolean = false,
    /** 用户交互回调（息屏保活计时重启），由宿主接 controller。 */
    onReaderInteraction: () -> Unit = {},
    /** 注册/注销按键翻页句柄（null=注销）。 */
    onKeyPageAvailable: (ComposeKeyPageHandler?) -> Unit = {},
    /** 注册/注销内容刷新句柄（替换规则/刷新本章后引擎重排版当前章；null=注销）。 */
    onRefreshAvailable: ((() -> Unit)?) -> Unit = {},
    /** 注册/注销样式刷新句柄（排版/样式类配置变更 → 强制重排 + 背景重算；null=注销）。 */
    onStyleRefreshAvailable: ((() -> Unit)?) -> Unit = {},
    /** 注册/注销背景刷新句柄（仅背景类配置变更 → 背景重算，不重排；null=注销）。 */
    onBgRefreshAvailable: ((() -> Unit)?) -> Unit = {},
    /** 阅读消息（ReadBook.msg 桥）：非空时画布整窗显示居中消息页（chrome 保留，对齐上游）。 */
    readerMessage: String? = null,
    /** 状态栏时间/电量：消息页页眉页脚 decoration 输入。 */
    readerTime: String = "",
    readerBattery: Int = 0,
    /** 图片点击/长按委托的 controller 能力（对照 ContentTextView.CallBack 三方法）。 */
    imageClickImg: (click: String, src: String) -> Unit = { _, _ -> },
    imageOldClickImg: (src: String) -> Boolean = { false },
    imageShowActionMenu: () -> Unit = {},
    /** 当前搜索命中（门控开：命中即真选区，高亮由窗口页 search 字段+选区手柄呈现）。 */
    searchSelection: ReaderSelection? = null,
    /** 翻页速度挡位；由阅读器 UiState 驱动，修改后无需重进页面即可生效。 */
    pageTurnSpeed: Int = 2,
    /** 关闭时选区菜单折叠为前 6 项 + 更多/返回，与旧 TextActionMenu 对齐。 */
    expandTextMenu: Boolean = true,
    /** 朗读脱离提示条可见前提（宿主：朗读运行中 + 脱离提示开关开；跟随位在屏内判定）。 */
    readAloudBarVisible: Boolean = false,
    /** 画布可见正文位置回调宿主（滚动模式朗读从屏幕可见第一段正文起播，D2）。 */
    onVisibleBodyTextPositionProvider: ((() -> io.novelia.app.feature.reader.core.readaloud.ReaderVisibleTextPosition?)?) -> Unit = {},
    onScrollAnchorChanged: (ReaderReadAnchor) -> Unit = {},
    /** 每次窗口更新（bootstrap/翻页/跳章）回调；宿主层可据此持久化进度，测试据此等待就绪。 */
    onViewportChanged: (ReaderViewport) -> Unit = {},
    onEnsureReaderSession: (Book, PreloadPolicy, ReaderViewport) -> Unit = { _, _, _ -> },
    onBackgroundChanged: (ReaderBackgroundState) -> Unit = {},
    onWindow: (ReaderPageWindow) -> Unit = {},
) {
    val preloadPolicy by koinInject<PreloadRuntimeProvider>()
        .coordinator.policy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val readAloudDetached by remember(book.bookUrl) {
        ReadAloud.bookSession.state.map {
            it.book?.bookUrl == book.bookUrl && !it.following
        }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()
    val window = readerRenderState.pageWindow
    val readerSettings = composeReaderSession?.settings
        ?: ReaderSettingsSnapshotFactory.create(book)
    val readStyleMode = resolveReadStyleMode(
        isEInkMode = ThemeConfig.isEInkMode,
        isNightTheme = LegadoTheme.isDark,
    )
    val usesImageBackground = when (readStyleMode) {
        ReadStyleResolver.ReadStyleMode.Day -> readerSettings.bookConfig.bgType
        ReadStyleResolver.ReadStyleMode.Night -> readerSettings.bookConfig.bgTypeNight
        ReadStyleResolver.ReadStyleMode.EInk -> readerSettings.bookConfig.bgTypeEInk
    } != 0
    // bootstrap 归 null（目录未就绪/下载失败/分页异常被吞）时窗口永远无当前页——
    // 不能默默白屏：给加载中指示，耐心等待自动重试或目录到达订阅唤醒
    // 跳章过渡：目标章节名（主辅对照行），加载覆盖层居中显示（对照旧 msg/章名页）
    var transitionChapterTitle by remember { mutableStateOf<List<String>>(emptyList()) }
    // 配置变更修订号：样式/排版类 ++ 触发去抖强制重排（并重算背景）；背景类 ++ 仅重算背景。
    // 信号经 controller 的 UpdateReadViewConfig 效果回路到达（ReadBookConfig 是普通 var，
    // snapshotFlow 不可追踪，必须走效果句柄）。
    var bgRevision by remember { mutableIntStateOf(0) }
    var styleRevision by remember { mutableIntStateOf(0) }
    var selectionMenu by remember { mutableStateOf<ComposeSelectionMenuState?>(null) }
    val imageDelegate = remember(context, readerSettings.clickImgWay) {
        ComposeImageClickDelegate(
            context = context,
            onIntent = onIntent,
            clickImg = imageClickImg,
            oldClickImg = imageOldClickImg,
            showActionMenu = imageShowActionMenu,
            clickImgWay = readerSettings.clickImgWay,
        )
    }

    val externalSelections = remember { MutableSharedFlow<ReaderSelection>(extraBufferCapacity = 8) }

    // 阅读页图片同步缓存：翻页时页面会在 current/previous/next 之间换 composition 槽位，
    // ReaderPageCanvas 里按页 remember 的 images 会随之重置；没有同步缓存就会先画灰色
    // 占位再异步补图，表现为「有图页翻页时闪一下」。键与服务端来源+尺寸绑定（上游
    // ReaderImageCachePolicy.key 同款）。
    val readerImageCache = remember(book.bookUrl) {
        object : LruCache<String, Bitmap>(READER_IMAGE_CACHE_BASE_BYTES) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
        }
    }
    val readerImageCacheLimitBytes = remember {
        val heapBudget = (Runtime.getRuntime().maxMemory() / 4)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
        minOf(READER_IMAGE_CACHE_MAX_BYTES, heapBudget)
            .coerceAtLeast(READER_IMAGE_CACHE_BASE_BYTES)
    }

    /**
     * 按窗口内图片调整缓存容量：滚动模式一次绘制记录会画完窗口四页，任何一张被淘汰
     * 就只能画回灰占位（#2547）。只增不减；扩容不预分配内存。
     */
    fun ensureReaderImageCacheCapacity(window: ReaderPageWindow) {
        val windowImageBounds = listOfNotNull(
            window.previous,
            window.current,
            window.next,
            window.nextPlus,
        ).asSequence()
            .flatMap { page -> page.elements.asSequence().filterIsInstance<ReaderElement.Image>() }
            .distinctBy(ReaderElement.Image::source)
            .map(ReaderElement.Image::bounds)
            .toList()
        val target = ReaderImageCachePolicy.targetCapacityBytes(
            windowImageBounds = windowImageBounds,
            baseBytes = READER_IMAGE_CACHE_BASE_BYTES,
            limitBytes = readerImageCacheLimitBytes,
        )
        if (target > readerImageCache.maxSize()) {
            readerImageCache.resize(target)
        }
    }


    // 跳章过渡：取目标章节的对照章节名（主行 + 辅行，标记已剥）
    suspend fun fetchTransitionTitle(chapterIndex: Int): List<String> =
        withContext(Dispatchers.IO) {
            val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, chapterIndex)
            if (chapter == null) {
                emptyList()
            } else {
                val processor = ContentProcessor.get(book.name, book.origin)
                ReadBook.noveliaDisplayTitle(book, chapter, processor)
                    .lines()
                    .map { it.replace(NOVELIA_SECONDARY_MARK, "").trim() }
                    .filter { it.isNotEmpty() }
            }
        }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth
        val heightPx = constraints.maxHeight
        val density = LocalDensity.current.density
        // 正文避让（移植上游 ReaderContentAvoidancePolicy）：系统栏/刘海的配置驱动内边距，
        // 对照原版 PageView 的 vwStatusBar/vwNavigationBar 占位语义。采样走
        // getInsetsIgnoringVisibility（隐藏或显隐动画期间恒定），只有配置、多窗口或屏幕
        // 形状变化才改写结果——菜单开关翻转系统栏可见性不触发正文重排。paddingDisplayCutouts
        // 在本分支位于 ReadConfig（ReadBookConfig 无该字段），与 View 路径 PageView 同源。
        val contentPadding = ReaderContentAvoidancePolicy.padding(
            insets = rememberReaderSystemBarInsets(),
            hideStatusBar = readerSettings.hideStatusBar,
            hideNavigationBar = readerSettings.hideNavigationBar,
            paddingDisplayCutouts = readerSettings.paddingDisplayCutouts,
            inMultiWindow = (context as? Activity)?.isInMultiWindowMode == true,
        )

        val readerBackgroundFallbackArgb = if (LegadoTheme.isDark) {
            0xFF000000.toInt()
        } else {
            0xFFEEEEEE.toInt()
        }
        val readerCanvasBackgroundArgb = remember(
            ThemeConfig.appTheme,
            bgRevision,
            styleRevision,
            window.current?.id,
            readerBackgroundFallbackArgb,
            readStyleMode,
        ) {
            val background = readerSettings.bookConfig
            resolveReaderCanvasBackgroundArgb(
                backgroundType = background.curBgType(),
                backgroundValue = background.curBgStr(),
                meanColorArgb = readerSettings.bgMeanColor,
                fallbackArgb = readerBackgroundFallbackArgb,
            )
        }
        val readerBackgroundDrawable = remember(
            window.current?.id,
            ThemeConfig.appTheme,
            LegadoTheme.isDark,
            readStyleMode,
            bgRevision,
            widthPx,
            heightPx,
        ) {
            if (widthPx > 0 && heightPx > 0) {
                readerSettings.bookConfig.curBgDrawable(widthPx, heightPx)
            } else {
                null
            }
        }
        val themeRevision = (if (LegadoTheme.isDark) 1L else 0L) * 31L + readStyleMode.ordinal
        val localBackgroundRevision =
            bgRevision.toLong() * 31L + styleRevision.toLong() * 17L +
                (window.current?.id?.hashCode() ?: 0) + themeRevision
        val readerBackgroundState = ReaderBackgroundState(
            drawable = readerBackgroundDrawable,
            meanColorArgb = readerCanvasBackgroundArgb,
            revision = localBackgroundRevision,
        )
        val publishedBackground = readerRenderState.background
        val publishedBackgroundMatchesCurrent = publishedBackground.revision == localBackgroundRevision
        val readerCanvasBackgroundColor = Color(
            if (publishedBackgroundMatchesCurrent) {
                publishedBackground.meanColorArgb.takeIf { it != 0 } ?: readerCanvasBackgroundArgb
            } else {
                readerCanvasBackgroundArgb
            }
        )
        // 纯色底直接使用当前模式的颜色，避免上一次加载的背景再次盖住它。
        val readerBackgroundImage = (
            if (publishedBackgroundMatchesCurrent) {
                publishedBackground.drawable ?: readerBackgroundDrawable
            } else {
                readerBackgroundDrawable
            }
        ).takeIf { usesImageBackground }
        val readerBackgroundRevision = localBackgroundRevision
        LaunchedEffect(readerBackgroundState) {
            onBackgroundChanged(readerBackgroundState)
        }

        // 视口由 controller 的 ReaderLayoutCoordinator 统一发布；本层只上报几何事实。
        val layoutMode = if (readerSettings.pageAnim == 3) {
            ReaderLayoutMode.SCROLL
        } else {
            ReaderLayoutMode.PAGED
        }
        LaunchedEffect(
            book.bookUrl,
            preloadPolicy,
            widthPx,
            heightPx,
            density,
            contentPadding,
            layoutMode,
        ) {
            val viewport = ReaderViewport(
                widthPx = widthPx,
                heightPx = heightPx,
                density = density,
                contentPadding = contentPadding,
                mode = layoutMode,
            )
            onViewportChanged(viewport)
            onEnsureReaderSession(book, preloadPolicy, viewport)
        }

        val engine = composeReaderSession
            ?.takeIf {
                it.bookUrl == book.bookUrl &&
                    it.widthPx == widthPx &&
                    it.heightPx == heightPx &&
                    it.contentPadding == contentPadding &&
                    it.layoutMode == layoutMode &&
                    it.preloadPolicy == preloadPolicy
            }
            ?.engine
        if (engine == null) {
            Box(
                modifier = Modifier.fillMaxSize().background(readerCanvasBackgroundColor),
                contentAlignment = Alignment.Center,
            ) {
                AppText(
                    text = stringResource(R.string.data_loading),
                    fontSize = readerSettings.bookConfig.textSize.sp,
                    color = Color(readerSettings.textColor),
                    textAlign = TextAlign.Center,
                )
            }
            return@BoxWithConstraints
        }

    fun publish(w: ReaderPageWindow) {
        val settings = composeReaderSession?.settings ?: return
        ensureReaderImageCacheCapacity(w)
        // 窗口章分页快照回填：全书页码的「读过的章 = 精确」来源（流式半成品/占位页由引擎过滤）
        ReadBook.publishReaderPagination(
            engine.paginationSnapshotsFor(
                chapterIndices = listOfNotNull(
                    w.previous?.id?.chapterIndex,
                    w.current?.id?.chapterIndex,
                    w.next?.id?.chapterIndex,
                ),
                generation = ReadBook.wholeBookPageGeneration,
            ),
        )
        // 窗口页动态装饰（对照上游宿主 highlight()）：页眉/页脚 chrome（时间/电量/进度/
        // 书签角标——C4 排版侧不产 decoration，普通页此前整体缺失）+ 搜索命中 + 朗读段落
        // 高亮。动态字段不克隆元素列表，canvas 绘制时解析；revision 异或时间/电量防
        // 绘制缓存陈旧（对照上游）
        val sel = searchSelection
        val aloud = ReadBook.composeReadAloudPosition
        fun decorate(page: io.novelia.app.feature.reader.core.model.ReaderPage?) =
            page?.let {
                val pageIsSearch = sel != null && it.id.chapterIndex == sel.chapterIndex
                val pageIsAloud = aloud != null && it.id.chapterIndex == aloud.first
                val dynamic = if (!pageIsSearch && !pageIsAloud) {
                    it
                } else {
                    it.copy(
                        searchStart = sel?.anchor?.takeIf { pageIsSearch },
                        searchEndInclusive = sel?.focus?.takeIf { pageIsSearch },
                        searchIsTitle = sel?.anchorIsTitle == true && pageIsSearch,
                        readAloudParagraphIndex = if (pageIsAloud) {
                            io.novelia.app.feature.reader.core.navigation.ReaderPageNavigator.bodyParagraphAt(
                                listOf(it), aloud.first, aloud.second,
                            )
                        } else {
                            null
                        },
                    )
                }
                val book = ReadBook.book
                val positions = dynamic.elements.mapNotNull { element ->
                    when (element) {
                        is ReaderElement.Text -> element.chapterPosition
                        is ReaderElement.Image -> element.chapterPosition
                        is ReaderElement.Spacer -> element.chapterPosition
                        else -> null
                    }
                }
                val hasBookmark = book != null && positions.isNotEmpty() &&
                    ReaderBookmarkState.hasBookmarkInRange(
                        bookName = book.name, bookAuthor = book.author,
                        chapterIndex = dynamic.id.chapterIndex,
                        startPos = positions.min(), endPos = positions.max() + 1,
                    )
                val wholeBookPageState = ReadBook.getWholeBookPageState(
                    dynamic.id.chapterIndex,
                    dynamic.id.pageIndex,
                )
                dynamic.copy(
                    decoration = io.novelia.app.feature.reader.platform.ReaderPageDecorationResolver.create(
                        settings = settings,
                        bookName = book?.name.orEmpty(),
                        chapterCount = ReadBook.chapterSize,
                        page = dynamic,
                        chapterPageCount = engine.chapterPageCountOf(dynamic.id.chapterIndex),
                        time = readerTime,
                        batteryPercent = readerBattery,
                        hasBookmark = hasBookmark,
                        // contentPadding* 是「系统栏避让内边距」（上游传 viewport.contentPadding）：
                        // 页眉页脚据此让开状态栏/导航栏/刘海。绝不能传 dynamic.contentTopPx 等
                        // 正文区绝对原点——那会让页眉页脚整体下移一个页眉带高度。
                        contentPaddingLeftPx = contentPadding.left,
                        contentPaddingTopPx = contentPadding.top,
                        contentPaddingRightPx = contentPadding.right,
                        contentPaddingBottomPx = contentPadding.bottom,
                        wholeBookPageIndex = wholeBookPageState?.currentPage,
                        wholeBookPageCount = wholeBookPageState?.totalPages,
                    ),
                    revision = dynamic.revision xor
                        readerTime.hashCode().toLong() xor
                        readerBattery.toLong(),
                )
            }
        val decorated = w.let { win ->
            win.copy(
                previous = decorate(win.previous),
                current = decorate(win.current),
                next = decorate(win.next),
                nextPlus = decorate(win.nextPlus),
            )
        }
        onWindow(decorated)
    }

        // 阅读消息（ReadBook.msg 桥，对齐上游 directReaderWindow）：msg 非空时整窗替换为
        // 居中消息页——由画布按普通页渲染，页眉页脚照常（chrome 保留），滚动模式堆叠
        // 高度与普通页一致；msg 清除后恢复实窗。engine 入键：避让量/视口变化重建引擎后，
        // 消息页须按新几何重排（其正文区内边距同样含 contentPadding）。
        LaunchedEffect(engine, readerMessage) {
            if (readerMessage != null) {
                engine.messagePage(
                    message = readerMessage,
                    chapterTitle = ReadBook.composeChapterTitle.ifEmpty {
                        context.getString(io.novelia.app.R.string.data_loading)
                    },
                    time = readerTime,
                    batteryPercent = readerBattery,
                    chapterPageCount = ReadBook.composePageState?.pageCount ?: 1,
                )?.let { page ->
                    publish(engine.messageWindow(page))
                }
            } else {
                engine.window().takeIf { it.current != null }?.let(::publish)
            }
        }

        LaunchedEffect(engine) {
            // 流式分页（C5-P2）：起始章每成型一页推送一次窗口；回调在 IO 线程触发，
            // 经 scope 跳回主线程发布，页不变不重发
            engine.onStreamPage = { w ->
                scope.launch {
                    val latestId = engine.window().current?.id
                    if (w.current?.id != null &&
                        w.current?.id == latestId &&
                        w.current?.id != window.current?.id
                    ) {
                        publish(w)
                    }
                }
            }
            // 目录未就绪耐心等待：正文下载失败会在引擎内挂起 downloadAwait（上限 120s），
            // 唯一立即返回 null 的是目录未就绪（chapterCount==0）。给更长的轮询预算：
            // 前 15 次每 1s 一次、之后 3s 一次，总预算 90s。chapterSize 订阅保留作
            // 精确唤醒（目录写库即补跑 bootstrap），此处兜超时边界
            var page = engine.bootstrap()
            var attempt = 0
            val maxAttempts = 45  // 15×1s + 30×3s = 105s，实际小于 90s（首次无延迟）
            while (page == null && attempt < maxAttempts) {
                attempt += 1
                val delayMs = if (attempt <= 15) 1000L else 3000L
                delay(delayMs)
                page = engine.bootstrap()
            }
            page?.let(::publish)
        }

        // 目录晚到自动重启：发现页未入架书点「开始阅读」时目录还在拉，首帧 bootstrap 查到
        // 0 章即 null（白屏）；initData 的 loadChapterListAwait 把目录写库后只更新
        // ReadBook.chapterSize，没有通往 Compose 引擎的回调——在此监听它补跑 bootstrap。
        // chapterSize 现为 mutableIntStateOf（R1），snapshotFlow 可追踪。
        LaunchedEffect(engine) {
            androidx.compose.runtime.snapshotFlow { ReadBook.chapterSize }
                .collect {
                    if (it > 0 && window.current == null) {
                        engine.bootstrap()?.let(::publish)
                    }
                }
        }

        // 目录增长刷新（R4）：读到旧末章时作者更新了章节——bootstrap 后 chapterCount 就
        // 不再变，翻页会被钳在旧末章、跳新章被 coerceIn 丢弃。监听 chapterSize 增长，
        // 同步引擎章数（窗口边界判定立即解锁；指针不动，无需重新发布窗口）。
        LaunchedEffect(engine) {
            androidx.compose.runtime.snapshotFlow { ReadBook.chapterSize }
                .distinctUntilChanged()
                .collect { size ->
                    if (size > 0 && window.current != null) {
                        engine.refreshChapterCount()
                    }
                }
        }

        // 搜索命中：作为真选区送入 canvas（手柄+菜单，对照上游「命中即一次真选区」），
        // 并跳转到包含命中位置的页。
        LaunchedEffect(searchSelection) {
            searchSelection?.let { sel ->
                externalSelections.tryEmit(sel)
                engine.jumpTo(sel.chapterIndex, sel.anchor)?.let(::publish)
            }
        }

        // 位置跟随（C4）：durChapterPos/durChapterIndex 现为 mutableIntStateOf（R1），
        // 听书朗读游标、进度条 seek 写入后此处可达，窗口指针实时对齐。
        // 跨入未分页章（听书续播/目录跳章）时 locatePage 落空——jumpChapter 补分页
        // （含正文下载），完成后新章 composeReadAloudData 就绪回调驱动听书重载。
        var pendingJumpChapter by remember { mutableStateOf<Int?>(null) }
        LaunchedEffect(engine) {
            androidx.compose.runtime.snapshotFlow { ReadBook.durChapterPos to ReadBook.durChapterIndex }
                .collect { (pos, chapter) ->
                    val located = engine.locatePage(chapter, pos)
                    if (located != null) {
                        pendingJumpChapter = null
                        if (located.current?.id != window.current?.id) publish(located)
                    } else if (chapter != engine.currentChapterIndex &&
                        pendingJumpChapter != chapter
                    ) {
                        pendingJumpChapter = chapter
                        // 立即让位：发布空窗口（旧章不再停滞），加载覆盖层接管并居中
                        // 显示目标章节名；jumpChapter 补分页（含下载）完成后换实页
                        publish(ReaderPageWindow())
                        scope.launch {
                            transitionChapterTitle = fetchTransitionTitle(chapter)
                            engine.jumpChapter(chapter)?.let(::publish)
                            transitionChapterTitle = emptyList()
                            pendingJumpChapter = null
                        }
                    }
                }
        }

        // 朗读段落高亮：朗读位置（段）变化即重发布当前窗口，页内 readAloudParagraphIndex
        // 随拷贝更新（脱离模式下朗读章不在可见窗口时装饰自然空转）
        LaunchedEffect(ReadBook.composeReadAloudPosition) {
            publish(window)
        }

        // 全书页码异步收敛（估算完成 / 逐章校正）后重发布当前窗口，页脚 chrome 跟着刷新
        LaunchedEffect(ReadBook.wholeBookPageRevision) {
            if (ReadBook.wholeBookPageRevision > 0) publish(window)
        }

        // 同步翻页（纯状态机）+ 异步补邻章分页后刷新窗口
        fun turnAndReturn(next: Boolean): ReaderPageWindow? {            val turned = engine.turnSync(next) ?: return null
            publish(turned)
            scope.launch { engine.settle()?.let(::publish) }
            // 手动翻页朗读联动（上游 onComposeManualPageTurn）：脱离判定 / 翻回朗读页
            // 自动恢复 / 跟随模式下朗读从新页重启
            ReadBook.onComposeManualPageTurn()
            return turned
        }

        // 音量键/滚轮翻页句柄：controller.keyPage 在 refs 缺席时回落至此
        DisposableEffect(engine) {
            onKeyPageAvailable { direction ->
                when (direction) {
                    PageDirection.NEXT -> turnAndReturn(true)
                    PageDirection.PREV -> turnAndReturn(false)
                    PageDirection.NONE -> Unit
                }
            }
            // 内容刷新/跳章句柄：VM 流程完成后经 UpContent 效果触发，引擎跟随 durChapterIndex
            // （跳章=全新分页）或重排版当前章（刷新）
            onRefreshAvailable {
                scope.launch { engine.followAndRefresh()?.let(::publish) }
            }
            // 样式/排版句柄：设置改动（字号/行距/字体/翻页动画/日夜等）经 UpdateReadViewConfig
            // 效果触发——强制失效缓存重排并重算背景（背景 key 同步 ++，见 backgroundImage）
            onStyleRefreshAvailable {
                val latestSettings = ReaderSettingsSnapshotFactory.create(book)
                val nextLayoutMode = if (latestSettings.pageAnim == 3) {
                    ReaderLayoutMode.SCROLL
                } else {
                    ReaderLayoutMode.PAGED
                }
                bgRevision++
                if (composeReaderSession?.layoutMode != nextLayoutMode) {
                    val viewport = ReaderViewport(
                        widthPx = widthPx,
                        heightPx = heightPx,
                        density = density,
                        contentPadding = contentPadding,
                        mode = nextLayoutMode,
                    )
                    onViewportChanged(viewport)
                    onEnsureReaderSession(book, preloadPolicy, viewport)
                } else {
                    // ComposeReaderEngine caches the app-boundary snapshot; refresh it before the
                    // debounced repagination below reads text size/font/spacing again.
                    engine.updateSettings(latestSettings)
                    publish(engine.window())
                    styleRevision++
                }
            }
            // 背景句柄：仅背景图/透明度变更，重算背景不重排
            onBgRefreshAvailable {
                engine.updateSettings(ReaderSettingsSnapshotFactory.create(book))
                bgRevision++
            }
            onDispose {
                onKeyPageAvailable(null)
                onRefreshAvailable(null)
                onStyleRefreshAvailable(null)
                onBgRefreshAvailable(null)
            }
        }

        // 样式刷新去抖：TextTitleSheet 滑条拖动中每个 onValueChange 都发 UpdateConfig，
        // 250ms 内的连发合并为一次强制重排（翻页动画等非滑条改动仅多等 250ms）
        LaunchedEffect(styleRevision) {
            if (styleRevision == 0) return@LaunchedEffect
            delay(250)
            engine.followAndRefresh(force = true)?.let(::publish)
        }

        // 从当前窗口页构造书签（对照 View 的 handleAddBookmark，但不读 curTextChapter——
        // Compose 引擎不填该 View 状态），走既有 TextActionBookmark 意图弹书签 Sheet。
        fun addBookmarkFromWindow() {
            val current = window.current ?: return
            val b = ReadBook.book ?: return
            onIntent(
                ReadBookIntent.TextActionBookmark(
                    Bookmark(
                        bookName = b.name,
                        bookAuthor = b.author,
                        chapterIndex = current.id.chapterIndex,
                        chapterPos = current.id.pageIndex,
                        chapterName = current.chapterTitle,
                        bookText = current.text,
                        content = "",
                    )
                )
            )
        }

        ReaderCanvasSurface(
            hostPages = window,
            transitionMode = ReaderTransitionMode.fromPageAnim(readerSettings.pageAnim),
            pageTurnSpeed = io.novelia.app.feature.reader.core.transition.ReaderPageTurnSpeed
                .fromValue(pageTurnSpeed),
            backgroundColor = Color.Transparent,
            paperBackColor = readerCanvasBackgroundColor.copy(alpha = 1f),
            // 背景状态由 ReaderSessionViewModel 持有；本地计算只负责首帧兜底。
            backgroundImage = readerBackgroundImage,
            backgroundRevision = readerBackgroundRevision,
            backgroundImageAlpha = readerSettings.bgAlpha / 100f,
            selectionColor = LegadoTheme.colorScheme.primary.copy(alpha = 0.28f),
            textAccentColor = Color(readerSettings.textColor),
            autoPageIndicatorColor = LegadoTheme.colorScheme.primary,
            onPreviousPage = { turnAndReturn(false) },
            onNextPage = { turnAndReturn(true) },
            // 翻到边界：对齐 View 版 PageDelegate 的 Snackbar 提示（toastOnUi 主题内
            // 轻提示），否则用户无法区分「没翻动」与「卡顿」。按方向区分上一页/下一页。
            onPageBoundaryReached = { direction ->
                context.toastOnUi(
                    context.getString(
                        if (direction == ReaderTurnDirection.PREVIOUS) {
                            R.string.no_prev_page
                        } else {
                            R.string.no_next_page
                        },
                    ),
                )
            },
            hasNextChapter = { engine.canTurnNextNow() },
            hasPreviousChapter = { engine.canTurnPreviousNow() },
            onToggleMenu = { onIntent(ReadBookIntent.ToggleMenu) },
            // canvas 的 onToggleBookmark 仅由下滑手势释放触发（点按 ADD_BOOKMARK 走 onTapAction）；
            // 页范围取自引擎窗口（对照 View 的 page.chapterPosition..下一页起点），不读 curTextChapter。
            onToggleBookmark = {
                val current = window.current
                val range = engine.currentPageRange()
                if (current != null && range != null) {
                    onIntent(
                        ReadBookIntent.ToggleBookmarkAt(
                            chapterIndex = current.id.chapterIndex,
                            chapterPos = ReadBook.durChapterPos,
                            startPos = range.first,
                            endPos = range.second,
                            pageText = current.text,
                            chapterTitle = current.chapterTitle,
                        )
                    )
                }
            },
            swipeToBookmarkEnabled = readerSettings.swipeToAddBookmark,
            hasBookmarkOnCurrentPage = {
                val current = window.current
                val b = ReadBook.book
                val positions = current?.elements?.mapNotNull { element ->
                    when (element) {
                        is ReaderElement.Text -> element.chapterPosition
                        is ReaderElement.Image -> element.chapterPosition
                        is ReaderElement.Spacer -> element.chapterPosition
                        else -> null
                    }
                }.orEmpty()
                current != null && b != null && positions.isNotEmpty() &&
                    ReaderBookmarkState.hasBookmarkInRange(
                        bookName = b.name, bookAuthor = b.author,
                        chapterIndex = current.id.chapterIndex,
                        startPos = positions.min(), endPos = positions.max() + 1,
                    )
            },
            cachedImage = { element ->
                readerImageCache.get(ReaderImageCachePolicy.key(element))
                    ?.takeUnless(Bitmap::isRecycled)
            },
            loadImage = { element ->
                if (element is ReaderElement.Image) {
                    val key = ReaderImageCachePolicy.key(element)
                    readerImageCache.get(key)?.takeUnless(Bitmap::isRecycled) ?: ReadBook.book?.let {
                        ImageProvider.getImage(
                            book = it, src = element.source,
                            width = element.bounds.width.toInt().coerceAtLeast(1),
                            height = element.bounds.height.toInt().takeIf { h -> h > 0 },
                        )
                    }?.also { bitmap ->
                        readerImageCache.put(key, bitmap)
                    }
                } else null
            },
            imagePrefetchConcurrency = preloadPolicy.readerImagePrefetchConcurrency,
            // 自动翻页直通：canvas 自带循环（对照 View autoPager），开关/暂停由宿主 VM 状态驱动；
            // 选区菜单/元素点击长按：C3 批 2（选区依赖 Compose 选择态回挂）
            autoPageActive = autoPageActive,
            autoPagePaused = autoPagePaused,
            autoReadSpeedSeconds = context.getPrefInt(PreferKey.autoReadSpeed, 10),
            isEInkMode = ThemeConfig.isEInkMode,
            onAutoPageStop = { onIntent(ReadBookIntent.StopAutoPage) },
            onShowSelectionMenu = { selection, text, anchor ->
                selectionMenu = ComposeSelectionMenuState(
                    selection = selection,
                    text = text,
                    anchor = anchor,
                    chapterTitle = window.current?.chapterTitle.orEmpty(),
                )
            },
            onDismissSelectionMenu = { selectionMenu = null },
            onElementClick = { element ->
                // 链接点击：对照 View 路径 TextHtmlColumn.linkUrl → OpenUrlConfirmActivity
                // （无条件、仅 uri extra）。图片点击走 clickImgWay 五模式委托（批 3a）。
                when (element) {
                    is ReaderElement.Text -> {
                        val link = element.link
                        if (link != null) {
                            onIntent(ReadBookIntent.OpenReaderLink(link))
                            true
                        } else {
                            false
                        }
                    }
                    is ReaderElement.Image -> imageDelegate.onImageTap(element)
                    else -> false
                }
            },
            onElementLongPress = { element, x, y ->
                // 图片长按：显示/刷新/保存/菜单（对照 View onImageLongPress，批 3b）；
                // 文字长按由 canvas 自身进入选择（selectionEnabled），此处不拦截。
                if (element is ReaderElement.Image) {
                    imageDelegate.onImageLongPress(element, x, y)
                    true
                } else {
                    false
                }
            },
            // 选择已回挂（C3 批 2c）：ComposeTextActionMenu 对照 View TextActionMenu 重建
            selectionEnabled = readerSettings.selectText,
            selectionHapticsEnabled = readerSettings.selectVibrator,
            tapActionGrid = ReaderTapActionGrid.fromLegacyValues(
                readerSettings.clickActions[0], readerSettings.clickActions[1], readerSettings.clickActions[2],
                readerSettings.clickActions[3], readerSettings.clickActions[4], readerSettings.clickActions[5],
                readerSettings.clickActions[6], readerSettings.clickActions[7], readerSettings.clickActions[8],
            ),
            onTapAction = { action ->
                when (action) {
                    // NEXT_PAGE/PREVIOUS_PAGE/MENU 由 canvas 内部 dispatchTapAction 处理
                    // （经 onNextPage/onToggleMenu 回调），此分支仅兜底，正常不可达。
                    ReaderTapAction.NEXT_CHAPTER -> scope.launch {
                        engine.jumpChapter(window.current?.id?.chapterIndex?.plus(1) ?: 0)?.let(::publish)
                    }
                    ReaderTapAction.PREVIOUS_CHAPTER -> scope.launch {
                        engine.jumpChapter(window.current?.id?.chapterIndex?.minus(1) ?: 0)?.let(::publish)
                    }
                    ReaderTapAction.MENU -> onIntent(ReadBookIntent.ToggleMenu)
                    ReaderTapAction.ADD_BOOKMARK -> addBookmarkFromWindow()
                    ReaderTapAction.OPEN_CHAPTER_LIST -> onIntent(ReadBookIntent.OpenChapterList)
                    // 朗读上下段/替换/进度同步/内容编辑：依附 View 宿主状态，C3 回挂
                    else -> Unit
                }
            },
            onReaderInteraction = onReaderInteraction,
            configuredTouchSlopPx = context.getPrefInt(PreferKey.pageTouchSlop, 0),
            noAnimationScrollPage = readerSettings.noAnimScrollPage,
            externalPageTurns = emptyFlow(),
            externalSelectionCancels = emptyFlow(),
            // 搜索命中即真选区（上游 9adeb37533 语义）：由 searchSelection 参数驱动
            externalSelections = externalSelections,
            onVisibleBodyTextPositionProvider = onVisibleBodyTextPositionProvider,
            savedScrollAnchor = ReaderReadAnchor(ReadBook.durChapterIndex, ReadBook.durChapterPos),
            onScrollAnchorChanged = onScrollAnchorChanged,
        )

        // 无当前页 = 内容层还没产出任何页：对照老版 TextPageFactory 的 msg 页形态——
        // 阅读背景上居中显示过渡内容（背景由 ReaderCanvasSurface 无页分支铺）。
        // 跳章过渡：居中显示目标章节的对照章节名（主字/辅字各自样式）+ 加载中；
        // 无当前页 = 内容层还没产出任何页（占位/过渡）：对齐上游外层浮层——阅读背景上
        // 居中显示「加载数据中…」（正文字号/颜色，对照旧 TextPage 默认文案）。
        // 消息页（ReadBook.msg）走画布普通页路径不经过这里。
        if (window.current == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                AppText(
                    text = stringResource(R.string.data_loading),
                    fontSize = readerSettings.bookConfig.textSize.sp,
                    color = Color(readerSettings.textColor),
                    textAlign = TextAlign.Center,
                )
            }
        }

        selectionMenu?.let { menuState ->
            ComposeTextActionMenu(
                state = menuState,
                book = book,
                onIntent = onIntent,
                onDismiss = { selectionMenu = null },
                expandTextMenu = expandTextMenu,
                textSelectMenuFilter = readerSettings.textSelectMenuFilter,
            )
        }

        // 朗读脱离提示（上游 ReadBookFloatingActionBar 行为，backlog 4.6）：脱离模式手动
        // 翻页离开朗读位置后出现；点击恢复跟随并跳回朗读位置（跨章/同章均不打断朗读）；
        // 翻回朗读所在页自动消失（跟随位恢复即重组隐藏）
        if (readAloudBarVisible &&
            readAloudDetached &&
            ReadBook.composeReadAloudPosition != null
        ) {
            SmallTonalButton(
                onClick = { ReadBook.backToSpeakingPosition() },
                text = stringResource(R.string.read_aloud_back_to_position),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 48.dp),
            )
        }
    }
}

/**
 * 采样系统栏与刘海的原始尺寸（px），供 [ReaderContentAvoidancePolicy] 做配置驱动避让。
 * 状态栏/导航栏走 getInsetsIgnoringVisibility——系统栏隐藏或显隐动画期间同样返回真实
 * 高度（对照 shutiao 的事件化采样），菜单开关不改变采样值；刘海取当前 dispatch 值。
 * GlobalLayout 采样 + data class 去重：稳态零重组，仅屏幕形状/配置变化写回。
 */
@Composable
private fun rememberReaderSystemBarInsets(): ReaderContentAvoidancePolicy.SystemBarInsets {
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val safeDrawingInsets = WindowInsets.safeDrawing
    val insetsSignal = with(density) {
        listOf(
            safeDrawingInsets.getLeft(this, layoutDirection),
            safeDrawingInsets.getTop(this),
            safeDrawingInsets.getRight(this, layoutDirection),
            safeDrawingInsets.getBottom(this),
        )
    }
    var barInsets by remember(configuration) {
        mutableStateOf(sampleReaderSystemBarInsets(view))
    }
    // 直接读取 safeDrawing 的 snapshot 边值作为 key，保证纯 insets 变化也重采样。
    // 采样本体仍走 getInsetsIgnoringVisibility；若只有系统栏显隐变化，忽略可见性的值相等，
    // state 不变，因此不会触发正文重排。
    LaunchedEffect(view, insetsSignal) {
        barInsets = sampleReaderSystemBarInsets(view)
    }
    DisposableEffect(view, configuration) {
        val observer = ViewTreeObserver.OnGlobalLayoutListener {
            barInsets = sampleReaderSystemBarInsets(view)
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(observer)
        onDispose { view.viewTreeObserver.removeOnGlobalLayoutListener(observer) }
    }
    return barInsets
}

private fun sampleReaderSystemBarInsets(
    view: View,
): ReaderContentAvoidancePolicy.SystemBarInsets {
    val rootInsets = ViewCompat.getRootWindowInsets(view)
    val cutout = rootInsets?.getInsets(WindowInsetsCompat.Type.displayCutout())
    return ReaderContentAvoidancePolicy.SystemBarInsets(
        statusBarTopPx = rootInsets
            ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())?.top ?: 0,
        navigationBarBottomPx = rootInsets
            ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0,
        cutoutLeftPx = cutout?.left ?: 0,
        cutoutTopPx = cutout?.top ?: 0,
        cutoutRightPx = cutout?.right ?: 0,
        cutoutBottomPx = cutout?.bottom ?: 0,
    )
}


