@file:OptIn(ExperimentalMaterial3AdaptiveApi::class)

package io.novelia.app.ui.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import androidx.navigation3.ui.NavDisplay
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.LocalTopBarInMotion
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** 位于列表栏内时，宿主页面应隐藏自己的侧栏，把宽度留给列表内容。 */
internal val LocalInListPane = staticCompositionLocalOf { false }
internal val LocalMainPaneWidthAnimating = staticCompositionLocalOf { false }

/** 当前左栏内容是否正作为预测返回的底层预览组合。 */

/** 详情栏在窗口坐标系中的真实边界，供嵌套响应式页面避免重复分栏。 */
internal data class DetailPaneBounds(
    val leftDp: Float,
    val widthDp: Float,
)

internal val LocalDetailPaneBounds = staticCompositionLocalOf<DetailPaneBounds?> { null }

internal fun detailPaneBoundsOf(
    layout: MainPaneLayout,
    progress: Float = 1f,
): DetailPaneBounds {
    val clampedProgress = progress.coerceIn(0f, 1f)
    return DetailPaneBounds(
        leftDp = layout.detailBounds.left +
            layout.detailBounds.width * (1f - clampedProgress),
        widthDp = layout.detailBounds.width,
    )
}

/** 两栏之间的沟槽宽度，与 Material 列表-详情规范一致。 */
private val PaneGap = MainPaneGap.dp

/** 左栏是首页这类「容器」时的宽度：它里面还有导航栏，比普通列表更需要空间。 */
private val ContainerPaneWidth = 420.dp

/** 左栏是普通列表时的宽度。 */
private val ListPaneWidth = 360.dp

private val MinDetailPaneWidth = 360.dp

/** 双栏展开/收起的专用动效时长，避免平板分栏沿用整页转场的拖沓时长。 */
internal const val PANE_EXPAND_DURATION_MILLIS = 260
internal const val PANE_COLLAPSE_DURATION_MILLIS = 220
private const val PANE_CONTENT_FADE_MILLIS = 180

/** 左栏宽度动画结束后，给书架卡片的边界动画留出收尾时间。 */
private const val PANE_BOUNDS_SETTLE_MILLIS = 200
internal val PaneEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * 把栈顶的详情目的地与它下面的列表目的地合成一个列表-详情双栏场景。
 *
 * 适用面由 entry metadata 决定，不限于某一对目的地：
 * - 内容详情：列表 + 纯详情。右栏只是当前左栏列表的详情展示器，连续打开相关书籍/文章时
 *   只替换右栏，左栏保持在最外层或最近的真正列表页；
 * - 系统结构页：`promotePane()`。设置、书源管理等页面打开子页时，把上一级提升为左栏；
 * - 首页容器（`containerPane()`）可同时作为内容列表和设置结构的根；
 * - `listAndDetailPane()` 只用于真正双角色的列表页，例如搜索、缓存、阅读记录。
 *
 * 导航仍完全由 Navigation 3 的 backStack 拥有：这里只在「够宽 + 这两个目的地相邻」时改变
 * **呈现方式**，返回键依旧是 NavDisplay 的 pop（关掉右栏，左栏留在屏上）。窄窗口时
 * `calculateScene` 返回 null，交给链上的 [androidx.navigation3.scene.SinglePaneSceneStrategy]，
 * 行为与本次改动前完全一致。
 *
 * 布局是手写的而不是 `ListDetailPaneScaffold`：静态窗格值的脚手架只在**同一个**脚手架实例内
 * 响应窗格值变化，而这里每次导航都会新建场景对象，拿不到「单栏 → 双栏」的过渡，左栏也就没有
 * 展开动画。进入判据由 [MainAdaptiveLayoutEnvironment] 的可用区域、窗格最低尺寸、
 * 导航侧栏占用和用户模式共同决定；分隔铰链使用静态区域，避免展开动画跨越遮挡。
 *
 * 动画只在**从单栏进入双栏**时播放左栏展开（见 [PaneArrival]）：在左栏上换一个条目、或者
 * 下钻到下一级（上一级挪到左栏）都只是换窗格内容，不该把整个双栏重新展开一遍。
 */
internal class ListDetailSceneStrategy(
    private val isEnabled: () -> Boolean,
    /** 被浮层覆盖仍然保留展开，只有目的地真正出栈才考虑收拢。 */
    private val isEntryRetained: (Any) -> Boolean = { true },
    /**
     * 当前完整导航栈的项数。
     *
     * 用来区分「为栈顶区域算场景」和「为覆盖层下面的剩余项递归算场景」：只有前者才能代表
     * 用户此刻看到的形态，拿它更新 [lastTopPair]；递归求解下层时更新会把状态写坏。
     */
    private val stackSize: () -> Int = { Int.MAX_VALUE },
    private val environment: () -> MainAdaptiveLayoutEnvironment? = { null },
    private val canCollapse: () -> Boolean = { true },
) : SceneStrategy<NavKey> {

    private val expansions = PaneExpansionAnimations()

    /** 上一次为栈顶区域算出的双栏组合；null 表示那一刻栈顶是单栏。 */
    private var topPairKey: Pair<Any, Any>? = null

    /** [topPairKey] 对应的到达方式。对同一组合的重复求解要沿用首次判定，不能当成「已停稳」。 */
    private var topPairArrival: PaneArrival = PaneArrival.Expand

    override fun SceneStrategyScope<NavKey>.calculateScene(
        entries: List<NavEntry<NavKey>>,
    ): Scene<NavKey>? {
        val isTopRegion = entries.size == stackSize()
        if (!isEnabled()) {
            if (isTopRegion) topPairKey = null
            return null
        }
        val pair = listDetailEntries(entries)
        if (entries.size in 1..2 &&
            entries.first().metadata[ContainerPaneKey] != null &&
            entries.first().metadata[DetailPaneKey] == null &&
            (entries.size == 1 || pair?.second?.metadata?.get(DynamicPairKey) != null)
        ) {
            val layout = environment()?.paneLayout(isContainer = true)
            if (layout != null && !layout.usesHinge) {
                if (isTopRegion) {
                    topPairKey = pair?.let { it.first.contentKey to it.second.contentKey }
                }
                return HomeSearchScene(entries, layout)
            }
        }
        if (pair == null) {
            if (isTopRegion) topPairKey = null
            return null
        }
        val pairKey = pair.first.contentKey to pair.second.contentKey
        val adaptiveEnvironment = environment()
        val layout = adaptiveEnvironment?.paneLayout(
            pair.first.metadata[ContainerPaneKey] != null,
        )
        if (adaptiveEnvironment != null && layout == null) return null
        val arrival = if (!isTopRegion) {
            PaneArrival.Settled
        } else if (pairKey == topPairKey) {
            topPairArrival
        } else {
            paneArrival(previous = topPairKey, next = pairKey).also {
                topPairKey = pairKey
                topPairArrival = it
            }
        }
        return ListDetailScene(
            listEntry = pair.first,
            detailEntry = pair.second,
            // Split predictive back is consumed inside the stable two-pane scene so Nav3 never
            // composes a second full-screen previous destination underneath it.
            previousEntries = emptyList(),
            expansion = expansions.state(
                key = pairKey,
                initialValue = if (arrival == PaneArrival.Expand) 0f else 1f,
            ),
            arrival = arrival,
            isEntryRetained = isEntryRetained,
            layout = layout,
            canCollapse = canCollapse,
        )
    }

    companion object {
        internal val ListPaneKey = object : NavMetadataKey<Unit> {}
        internal val DetailPaneKey = object : NavMetadataKey<Unit> {}
        internal val ContainerPaneKey = object : NavMetadataKey<Unit> {}
        internal val PromotePaneKey = object : NavMetadataKey<Unit> {}
        internal val ContainerChildPaneKey = object : NavMetadataKey<Unit> {}

        internal val DynamicPairKey = object : NavMetadataKey<Unit> {}

        /** 让该详情页作为右栏时使用独立的场景 key，返回时可播放收拢转场。 */
        internal fun dynamicPairKey(): Map<String, Any> =
            metadata { put(DynamicPairKey, Unit) }

        /** 列表栏候选 —— 「点一项进详情」的目的地，例如探索书单。 */
        internal fun listPane(): Map<String, Any> = metadata { put(ListPaneKey, Unit) }

        /** 详情栏候选 —— 承接列表选中项的目的地，例如书籍详情、设置子页。 */
        internal fun detailPane(): Map<String, Any> = metadata { put(DetailPaneKey, Unit) }

        /**
         * 既可当左栏又可当右栏的目的地。
         *
         * 这类页面在导航栈里既是上一级的目的地、又是下一级的容器（设置 → 设置子页、
         * 书源管理 → 书源编辑、阅读记录 → 总览），标双份后它们在上层相随时也能继续并排。
         */
        internal fun listAndDetailPane(): Map<String, Any> =
            metadata {
                put(ListPaneKey, Unit)
                put(DetailPaneKey, Unit)
            }

        /**
         * 结构下钻页：它进入右栏后，如果再打开子页，会把这页提升到左栏。
         * 设置、书源管理等系统页面使用这一类；内容详情不提升。
         */
        internal fun promotePane(): Map<String, Any> =
            metadata {
                put(ListPaneKey, Unit)
                put(DetailPaneKey, Unit)
                put(PromotePaneKey, Unit)
            }

        /**
         * 容器作用域内的子页：保持首页容器作为左栏，避免设置二级页挤掉全局导航栏。
         * 没有首页容器时仍回退到上一级，兼容直接打开设置子页的导航栈。
         */
        internal fun containerChildPane(): Map<String, Any> =
            metadata {
                put(ListPaneKey, Unit)
                put(DetailPaneKey, Unit)
                put(ContainerChildPaneKey, Unit)
            }

        /** 首页容器：可以当左栏，且左栏要按容器的宽度（内含导航栏）留空间。 */
        internal fun containerPane(): Map<String, Any> =
            metadata {
                put(ListPaneKey, Unit)
                put(ContainerPaneKey, Unit)
            }
    }
}

/**
 * 根据栈顶详情找出它所属的左栏。
 *
 * - 纯内容详情从栈中向前找最近的真实列表页；因此详情 A → 详情 B 不会把 A 提升为左栏，
 *   而“设置 → 缓存列表 → 书详情”会保持缓存列表在左栏。
 * - 设置等 `promotePane()` 页面采用结构下钻：直接使用紧邻的上一项作为左栏；
 *   设置子页通过 `containerChildPane()` 继续归属首页容器，保留全局导航栏。
 *
 * 识别完全依赖 entry metadata，不依赖 `contentKey` 的路由类型。
 */
internal fun listDetailEntries(
    entries: List<NavEntry<NavKey>>,
): Pair<NavEntry<NavKey>, NavEntry<NavKey>>? {
    if (entries.size < 2) return null
    val detail = entries.last()
    if (detail.metadata[ListDetailSceneStrategy.DetailPaneKey] == null) return null

    val list = if (detail.metadata[ListDetailSceneStrategy.ContainerChildPaneKey] != null) {
        // Settings children stay owned by the home container so the global navigation rail
        // remains visible. Direct entry without a container still falls back to its parent.
        entries.dropLast(1).lastOrNull {
            it.metadata[ListDetailSceneStrategy.ContainerPaneKey] != null
        } ?: entries[entries.lastIndex - 1]
    } else if (detail.metadata[ListDetailSceneStrategy.PromotePaneKey] != null) {
        // Structural drilldown (Source management, etc.): the previous destination becomes
        // the left pane when its child opens.
        entries[entries.lastIndex - 1]
    } else {
        // Content detail (BookInfo/forum article): replace the right-hand viewer while keeping
        // the nearest owning list. Detail-only pages are skipped, so Book A -> related Book B
        // never promotes Book A into the left pane.
        entries.dropLast(1).lastOrNull { entry ->
            entry.metadata[ListDetailSceneStrategy.ListPaneKey] != null
        }
    }
    return list?.takeIf {
        it.metadata[ListDetailSceneStrategy.ListPaneKey] != null
    }?.let { it to detail }
}

/**
 * 左栏宽度：容器比列表宽，且要给右栏留下可用宽度。
 *
 * 抽成纯函数是为了能在单测里钉住宽度策略——真机上「左栏够不够放导航栏」只靠肉眼确认。
 */
internal fun listPaneWidthOf(totalWidth: Dp, isContainer: Boolean): Dp {
    val preferred = if (isContainer) ContainerPaneWidth else ListPaneWidth
    val upperBound = (totalWidth - PaneGap - MinDetailPaneWidth).coerceAtLeast(ListPaneWidth)
    return preferred.coerceAtMost(upperBound)
}


/**
 * The split scene keeps the current left-pane width while it owns predictive back. Normal pane
 * entrance/exit still interpolates from the full-width single pane.
 */
internal fun resolveListPaneWidthDp(
    layout: MainPaneLayout,
    expansionProgress: Float,
    predictiveBackProgress: Float,
): Float {
    if (predictiveBackProgress > 0f) return layout.listBounds.width
    val contentWidth = layout.detailBounds.right - layout.listBounds.left
    val progress = expansionProgress.coerceIn(0f, 1f)
    return contentWidth + (layout.listBounds.width - contentWidth) * progress
}

internal data class SplitDetailBackMotion(
    val translationFraction: Float,
    val scale: Float,
    val alpha: Float,
)

/** Subtle recession of the detail pane while the split owns predictive back. */
internal fun splitDetailBackMotion(progress: Float): SplitDetailBackMotion {
    val clamped = progress.coerceIn(0f, 1f)
    return SplitDetailBackMotion(
        translationFraction = clamped * 0.035f,
        scale = 1f - clamped * 0.015f,
        alpha = 1f - clamped * 0.12f,
    )
}

/** 双栏相对上一次栈顶形态的到达方式，决定要不要播左栏展开动画。 */
internal enum class PaneArrival {
    /** 从单栏进来：左栏从占满窗口收到窗格宽度，右栏从右侧滑入。 */
    Expand,

    /** 左栏没变、只换了右栏：直接在原位替换右栏内容（「我的」里连着点不同条目就是这种）。 */
    Swap,

    /** 上一层的右栏成了这一层的左栏：左栏内容下推，右栏换成下一级（下钻二级页面）。 */
    Promote,

    /** 组合与上一次无关：直接落到目标形态，不做形变。 */
    Replace,

    /** 与上一次是同一组合：维持现状，不重播动画。 */
    Settled,
}

/**
 * 纯函数版本的位置判定，方便在单测里穷举这几种关系。
 *
 * [previous] 为 null 表示上一次栈顶是单栏（或者刚进进程）。
 */
internal fun paneArrival(
    previous: Pair<Any, Any>?,
    next: Pair<Any, Any>,
): PaneArrival = when {
    previous == next -> PaneArrival.Settled
    previous == null -> PaneArrival.Expand
    previous.first == next.first -> PaneArrival.Swap
    previous.second == next.first -> PaneArrival.Promote
    else -> PaneArrival.Replace
}

internal data class HomeSearchScene(
    override val entries: List<NavEntry<NavKey>>,
    private val layout: MainPaneLayout,
) : Scene<NavKey> {
    override val key = entries.first().contentKey
    override val previousEntries = entries.dropLast(1)

    override val content: @Composable () -> Unit = {
        val search = entries.getOrNull(1)
        val transition = updateTransition(search, label = "homeSearchPane")
        val expansion by transition.animateFloat(
            transitionSpec = {
                tween(
                    if (targetState == null) PANE_COLLAPSE_DURATION_MILLIS else PANE_EXPAND_DURATION_MILLIS,
                    easing = PaneEasing,
                )
            },
            label = "homeSearchWidth",
        ) { if (it == null) 0f else 1f }
        val changing = transition.isRunning || transition.currentState != transition.targetState
        var settling by remember { mutableStateOf(false) }
        LaunchedEffect(changing) {
            if (changing) {
                settling = true
            } else if (settling) {
                val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
                delay((PANE_BOUNDS_SETTLE_MILLIS * scale).toLong())
                settling = false
            }
        }
        val widthAnimating = changing || settling
        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .background(LegadoTheme.colorScheme.background)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .layout { measurable, constraints ->
                        val full = constraints.maxWidth
                        val compact = layout.listBounds.right.dp.roundToPx().coerceAtMost(full)
                        val width = full - ((full - compact) * expansion.coerceIn(0f, 1f)).roundToInt()
                        val placeable = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                        layout(full, constraints.maxHeight) { placeable.place(0, 0) }
                    }
                    .clipToBounds()
            ) {
                CompositionLocalProvider(
                    LocalInListPane provides (search != null),
                    LocalMainPaneWidthAnimating provides widthAnimating,
                    LocalTopBarInMotion provides widthAnimating,
                ) {
                    entries.first().Content()
                }
            }
            val bounds = layout.detailBounds
            transition.AnimatedContent(
                modifier = Modifier
                    .absoluteOffset(bounds.left.dp, bounds.top.dp)
                    .width(bounds.width.dp)
                    .height(bounds.height.dp)
                    .clipToBounds()
                    .consumeWindowInsets(mainAdaptiveInsets)
                    .graphicsLayer {
                        translationX = (size.width * (1f - expansion.coerceIn(0f, 1f)))
                            .roundToInt()
                            .toFloat()
                    },
                contentKey = { it?.contentKey },
                transitionSpec = {
                    (fadeIn(
                        animationSpec = tween(PANE_EXPAND_DURATION_MILLIS, easing = PaneEasing),
                        initialAlpha = 0.72f,
                    ) togetherWith fadeOut(
                        animationSpec = tween(PANE_COLLAPSE_DURATION_MILLIS, easing = PaneEasing),
                    )) using null
                },
            ) { entry ->
                CompositionLocalProvider(
                    LocalTopBarInMotion provides widthAnimating,
                ) {
                    entry?.Content()
                }
            }
        }
    }
}
internal data class ListDetailScene(
    private val listEntry: NavEntry<NavKey>,
    private val detailEntry: NavEntry<NavKey>,
    override val previousEntries: List<NavEntry<NavKey>>,
    private val expansion: Animatable<Float, AnimationVector1D>,
    /** 到达方式；对导航测试可见，动画本身只读它。 */
    internal val arrival: PaneArrival,
    private val isEntryRetained: (Any) -> Boolean,
    internal val layout: MainPaneLayout? = null,
    private val canCollapse: () -> Boolean = { true },
) : Scene<NavKey> {

    // 同级选择只更新右栏，保持 Scene 和左栏的组合身份；下钻才更换左栏身份。
    // 同级选择只更新右栏，保持 Scene 和左栏的组合身份；搜索这类动态详情使用独立 key。
    override val key: Any = if (detailEntry.metadata[ListDetailSceneStrategy.DynamicPairKey] != null) {
        listEntry.contentKey to detailEntry.contentKey
    } else {
        listEntry.contentKey
    }

    /**
     * 两个目的地都由本场景消费：NavDisplay 据此给它们各自的条目生命周期与 ViewModelStore，
     * 因此列表和详情的 ViewModel 互不干扰（详情仍使用 `"BookInfo:<bookUrl>"` 那份 key）。
     */
    override val entries: List<NavEntry<NavKey>> = listOf(listEntry, detailEntry)

    // Ordinary single-page overrides (e.g. book info) cannot animate both panes across a hinge.
    override val metadata: Map<String, Any> = PaneSceneMetadata

    override val content: @Composable () -> Unit = {
        val isContainer = listEntry.metadata[ListDetailSceneStrategy.ContainerPaneKey] != null
        val expanded = isEntryRetained(detailEntry.contentKey) || !canCollapse()
        LaunchedEffect(expanded, arrival, expansion, layout?.usesHinge) {
            when {
                // 只有从单栏进来才播展开：换右栏内容、下钻一级都保持已展开的左栏。
                expanded && arrival == PaneArrival.Expand && layout?.usesHinge != true -> {
                    expansion.snapTo(0f)
                    expansion.animateTo(
                        1f,
                        tween(PANE_EXPAND_DURATION_MILLIS, easing = PaneEasing),
                    )
                }

                expanded -> expansion.snapTo(1f)

                // 返回时收回：右栏滑出、左栏重新占满，下层已恢复成单栏的同一页面。
                else -> expansion.animateTo(
                    0f,
                    tween(PANE_COLLAPSE_DURATION_MILLIS, easing = PaneEasing),
                )
            }
        }
        val progress = expansion.value.coerceIn(0f, 1f)
        val predictiveBackProgress =
            LocalSplitBackPreviewState.current?.progressFraction?.coerceIn(0f, 1f) ?: 0f
        val detailBackMotion = splitDetailBackMotion(predictiveBackProgress)
        val widthAnimating = predictiveBackProgress > 0f ||
            (expanded && progress < 1f) ||
            (!expanded && progress > 0f)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .background(LegadoTheme.colorScheme.background)
        ) {
            // Pane bodies own their vertical MD3 insets. Consuming all system bars here
            // leaves the moved-out home entry with a zero top inset after a detail pops.
            val paneInsets = mainAdaptiveInsets.only(WindowInsetsSides.Horizontal)
            val totalWidth = maxWidth
            val fallbackListWidth = listPaneWidthOf(totalWidth, isContainer)
            val detailWidth = (totalWidth - fallbackListWidth - PaneGap).coerceAtLeast(0.dp)
            val paneLayout = layout ?: MainPaneLayout(
                Rect(0f, 0f, fallbackListWidth.value, maxHeight.value),
                Rect(totalWidth.value - detailWidth.value, 0f, totalWidth.value, maxHeight.value),
                usesHinge = false,
            )
            val visibleProgress = if (paneLayout.usesHinge) 1f else progress
            val listWidth = resolveListPaneWidthDp(
                layout = paneLayout,
                expansionProgress = visibleProgress,
                predictiveBackProgress = predictiveBackProgress,
            )
            Box(
                modifier = Modifier
                    .absoluteOffset(paneLayout.listBounds.left.dp, paneLayout.listBounds.top.dp)
                    .width(listWidth.dp)
                    .height(paneLayout.listBounds.height.dp)
                    .clipToBounds()
                    .consumeWindowInsets(paneInsets)
            ) {
                CompositionLocalProvider(
                    LocalInListPane provides true,
                    LocalMainPaneWidthAnimating provides widthAnimating,
                    LocalTopBarInMotion provides widthAnimating,
                ) {
                    // 换左栏内容（下钻时上一级挪到左边）用一次淡入淡出过渡，而不是整屏重播展开。
                    AnimatedContent(
                        targetState = listEntry,
                        contentKey = { it.contentKey },
                        transitionSpec = { PaneContentTransition },
                        label = "listPaneContent",
                    ) { entry -> entry.Content() }
                }
            }
            // 右栏按最终宽度布局后整体平移进来：动画过程中它内部不会跟着换行重排。
            Box(
                modifier = Modifier
                    .absoluteOffset(paneLayout.detailBounds.left.dp, paneLayout.detailBounds.top.dp)
                    .width(paneLayout.detailBounds.width.dp)
                    .height(paneLayout.detailBounds.height.dp)
                    .clipToBounds()
                    .consumeWindowInsets(paneInsets)
                    .graphicsLayer {
                        translationX = size.width *
                            ((1f - visibleProgress) + detailBackMotion.translationFraction)
                        scaleX = detailBackMotion.scale
                        scaleY = detailBackMotion.scale
                        alpha = detailBackMotion.alpha
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
            ) {
                CompositionLocalProvider(
                    LocalDetailPaneBounds provides detailPaneBoundsOf(paneLayout, visibleProgress),
                    LocalTopBarInMotion provides widthAnimating,
                ) {
                    AnimatedContent(
                        targetState = detailEntry,
                        contentKey = { it.contentKey },
                        transitionSpec = { PaneContentTransition },
                        label = "detailPaneContent",
                    ) { entry -> entry.Content() }
                }
            }
        }
    }
}

/** 窗格内容互换时的过渡：只做淡入淡出，几何形态由展开进度单独负责。 */
private val PaneContentTransition =
    fadeIn(tween(PANE_CONTENT_FADE_MILLIS, easing = PaneEasing)) togetherWith
        fadeOut(tween(PANE_CONTENT_FADE_MILLIS, easing = PaneEasing))

private val PaneSceneMetadata = metadata {
    put(NavDisplay.TransitionKey) { EnterTransition.None togetherWith ExitTransition.None }
    put(NavDisplay.PopTransitionKey) {
        if (targetState is ListDetailScene || (initialState as? ListDetailScene)?.layout?.usesHinge == true) {
            EnterTransition.None togetherWith ExitTransition.None
        } else if (targetState.entries.size == 2 &&
            targetState.entries.last().metadata[ListDetailSceneStrategy.DynamicPairKey] != null
        ) {
            EnterTransition.None togetherWith slideOutHorizontally(
                tween(PANE_COLLAPSE_DURATION_MILLIS, easing = PaneEasing),
            ) { it }
        } else {
            EnterTransition.None togetherWith fadeOut(
                tween(PANE_COLLAPSE_DURATION_MILLIS, easing = PaneEasing),
                targetAlpha = 1f,
            )
        }
    }
    put(NavDisplay.PredictivePopTransitionKey) { _ ->
        // Upstream keeps Split geometry fixed during the gesture: no page-scale/crop. The detail
        // pane and its top bar only fade in place, then the normal pop retracts the panes.
        EnterTransition.None togetherWith fadeOut(
            tween(PANE_COLLAPSE_DURATION_MILLIS, easing = PaneEasing)
        )
    }
}

/**
 * 每对目的地的展开进度。
 *
 * 状态必须挂在策略上、按场景复用：NavDisplay 每次重算场景都会新建场景对象，把
 * [Animatable] 放进场景对象会让已经停稳的双栏在每次重组时跳回全屏再展开一次。
 *
 * [initialValue] 让「换右栏内容 / 下钻一级」直接以已展开状态开始，不重播展开。
 */
private class PaneExpansionAnimations {
    private val byKey = LinkedHashMap<Any, Animatable<Float, AnimationVector1D>>()

    fun state(key: Any, initialValue: Float): Animatable<Float, AnimationVector1D> {
        byKey.remove(key)?.let {
            byKey[key] = it
            return it
        }
        val animation = Animatable(initialValue)
        byKey[key] = animation
        // 转场期间最多同时存在两个双栏场景，留几份足够，避免长会话里无限增长。
        while (byKey.size > 4) {
            byKey.remove(byKey.keys.first())
        }
        return animation
    }
}

/** Selecting from the Settings list replaces the current detail instead of stacking categories. */
internal fun selectSettingsChild(backStack: MutableList<NavKey>, route: NavKey) {
    val rootIndex = backStack.indexOfLast { it == MainRouteSettings }
    if (rootIndex >= 0) {
        while (backStack.lastIndex > rootIndex) backStack.removeAt(backStack.lastIndex)
    }
    backStack.add(route)
}

/** Search results replace the current detail while keeping the search list as the parent pane. */
internal fun selectSettingsSearchResult(backStack: MutableList<NavKey>, route: NavKey) {
    val searchIndex = backStack.indexOfLast { it == MainRouteSettingsSearch }
    if (searchIndex < 0) {
        backStack.add(route)
        return
    }
    while (backStack.lastIndex > searchIndex) {
        backStack.removeAt(backStack.lastIndex)
    }
    backStack.add(route)
}
