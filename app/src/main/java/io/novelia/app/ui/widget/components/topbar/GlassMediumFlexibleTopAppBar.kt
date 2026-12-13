package io.novelia.app.ui.widget.components.topbar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.Alignment
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.MiuixBlurredTopBar
import io.novelia.app.ui.theme.LocalHazeState
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.theme.responsiveHazeEffect
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import io.novelia.app.ui.widget.components.GlassDefaults
import io.novelia.app.ui.widget.components.coui.AppCouiTopBar
import io.novelia.app.ui.widget.components.coui.CouiGlassScrollBehavior
import io.novelia.app.ui.widget.components.mochi.AppMochiTitleBar
import io.novelia.app.ui.widget.components.text.AdaptiveAnimatedText
import io.novelia.app.ui.widget.components.text.AnimatedTextLine
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults as MiuixTopBarDefaults
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar

/**
 * OxygenX 的默认大顶栏是 265dp；Novelia 的页面动作槽与标题同排，
 * 继续使用满高会在标题下留下明显空档，因此普通页固定为中等折叠栏高度。
 */
private val OxygenMediumTopAppBarHeight = 160.dp

/** Reserve enough room for Samsung/custom font metrics so subtitle descenders are not clipped. */
private val FlexibleSubtitleSafetyExtraHeight = 16.dp

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun GlassMediumFlexibleTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    useCharMode: Boolean = false,
    subtitle: String? = null,
    titleContent: (@Composable () -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    scrollBehavior: GlassTopAppBarScrollBehavior? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable (ColumnScope.() -> Unit)? = null
) {

    val hazeState = LocalHazeState.current
    val composeEngine = LegadoTheme.composeEngine
    val resolvedNavigationIcon: @Composable () -> Unit = navigationIcon ?: {}
    if (composeEngine == ComposeEngine.Oxygen) {
        io.oxygenx.material3.ProvideMaterial3Content {
            Column(modifier.windowInsetsPadding(TopAppBarDefaults.windowInsets)) {
                val label: @Composable () -> Unit = titleContent ?: {
                    io.novelia.app.ui.widget.components.text.AppText(
                        text = title,
                        style = io.oxygenx.theme.OxygenTheme.textStyle,
                        color = io.oxygenx.theme.OxygenTheme.contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val secondary: (@Composable () -> Unit)? = subtitle
                    ?.takeIf { it.isNotBlank() }
                    ?.let { value ->
                        {
                            io.novelia.app.ui.widget.components.text.AppText(
                                text = value,
                                style = io.oxygenx.theme.OxygenTheme.textStyle,
                                color = io.oxygenx.theme.OxygenTheme.contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                if (ThemeConfig.useFlexibleTopAppBar) {
                    val oxygenExpandedHeight = if (!subtitle.isNullOrBlank()) {
                        OxygenMediumTopAppBarHeight + FlexibleSubtitleSafetyExtraHeight
                    } else {
                        OxygenMediumTopAppBarHeight
                    }
                    io.oxygenx.ui.navigation.LargeTopAppBar(
                        modifier = Modifier.heightIn(max = oxygenExpandedHeight),
                        title = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    label()
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                                ) {
                                    actions()
                                }
                            }
                        },
                        subtitle = secondary,
                        navigationIcon = navigationIcon,
                        state = (scrollBehavior as? OxygenGlassScrollBehavior)?.oxygenState,
                    )
                } else {
                    io.oxygenx.ui.navigation.TopAppBar(
                        title = label,
                        subtitle = secondary,
                        navigationIcon = navigationIcon,
                        actions = actions,
                    )
                }
                bottomContent?.invoke(this)
            }
        }
        return
    }

    if (composeEngine == ComposeEngine.Coui && ThemeResolver.isCouiSupported()) {
        AppCouiTopBar(
            title = title,
            modifier = modifier,
            navigationIcon = resolvedNavigationIcon,
            actions = actions,
            subtitle = subtitle,
            useCharMode = useCharMode,
            titleContent = titleContent,
            expanded = ThemeConfig.useFlexibleTopAppBar,
            scrollBehavior = scrollBehavior,
            bottomContent = bottomContent,
        )
        return
    }
    if (composeEngine == ComposeEngine.Mochi) {
        Column(modifier) {
            AppMochiTitleBar(
                title = title,
                subtitle = subtitle,
                titleContent = titleContent,
                navigationIcon = resolvedNavigationIcon,
                actions = actions,
                scrollBehavior = scrollBehavior,
                expandable = true,
            )
            bottomContent?.invoke(this)
        }
        return
    }
    if (composeEngine == ComposeEngine.Miuix && titleContent == null) {
        val nativeSubtitle = subtitle?.takeIf { it.isNotBlank() }.orEmpty()
        val miuixBehavior = (scrollBehavior as? MiuixGlassScrollBehavior)?.miuixBehavior
        val contentModifier = Modifier.windowInsetsPadding(appTopBarWindowInsets())
        MiuixNativeTopBar(
            title = title,
            modifier = modifier,
            contentModifier = contentModifier,
            subtitle = nativeSubtitle,
            scrollBehavior = miuixBehavior,
            navigationIcon = resolvedNavigationIcon,
            actions = actions,
            onTitleClick = onTitleClick,
            bottomContent = { if (bottomContent != null) Column(content = bottomContent) },
        ) {
            MiuixBlurredTopBar(
                modifier.background(GlassTopAppBarDefaults.getMiuixAppBarColor()),
                miuixBehavior,
            ) {
                Column {
                    MiuixTopAppBar(
                        modifier = contentModifier,
                        title = title,
                        subtitle = nativeSubtitle,
                        navigationIcon = resolvedNavigationIcon,
                        actions = actions,
                        color = Color.Transparent,
                        defaultWindowInsetsPadding = false,
                        scrollBehavior = miuixBehavior,
                        onTitleClick = onTitleClick,
                    )
                    bottomContent?.invoke(this)
                }
            }
        }
        return
    }
    val isMiuix = composeEngine == ComposeEngine.Miuix

    val containerColor = if (!isMiuix) {
        GlassDefaults.secondaryColorOr { GlassTopAppBarDefaults.containerColor() }
    } else {
        GlassDefaults.secondaryColorOr { GlassTopAppBarDefaults.getMiuixAppBarColor() }
    }

    val scrolledColor = if (!isMiuix) {
        GlassDefaults.secondaryColorOr { GlassTopAppBarDefaults.scrolledContainerColor() }
    } else {
        GlassDefaults.secondaryColorOr { GlassTopAppBarDefaults.getMiuixAppBarColor() }
    }

    val animatedColor = if (!isMiuix) {
        val fraction = scrollBehavior?.collapsedFraction ?: 0f
        lerp(containerColor, scrolledColor, fraction)
    } else {
        containerColor
    }

    val finalModifier = if (hazeState != null) {
        modifier
            .background(color = animatedColor)
            .responsiveHazeEffect(state = hazeState)
    } else {
        modifier.background(color = animatedColor)
    }

    val transparentColors = TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        scrolledContainerColor = Color.Transparent
    )
    val subtitleText = subtitle?.takeIf { it.isNotBlank() }

    // titleContent 替换了标题位，却拿不到 M3 flexible 顶栏的标题字号；
    // 这里按折叠进度在 展开标题字号 ↔ 收起标题字号 间插值，供 M3 flexible 分支提供；
    // pinned 分支无折叠区间（fraction 恒 0），直接用收起样式（见下方 TopAppBar 分支）。
    val collapsedFraction = scrollBehavior?.collapsedFraction ?: 0f
    val expandedTitleStyle = LegadoTheme.typography.headlineMedium
    val collapsedTitleStyle = LegadoTheme.typography.titleLarge
    val titleContentStyle =
        lerpTitleStyle(expandedTitleStyle, collapsedTitleStyle, collapsedFraction)

    Column(
        modifier = finalModifier
    ) {
        when {
            isMiuix -> {
                if (titleContent != null) {
                    // Miuix 大标题区只接受字符串标题，无法插入组合内容；
                    // 改用紧凑条 + 自绘大标题行：titleContent 获得与页面大标题
                    // 同级的位置与字号（headlineLarge = Miuix title1），
                    // 且左缘与 adaptiveHorizontalPaddingTab 的 Tab 行（24dp）对齐。
                    // 上滑时大标题行随折叠进度收起（字号同步向收起字号插值），
                    // 紧凑条内淡入小号切换。
                    val miuixBehavior = (scrollBehavior as? MiuixGlassScrollBehavior)?.miuixBehavior
                    val expandedRowHeight = 52.dp
                    // SmallTopAppBar 自身没有可折叠区，不会设置折叠区间；
                    // 手动把自绘标题行高度声明为可折叠量，供 nestedScroll 驱动。
                    val density = LocalDensity.current
                    SideEffect {
                        miuixBehavior?.state?.heightOffsetLimit =
                            -with(density) { expandedRowHeight.toPx() }
                    }
                    val miuixFraction =
                        (miuixBehavior?.state?.collapsedFraction ?: 0f).coerceIn(0f, 1f)
                    val miuixTitleStyle = lerpTitleStyle(
                        LegadoTheme.typography.headlineLarge,
                        collapsedTitleStyle,
                        miuixFraction,
                    )

                    // Miuix SmallTopAppBar 的 title 槽只接受字符串（且居中）、导航图标槽固定左缘；
                    // 折叠后的 titleContent 用覆盖行按标题线（SmallTopAppBarCenterHeight/2）居中，
                    // 与其他页面收起后的标题位置一致；导航图标保留原槽位。
                    Box(
                        modifier = Modifier.windowInsetsPadding(
                            // 预留固定状态栏空间（不随可见性动画），与 Material 路径对齐，
                            // 避免从隐藏状态栏的页面返回时顶栏/内容被推下去。
                            appTopBarWindowInsets()
                        )
                    ) {
                        SmallTopAppBar(
                            title = "",
                            navigationIcon = resolvedNavigationIcon,
                            actions = {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    actions()
                                }
                            },
                            color = Color.Transparent,
                            defaultWindowInsetsPadding = false,
                            navigationIconPadding = 0.dp,
                            actionIconPadding = 0.dp,
                            // 不把 scrollBehavior 传给 SmallTopAppBar：它会把折叠区间清零，
                            // 覆盖上面声明的自绘标题行高度；滚动连接挂在 Scaffold 层不依赖顶栏。
                        )
                        if (miuixFraction > 0.02f) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(MiuixTopBarDefaults.SmallTopAppBarCenterHeight)
                                    .alpha(miuixFraction),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CompositionLocalProvider(
                                    LocalTextStyle provides collapsedTitleStyle
                                ) {
                                    titleContent()
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(
                                androidx.compose.ui.unit.lerp(
                                    expandedRowHeight,
                                    0.dp,
                                    miuixFraction,
                                ),
                            )
                            .clipToBounds()
                            .padding(start = 24.dp, end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CompositionLocalProvider(
                            LocalTextStyle provides miuixTitleStyle,
                        ) {
                            titleContent()
                        }
                    }
                } else {
                    // 同上：固定状态栏空间，避免返回时内容下移
                    MiuixTopAppBar(
                        modifier = Modifier.windowInsetsPadding(
                            appTopBarWindowInsets()
                        ),
                        title = title,
                        subtitle = subtitleText.orEmpty(),
                        navigationIcon = {
                            resolvedNavigationIcon()
                        },
                        actions = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                actions()
                            }
                        },
                        color = Color.Transparent,
                        defaultWindowInsetsPadding = false,
                        scrollBehavior = (scrollBehavior as? MiuixGlassScrollBehavior)?.miuixBehavior,
                        navigationIconPadding = 0.dp,
                        actionIconPadding = 0.dp,
                    )
                }
            }

            else -> {
                if (ThemeConfig.useFlexibleTopAppBar) {
                MediumFlexibleTopAppBar(
                    modifier = modifier,
                    expandedHeight = if (subtitleText != null) {
                        TopAppBarDefaults.MediumFlexibleAppBarWithSubtitleExpandedHeight +
                            FlexibleSubtitleSafetyExtraHeight
                    } else {
                        TopAppBarDefaults.MediumFlexibleAppBarWithoutSubtitleExpandedHeight
                    },
                    title = {
                        if (titleContent != null) {
                            CompositionLocalProvider(LocalTextStyle provides titleContentStyle) {
                                titleContent()
                            }
                        } else {
                            AdaptiveAnimatedText(
                                text = title,
                                useCharMode = useCharMode,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                        subtitle = subtitleText?.let { text ->
                            {
                                AnimatedTextLine(text = text)
                            }
                        },
                        navigationIcon = resolvedNavigationIcon,
                        actions = {
                            Box(modifier = Modifier.padding(end = 12.dp)) {
                                TopBarActionsRow { actions() }
                            }
                        },
                        scrollBehavior = (scrollBehavior as? M3GlassScrollBehavior)?.m3Behavior,
                        colors = transparentColors,
                        windowInsets = appTopBarWindowInsets(),
                    )
                } else {
                TopAppBar(
                    modifier = Modifier,
                    title = {
                        if (titleContent != null) {
                            // pinned 无折叠区间（collapsedFraction 恒 0），插值样式会停在
                            // 展开态大字号；紧凑条直接给收起字号。
                            CompositionLocalProvider(LocalTextStyle provides collapsedTitleStyle) {
                                titleContent()
                            }
                        } else {
                            Column {
                                AdaptiveAnimatedText(
                                    text = title,
                                    useCharMode = useCharMode,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                subtitleText?.let { text ->
                                    AnimatedTextLine(
                                        text = text,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            }
                        },
                        navigationIcon = resolvedNavigationIcon,
                        actions = {
                            Box(modifier = Modifier.padding(end = 12.dp)) {
                                TopBarActionsRow { actions() }
                            }
                        },
                        scrollBehavior = (scrollBehavior as? M3GlassScrollBehavior)?.m3Behavior,
                        colors = transparentColors,
                        windowInsets = appTopBarWindowInsets(),
                    )
                }
            }
        }

        bottomContent?.invoke(this)
    }
}

/** 在展开/收起标题样式间按折叠进度插值 fontSize 与 lineHeight。 */
private fun lerpTitleStyle(
    expanded: TextStyle,
    collapsed: TextStyle,
    fraction: Float,
): TextStyle = expanded.copy(
    fontSize = if (
        expanded.fontSize != TextUnit.Unspecified &&
        collapsed.fontSize != TextUnit.Unspecified
    ) {
        androidx.compose.ui.unit.lerp(expanded.fontSize, collapsed.fontSize, fraction)
    } else {
        expanded.fontSize
    },
    lineHeight = if (
        expanded.lineHeight != TextUnit.Unspecified &&
        collapsed.lineHeight != TextUnit.Unspecified
    ) {
        androidx.compose.ui.unit.lerp(expanded.lineHeight, collapsed.lineHeight, fraction)
    } else {
        expanded.lineHeight
    },
)

object GlassTopAppBarDefaults {

    @Composable
    fun getMiuixAppBarColor(): Color {
        val baseColor = GlassDefaults.secondaryColorOr { MiuixTheme.colorScheme.surface }
        return GlassDefaults.glassColor(
            noBlurColor = baseColor,
            blurAlpha = GlassDefaults.TransparentAlpha
        )
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun defaultScrollBehavior(): GlassTopAppBarScrollBehavior {
        val composeEngine = ThemeConfig.composeEngine
        val resolvedEngine = ThemeResolver.resolveComposeEngine(composeEngine)

        return if (resolvedEngine == ComposeEngine.Oxygen && ThemeConfig.useFlexibleTopAppBar) {
            val state = io.oxygenx.ui.navigation.rememberTopAppBarState()
            remember(state) { OxygenGlassScrollBehavior(state) }
        } else if (ThemeResolver.isMiuixEngine(composeEngine)) {
            MiuixGlassScrollBehavior(MiuixScrollBehavior())
        } else if (
            ThemeResolver.resolveComposeEngine(composeEngine) == ComposeEngine.Coui &&
            ThemeConfig.useFlexibleTopAppBar
        ) {
            // COUI 顶栏恒为玻璃材质，enableBlur 不再影响滚动行为。
            CouiGlassScrollBehavior(CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior())
        } else if (ThemeConfig.useFlexibleTopAppBar) {
            M3GlassScrollBehavior(TopAppBarDefaults.exitUntilCollapsedScrollBehavior())
        } else {
            M3GlassScrollBehavior(TopAppBarDefaults.pinnedScrollBehavior())
        }
    }

    @Composable
    fun glassColors(): TopAppBarColors {

        val containerBaseColor = GlassDefaults.secondaryColorOr {
            MaterialTheme.colorScheme.surface
        }
        val containerColor = GlassDefaults.glassColor(
            noBlurColor = containerBaseColor,
            blurAlpha = GlassDefaults.TransparentAlpha
        )

        val scrolledBaseColor = GlassDefaults.secondaryColorOr {
            MaterialTheme.colorScheme.surfaceContainer
        }
        val scrolledContainerColor = if (ThemeConfig.enableBlur) {
            scrolledBaseColor.copy(alpha = GlassDefaults.TransparentAlpha)
        } else {
            scrolledBaseColor
        }

        return TopAppBarDefaults.topAppBarColors(
            containerColor = applyTopBarOpacity(containerColor),
            scrolledContainerColor = applyTopBarOpacity(scrolledContainerColor)
        )
    }

    @Composable
    fun containerColor(): Color {
        val baseColor = GlassDefaults.secondaryColorOr { MaterialTheme.colorScheme.surface }
        val glassColor = GlassDefaults.glassColor(
            noBlurColor = baseColor,
            blurAlpha = GlassDefaults.TransparentAlpha
        )
        return applyTopBarOpacity(glassColor)
    }

    @Composable
    fun scrolledContainerColor(): Color {
        val baseColor = GlassDefaults.secondaryColorOr {
            MaterialTheme.colorScheme.surfaceContainer
        }
        val glassColor = GlassDefaults.glassColor(
            noBlurColor = baseColor,
            blurAlpha = GlassDefaults.TransparentAlpha
        )
        return applyTopBarOpacity(glassColor)
    }

    @Composable
    fun controlContainerColor(): Color {
        val baseColor = GlassDefaults.glassColor(
            noBlurColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            blurAlpha = GlassDefaults.DefaultBlurAlpha
        )
        return applyTopBarOpacity(baseColor)
    }

    private fun applyTopBarOpacity(color: Color): Color {
        val opacity = (ThemeConfig.topBarOpacity.coerceIn(0, 100)) / 100f
        return color.copy(alpha = (color.alpha * opacity).coerceIn(0f, 1f))
    }
}

