package io.novelia.app.ui.book.info

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.capsule.ContinuousCapsule
import io.novelia.app.R
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.main.webBookSharedBounds
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.bottombar.SplitPaneBottomBarDock
import io.novelia.app.ui.widget.components.card.TextCard
import io.novelia.app.ui.widget.components.text.AppText

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NoveliaWebBookInfoBody(
    detail: NoveliaWebDetailUi,
    modifier: Modifier = Modifier,
    /** 详情仍在拉：无简介时预留骨架，避免内容回填跳高。 */
    isDetailLoading: Boolean = false,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    sharedCardKey: String? = null,
    onAuthorClick: ((String) -> Unit)? = null,
    onTagClick: ((String) -> Unit)? = null,
) {
    var introExpanded by rememberSaveable { mutableStateOf(false) }
    var showJpIntro by rememberSaveable { mutableStateOf(false) }
    val primaryIntro = detail.introZh?.takeIf { it.isNotBlank() } ?: detail.introJp
    val introPending = isDetailLoading && primaryIntro.isNullOrBlank()
    val sharedModifier = with(sharedTransitionScope) {
        if (this != null && animatedVisibilityScope != null && sharedCardKey != null) {
            webBookSharedBounds(
                animatedVisibilityScope = animatedVisibilityScope,
                key = sharedCardKey,
            )
        } else {
            Modifier
        }
    }
    // sharedBounds 只包「列表卡对等」的头区；简介/标签等在外淡入，避免网络回填时 target bounds 二次突变。
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(sharedModifier)
                .clip(RoundedCornerShape(12.dp))
                .background(LegadoTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppText(
                    text = detail.titlePrimary,
                    style = LegadoTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!detail.titleSecondary.isNullOrBlank()) {
                    AppText(
                        text = detail.titleSecondary,
                        style = LegadoTheme.typography.titleMedium,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val authors = splitMetaLabels(detail.author)
            if (authors.isNotEmpty()) {
                InlineMetaNameRow(
                        prefix = stringResource(R.string.ui_label_author_prefix),
                    values = authors,
                    prefixStyle = LegadoTheme.typography.bodyLarge,
                    onValueClick = onAuthorClick,
                )
            }

            val metaParts = listOfNotNull(
                detail.status,
                detail.charCountLabel,
                detail.updateTimeLabel,
                detail.visitsLabel,
            )
            if (metaParts.isNotEmpty()) {
                AppText(
                    text = metaParts.joinToString(" / "),
                    style = LegadoTheme.typography.bodyMedium,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .background(LegadoTheme.colorScheme.surface)
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnimatedVisibility(
                visible = detail.pointsStarLabel != null || detail.pointsPtLabel != null,
                enter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(120)),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    detail.pointsStarLabel?.let { label ->
                        TextCard(
                            text = label,
                            textStyle = LegadoTheme.typography.labelLargeEmphasized,
                            backgroundColor = LegadoTheme.colorScheme.tertiaryContainer,
                            contentColor = LegadoTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    detail.pointsPtLabel?.let { label ->
                        TextCard(
                            text = label,
                            textStyle = LegadoTheme.typography.labelLargeEmphasized,
                            backgroundColor = LegadoTheme.colorScheme.secondaryContainer,
                            contentColor = LegadoTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            // 首帧就占位（骨架≈6 行），网络回填只做淡入，不把 LazyColumn 往下「蹦」。
            if (introPending || !primaryIntro.isNullOrBlank()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppText(
                        text = stringResource(R.string.book_intro),
                        style = LegadoTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    AnimatedContent(
                        targetState = primaryIntro,
                        transitionSpec = {
                            fadeIn(tween(240, easing = FastOutSlowInEasing)) togetherWith
                                fadeOut(tween(120, easing = FastOutSlowInEasing))
                        },
                        label = "web-intro",
                    ) { intro ->
                        if (intro.isNullOrBlank()) {
                            BookInfoIntroSkeleton()
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppText(
                                    text = if (showJpIntro && !detail.introJp.isNullOrBlank()) {
                                        detail.introJp
                                    } else {
                                        intro
                                    },
                                    style = LegadoTheme.typography.bodyMedium,
                                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                                    maxLines = if (introExpanded) Int.MAX_VALUE else 6,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { introExpanded = !introExpanded },
                                )
                                if (!detail.introJp.isNullOrBlank() && !detail.introZh.isNullOrBlank()) {
                                    AppText(
                        text = if (showJpIntro) {
                            stringResource(R.string.ui_msg_show_translation)
                        } else {
                            stringResource(R.string.show_original)
                        },
                                        style = LegadoTheme.typography.labelLarge,
                                        color = LegadoTheme.colorScheme.primary,
                                        modifier = Modifier.clickable { showJpIntro = !showJpIntro },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val attentions = detail.attentions
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val keywords = detail.keywords
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .filterNot { it in attentions }
            AnimatedVisibility(
                visible = attentions.isNotEmpty() || keywords.isNotEmpty(),
                enter = fadeIn(tween(240, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(120)),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppText(
                        text = stringResource(R.string.tag),
                        style = LegadoTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        attentions.forEach { label ->
                            TextCard(
                                text = label,
                                textStyle = LegadoTheme.typography.labelLargeEmphasized,
                                backgroundColor = LegadoTheme.colorScheme.errorContainer
                                    .copy(alpha = 0.45f),
                                contentColor = LegadoTheme.colorScheme.error,
                                // Attention tags are warnings only — not searchable.
                                onClick = null,
                            )
                        }
                        keywords.forEach { label ->
                            TextCard(
                                text = label,
                                textStyle = LegadoTheme.typography.labelLargeEmphasized,
                                backgroundColor = LegadoTheme.colorScheme.surfaceContainer,
                                contentColor = LegadoTheme.colorScheme.onSurfaceVariant,
                                onClick = onTagClick?.let { handler -> { handler(label) } },
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = detail.translationLine.isNotBlank(),
                enter = fadeIn(tween(240, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(120)),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppText(
                        text = stringResource(R.string.novelia_translation_progress_title),
                        style = LegadoTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    AppText(
                        text = detail.translationLine,
                        style = LegadoTheme.typography.bodySmall,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                    )
                    detail.chapterCountLabel?.let { label ->
                        AppText(
                            text = label,
                            style = LegadoTheme.typography.labelMedium,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

internal enum class BookInfoWebBottomBarPresentation {
    Docked,
    Flat,
    Floating,
}

internal fun resolveBookInfoWebBottomBarPresentation(
    useFloatingBottomBar: Boolean,
    splitPane: Boolean = false,
): BookInfoWebBottomBarPresentation = when {
    splitPane && useFloatingBottomBar -> BookInfoWebBottomBarPresentation.Floating
    splitPane -> BookInfoWebBottomBarPresentation.Docked
    useFloatingBottomBar -> BookInfoWebBottomBarPresentation.Floating
    else -> BookInfoWebBottomBarPresentation.Flat
}

/** 网络书详情底栏：左次要图标 + 右主题色阅读主按钮（非均分三栏）。
 *  平面设置下双栏使用 Docked；悬浮设置下双栏使用 pane-local 悬浮胶囊，与左栏导航保持同一底边距。 */
@Composable
fun NoveliaWebBookInfoBottomBar(
    inBookshelf: Boolean,
    canContinueRead: Boolean,
    onReadClick: () -> Unit,
    onTocClick: () -> Unit,
    onShelfClick: () -> Unit,
    onShelfLongClick: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    /** When true, the detail is hosted inside the outer List-Detail pane and uses the split dock. */
    splitPane: Boolean = false,
) {
    val presentation = resolveBookInfoWebBottomBarPresentation(
        useFloatingBottomBar = ThemeConfig.useFloatingBottomBar,
        splitPane = splitPane,
    )
    val liquidGlass = ThemeConfig.useFloatingBottomBar &&
        ThemeConfig.useFloatingBottomBarLiquidGlass &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        presentation == BookInfoWebBottomBarPresentation.Floating
    val isInLightTheme = !LegadoTheme.isDark
    val containerColor = if (liquidGlass) {
        LegadoTheme.colorScheme.surfaceContainer.copy(alpha = ThemeConfig.bottomBarBlurAlpha / 100f)
    } else {
        LegadoTheme.colorScheme.surfaceContainer
    }
    val actions: @Composable RowScope.(Boolean) -> Unit = { compact ->
        var menuExpanded by remember { mutableStateOf(false) }
        if (compact) {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.menu),
                        tint = LegadoTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { AppText(stringResource(R.string.favorite)) },
                        onClick = {
                            menuExpanded = false
                            onShelfClick()
                        },
                    )
                    DropdownMenuItem(
                        text = { AppText(stringResource(R.string.chapter_list)) },
                        onClick = {
                            menuExpanded = false
                            onTocClick()
                        },
                    )
                }
            }
        } else {
            NoveliaWebBottomBarSideAction(
                icon = if (inBookshelf) Icons.Filled.Flag else Icons.Outlined.Flag,
                label = if (inBookshelf) {
                    stringResource(R.string.in_favorites)
                } else {
                    stringResource(R.string.favorite)
                },
                tint = if (inBookshelf) {
                    LegadoTheme.colorScheme.primary
                } else {
                    LegadoTheme.colorScheme.onSurfaceVariant
                },
                onClick = onShelfClick,
                onLongClick = onShelfLongClick,
            )
            NoveliaWebBottomBarSideAction(
                icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                label = stringResource(R.string.chapter_list),
                tint = LegadoTheme.colorScheme.onSurfaceVariant,
                onClick = onTocClick,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (splitPane) {
            Spacer(modifier = Modifier.weight(1f))
        }
        Box(
            modifier = (if (splitPane) Modifier.width(BookInfoSplitPrimaryActionWidthDp.dp) else Modifier.weight(1f))
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(LegadoTheme.colorScheme.primary)
                .clickable(onClick = onReadClick),
            contentAlignment = Alignment.Center,
        ) {
            AppText(
                text = stringResource(
                    if (canContinueRead) R.string.continue_read else R.string.start_read,
                ),
                style = LegadoTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = LegadoTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val compact = useCompactBookInfoSplitActions(splitPane, maxWidth.value)
        when (presentation) {
        BookInfoWebBottomBarPresentation.Flat -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = LegadoTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                tonalElevation = 0.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(LegadoTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        content = { actions(compact) },
                    )
                }
            }
        }

        BookInfoWebBottomBarPresentation.Docked -> {
            SplitPaneBottomBarDock(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    content = { actions(compact) },
                )
            }
        }

        BookInfoWebBottomBarPresentation.Floating -> {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth(if (splitPane) 0.86f else 1f)
                        .widthIn(max = if (splitPane) 480.dp else androidx.compose.ui.unit.Dp.Unspecified)
                        .padding(start = 16.dp, end = 16.dp)
                        // The split pane host already ends above the system navigation bar.
                        .then(if (splitPane) Modifier else Modifier.navigationBarsPadding())
                        .padding(bottom = BookInfoWebBottomBarBottomMarginDp.dp)
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { ContinuousCapsule },
                            effects = {
                                if (liquidGlass) {
                                    vibrancy()
                                    blur(ThemeConfig.bottomBarBlurRadius.toFloat().dp.toPx())
                                    lens(
                                        ThemeConfig.bottomBarLensRadius.dp.toPx(),
                                        ThemeConfig.bottomBarLensRadius.dp.toPx()
                                    )
                                }
                            },
                            highlight = { Highlight.Default.copy(alpha = if (liquidGlass) 1f else 0f) },
                            shadow = {
                                Shadow.Default.copy(
                                    color = Color.Black.copy(if (isInLightTheme) 0.1f else 0.2f)
                                )
                            },
                            onDrawSurface = { drawRect(containerColor) },
                        )
                        .height(BookInfoWebBottomBarHeightDp.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    content = { actions(compact) },
                )
            }
        }
    }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoveliaWebBottomBarSideAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .width(56.dp)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 28.dp),
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
        AppText(
            text = label,
            style = LegadoTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

