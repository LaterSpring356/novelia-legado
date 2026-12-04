package io.novelia.app.ui.book.info

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.size.Size
import io.novelia.app.data.novelia.NoveliaWebEngine
import io.novelia.app.data.novelia.NoveliaWebReaderSettings
import io.novelia.app.R
import io.novelia.app.ui.book.read.NoveliaWebReaderSettingsContent
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.card.TextCard
import io.novelia.app.ui.widget.components.image.cover.buildCoverImageRequest
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.progressIndicator.AppCircularProgressIndicator
import io.novelia.app.ui.widget.components.text.AppText
import kotlinx.coroutines.delay
import org.koin.compose.koinInject

/**
 * Wenku-only extras mounted under the generic BookInfo shell
 * (header / summary): network-novel entry + horizontal volumes.
 *
 * - 阅读版本：放大态详情列内入口，点进 sheet 再改（打开分卷前选好；阅读器内不可改）
 * - 分卷画廊：轻点放大展开（横向布局）；点「阅读本卷」开读；滚动/返回收起
 * - 长按封面：查看封面大图
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoveliaWenkuBookInfoExtras(
    detail: NoveliaWenkuDetailUi,
    readerSettings: NoveliaWebReaderSettings,
    availableEngines: List<NoveliaWebEngine>,
    onReaderSettingsChange: (NoveliaWebReaderSettings) -> Unit,
    onWebNovelClick: () -> Unit,
    onVolumeClick: (asin: String) -> Unit,
    onVolumeCoverLongClick: (cover: String) -> Unit,
    modifier: Modifier = Modifier,
    loadingVolumeAsin: String? = null,
    focusedVolumeAsin: String? = null,
    volumeProgress: VolumeProgress? = null,
    onReadClick: () -> Unit = {},
    onGalleryDismiss: () -> Unit = {},
) {
    val hasWeb = detail.webIds.isNotEmpty()
    val hasVolumes = detail.volumes.isNotEmpty()
    var showReaderVersionSheet by remember { mutableStateOf(false) }
    val volumeListState = rememberLazyListState()
    val isVolumeListScrolling by remember {
        derivedStateOf { volumeListState.isScrollInProgress }
    }
    // 程序滚动（放大态居左）不触发收起
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    LaunchedEffect(isVolumeListScrolling) {
        if (isVolumeListScrolling && !focusedVolumeAsin.isNullOrBlank() && !isProgrammaticScroll) {
            onGalleryDismiss()
        }
    }
    // 放大态：把选中卷滚到 LazyRow 起始位置，保证详情列不被右侧裁切
    LaunchedEffect(focusedVolumeAsin) {
        if (!focusedVolumeAsin.isNullOrBlank()) {
            // 宽度收缩会把相邻卷自然带到左侧；等宽度动画完成后再校正滚动，避免位移叠加回弹
            delay(280)
            val index = detail.volumes.indexOfFirst { it.asin == focusedVolumeAsin }
            if (index >= 0) {
                isProgrammaticScroll = true
                volumeListState.animateScrollToItem(index)
                isProgrammaticScroll = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (hasWeb) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(
                    text = stringResource(R.string.wenku_network_version),
                    style = LegadoTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                TextCard(
                    text = if (detail.webIds.size == 1) {
                        stringResource(R.string.wenku_view_network_version)
                    } else {
                        stringResource(
                            R.string.wenku_select_network_version,
                            detail.webIds.size,
                        )
                    },
                    textStyle = LegadoTheme.typography.labelLargeEmphasized,
                    backgroundColor = LegadoTheme.colorScheme.surfaceContainer,
                    contentColor = LegadoTheme.colorScheme.onSurfaceVariant,
                    onClick = onWebNovelClick,
                )
            }
        }

        if (hasVolumes) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = stringResource(R.string.wenku_volumes),
                        style = LegadoTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    detail.volumeCountLabel?.let { label ->
                        AppText(
                            text = label,
                            style = LegadoTheme.typography.labelMedium,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                // LazyRow 主轴 maxWidth=Infinity，fillMaxWidth 无法约束；用视口宽算死放大态宽度
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val zoomedItemWidth = minOf(maxWidth * 0.78f, 360.dp)
                    LazyRow(
                        state = volumeListState,
                        modifier = Modifier.animateContentSize(
                            animationSpec = tween(280, easing = EaseOutCubic),
                            alignment = Alignment.TopStart,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        itemsIndexed(
                            items = detail.volumes,
                            key = { _, volume -> volume.asin },
                        ) { index, volume ->
                            WenkuVolumeCoverItem(
                                volume = volume,
                                volumeIndex = index,
                                isLoading = loadingVolumeAsin == volume.asin,
                                isFocused = focusedVolumeAsin == volume.asin,
                                anyZoomed = focusedVolumeAsin != null,
                                zoomedWidth = zoomedItemWidth,
                                volumeProgress = if (focusedVolumeAsin == volume.asin) volumeProgress else null,
                                readerSettings = readerSettings,
                                onClick = { onVolumeClick(volume.asin) },
                                onReadClick = onReadClick,
                                onShowReaderVersionSheet = { showReaderVersionSheet = true },
                                onCoverLongClick = {
                                    volume.previewCover?.let(onVolumeCoverLongClick)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    AppModalBottomSheet(
        show = showReaderVersionSheet,
        onDismissRequest = { showReaderVersionSheet = false },
        title = stringResource(R.string.wenku_read_version),
    ) {
        NoveliaWebReaderSettingsContent(
            settings = readerSettings,
            llmTranslationEnabled = false,
            onSettingsChange = onReaderSettingsChange,
            onToggleLlmTranslation = {},
            chapterAvailableEngines = availableEngines,
            showTranslationSourceToggle = false,
            showLlmToggle = false,
            unavailableEngineLabel = stringResource(R.string.wenku_unavailable_engines),
            tipText = stringResource(R.string.wenku_version_tip),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun WenkuVolumeCoverItem(
    volume: NoveliaWenkuVolumeUi,
    volumeIndex: Int,
    isLoading: Boolean,
    isFocused: Boolean,
    anyZoomed: Boolean,
    zoomedWidth: Dp,
    volumeProgress: VolumeProgress?,
    readerSettings: NoveliaWebReaderSettings,
    onClick: () -> Unit,
    onReadClick: () -> Unit,
    onShowReaderVersionSheet: () -> Unit,
    onCoverLongClick: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val widthPx = with(density) { 88.dp.roundToPx().coerceAtLeast(1) }
    val heightPx = (widthPx * 7f / 5f).toInt().coerceAtLeast(1)
    var showPlaceholder by remember(volume.cover) {
        mutableStateOf(true)
    }
    val shape = RoundedCornerShape(6.dp)
    val imageRequest = remember(volume.cover, widthPx, heightPx) {
        if (volume.cover.isNullOrBlank()) {
            null
        } else {
            buildCoverImageRequest(
                context = context,
                data = volume.cover,
                sourceOrigin = null,
                loadOnlyWifi = false,
                memoryCacheKey = volume.cover,
                configure = {
                    size(Size(widthPx, heightPx))
                },
            )
        }
    }

    val isZoomed = isFocused && anyZoomed
    val coverAnimSpec = tween<Dp>(durationMillis = 280, easing = EaseOutCubic)
    val targetCoverW = if (isZoomed) 120.dp else 88.dp
    val coverW by animateDpAsState(targetValue = targetCoverW, animationSpec = coverAnimSpec, label = "coverW")
    val coverH by animateDpAsState(targetValue = if (isZoomed) 168.dp else 123.dp, animationSpec = coverAnimSpec, label = "coverH")
    val itemW by animateDpAsState(targetValue = if (isZoomed) zoomedWidth else targetCoverW, animationSpec = coverAnimSpec, label = "itemW")

    // 始终用 Row；非放大时详情区用 AnimatedVisibility 收起
    // 放大态用视口算出的固定宽度，逼书名在列内换行，右侧露出邻卷
    Row(
        modifier = Modifier
            .width(itemW)
            .alpha(if (anyZoomed && !isZoomed) 0.3f else 1f)
            .clickable(enabled = true, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(if (isZoomed) 14.dp else 0.dp),
        verticalAlignment = Alignment.Top,
    ) {
        CoverBox(
            imageRequest = imageRequest,
            volume = volume,
            isLoading = isLoading,
            showPlaceholder = showPlaceholder,
            onShowPlaceholderChange = { showPlaceholder = it },
            shape = shape,
            modifier = Modifier
                .size(width = coverW, height = coverH)
                .combinedClickable(
                    enabled = !isLoading,
                    onClick = onClick,
                    onLongClick = onCoverLongClick,
                ),
        )
        AnimatedVisibility(
            visible = isZoomed,
            enter = slideInHorizontally(
                animationSpec = tween(280, easing = EaseOutCubic),
                initialOffsetX = { it / 2 },
            ) + fadeIn(tween(200, delayMillis = 80)) + expandVertically(
                animationSpec = tween(280, easing = EaseOutCubic),
                expandFrom = Alignment.Top,
            ),
            exit = slideOutHorizontally(
                animationSpec = tween(200, easing = EaseOutCubic),
                targetOffsetX = { it / 2 },
            ) + fadeOut(tween(120)) + shrinkVertically(
                animationSpec = tween(280, easing = EaseOutCubic),
                shrinkTowards = Alignment.Top,
            ),
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AppText(
                    text = volume.title,
                    style = LegadoTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    // 宽已锁死：长书名向下换行，不横向撑开、不靠 maxLines 截断
                    softWrap = true,
                )
                AppText(
                    text = stringResource(R.string.wenku_volume_number, volumeIndex + 1),
                    style = LegadoTheme.typography.labelMedium,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
                AppText(
                    text = stringResource(
                        if (volume.isCached) R.string.wenku_cached
                        else R.string.cache_manage_status_not_cached
                    ),
                    style = LegadoTheme.typography.labelMedium,
                    color = if (volume.isCached) Color(0xFF4ADE80) else LegadoTheme.colorScheme.outline,
                )
                volumeProgress?.let { prog ->
                    if (prog.totalChapterNum > 0) {
                        AppText(
                            text = stringResource(
                                R.string.wenku_chapter_progress,
                                prog.durChapterIndex,
                                prog.totalChapterNum,
                            ),
                            style = LegadoTheme.typography.labelMedium,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                        )
                        prog.durChapterTitle?.takeIf { it.isNotBlank() }?.let { title ->
                            AppText(
                                text = title,
                                style = LegadoTheme.typography.labelSmall,
                                color = LegadoTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(LegadoTheme.colorScheme.surfaceContainerHigh)
                        .clickable(onClick = onShowReaderVersionSheet)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppText(
                        text = stringResource(R.string.version),
                        style = LegadoTheme.typography.labelMedium,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                    )
                    AppText(
                        text = readerSettings.languageLabel(LocalContext.current.resources),
                        style = LegadoTheme.typography.labelSmall,
                        color = LegadoTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = LegadoTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                }
                AppText(
                    text = stringResource(R.string.read_this_volume),
                    style = LegadoTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = LegadoTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(LegadoTheme.colorScheme.primaryContainer)
                        .clickable(onClick = onReadClick)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun CoverBox(
    imageRequest: Any?,
    volume: NoveliaWenkuVolumeUi,
    isLoading: Boolean,
    showPlaceholder: Boolean,
    onShowPlaceholderChange: (Boolean) -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(LegadoTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (showPlaceholder) {
            Icon(
                imageVector = Icons.Default.Book,
                contentDescription = null,
                tint = LegadoTheme.colorScheme.secondary,
                modifier = Modifier
                    .fillMaxSize(0.35f)
                    .align(Alignment.Center),
            )
        }
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = volume.title,
                imageLoader = koinInject(),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { onShowPlaceholderChange(false) },
                onError = { onShowPlaceholderChange(true) },
            )
        }
        if (volume.isCached && !isLoading) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.wenku_cached),
                    tint = Color.White,
                    modifier = Modifier.size(10.dp),
                )
            }
        }
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                AppCircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
