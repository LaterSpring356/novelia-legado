package io.novelia.app.ui.book.read.sheet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import coil.compose.AsyncImage
import io.novelia.app.R
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.ReadStyleResolver
import io.novelia.app.model.ReadBook
import io.novelia.app.ui.book.read.ConfigUpdate
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.book.read.ReadBookStyleConfig
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.fadingEdge
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.card.TextCard
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.settingItem.TinySettingItem
import io.novelia.app.ui.widget.components.settingItem.TinySliderSettingItem
import io.novelia.app.ui.widget.components.text.AppText

// ========== Page 0: Global & Theme ==========

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalThemePage(
    onToggleDayNight: () -> Unit,
    onOpenBgTextConfig: (Int) -> Unit,
    onOpenTextTitle: () -> Unit,
    onOpenNoveliaDisplay: () -> Unit = {},
    onOpenPaddingConfig: () -> Unit,
    onShareLayoutChange: (Boolean) -> Unit,
    onStyleSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onIntent: (ReadBookIntent) -> Unit,
    styleConfig: ReadBookStyleConfig = ReadBookStyleConfig(),
) {
    // Derive values directly from styleConfig (reactive state)
    val textSize = styleConfig.textSize
    val secondaryTextSize = styleConfig.secondaryTextSize
    val showSecondaryTypeface = styleConfig.showSecondaryTypeface
    val showNoveliaDisplay = styleConfig.showNoveliaDisplay
    val pageAnim = styleConfig.pageAnim
    val styleSelect = styleConfig.styleSelect
    val shareLayout = styleConfig.shareLayout

    val configList = remember(
        styleConfig.themeItems,
        styleConfig.configCount,
        styleConfig.styleName,
        styleConfig.bgAlpha,
        styleConfig.bgType,
        styleConfig.bgStr,
        styleConfig.textColor,
        styleConfig.bgTypeNight,
        styleConfig.bgStrNight,
        styleConfig.textColorNight,
    ) {
        ReadBookConfig.configList.map { it.copy() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                TinySliderSettingItem(
                    title = stringResource(R.string.primary_text_size),
                    value = textSize.toFloat(),
                    valueRange = 5f..50f,
                    steps = 44,
                    onValueChange = { value ->
                        onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.TextSize(value.toInt())))
                    },
                )
            }
            SquareIconCard(
                imageVector = Icons.Default.TextFields,
                contentDescription = stringResource(R.string.read_config_text_effects),
                onClick = onOpenTextTitle,
            )
            // 没有副字号行时挂在首行，避免出现只有一个图标的空行
            if (!showSecondaryTypeface && showNoveliaDisplay) {
                SquareIconCard(
                    imageVector = Icons.Default.Language,
                    contentDescription = stringResource(R.string.novelia_web_display),
                    onClick = onOpenNoveliaDisplay,
                )
            }
        }

        if (showSecondaryTypeface) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    TinySliderSettingItem(
                        title = stringResource(R.string.secondary_size_scale),
                        value = secondaryTextSize.toFloat(),
                        valueRange = 5f..50f,
                        steps = 44,
                        onValueChange = { value ->
                            onIntent(
                                ReadBookIntent.UpdateConfig(
                                    ConfigUpdate.SecondaryTextSize(value.toInt())
                                )
                            )
                        },
                    )
                }
                if (showNoveliaDisplay) {
                    SquareIconCard(
                        imageVector = Icons.Default.Language,
                        contentDescription = stringResource(R.string.novelia_web_display),
                        onClick = onOpenNoveliaDisplay,
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Style section label + Day/Night
        NormalCard(
            containerColor = LegadoTheme.colorScheme.surfaceContainerLow,
            cornerRadius = 12.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = stringResource(R.string.text_bg_style),
                        style = LegadoTheme.typography.titleSmallEmphasized
                    )
                    AppText(
                        text = stringResource(R.string.long_click_to_custom),
                        style = LegadoTheme.typography.labelSmall,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val isNightTheme = LegadoTheme.isDark
                SmallTonalButton(
                    onClick = { onIntent(ReadBookIntent.ShowSheet(io.novelia.app.ui.book.read.ReadBookSheet.ThemeManager)) },
                    icon = Icons.Default.GridView,
                    contentDescription = stringResource(R.string.read_theme_manager),
                )
                SmallTonalButton(
                    onClick = onToggleDayNight,
                    icon = if (isNightTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                    contentColor = LegadoTheme.colorScheme.onSurfaceVariant,
                    containerColor = LegadoTheme.colorScheme.surfaceContainerHigh,
                    selectedContainerColor = LegadoTheme.colorScheme.surfaceContainerHigh,
                    selectedContentColor = LegadoTheme.colorScheme.onSurfaceVariant,
                    contentDescription = stringResource(R.string.theme_mode),
                )
            }

            Spacer(Modifier.height(8.dp))

            // Style cards: [shareLayout] [cards...]
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            ) {
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                        TooltipAnchorPosition.Above
                    ),
                    tooltip = {
                        PlainTooltip(
                            containerColor = LegadoTheme.colorScheme.surfaceContainerLow,
                            contentColor = LegadoTheme.colorScheme.onSurface,
                        ) {
                            AppText(
                                text = stringResource(R.string.share_layout),
                                style = LegadoTheme.typography.bodyMedium,
                            )
                        }
                    },
                    state = rememberTooltipState(),
                ) {
                    NormalCard(
                        onClick = {
                            val newShareLayout = !shareLayout
                            onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.ShareLayout(newShareLayout)))
                            onShareLayoutChange(newShareLayout)
                        },
                        modifier = Modifier
                            .width(40.dp)
                            .height(56.dp),
                        cornerRadius = 8.dp,
                        containerColor = if (shareLayout) {
                            LegadoTheme.colorScheme.secondaryContainer
                        } else {
                            LegadoTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            1.dp,
                            LegadoTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        ),
                        contentColor = if (shareLayout) LegadoTheme.colorScheme.onSecondaryContainer else null
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.GridView,
                                contentDescription = stringResource(R.string.share_layout),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                val styleListState = rememberLazyListState()

                // Auto-scroll to selected item (position as 2nd visible card)
                LaunchedEffect(styleSelect) {
                    styleListState.animateScrollToItem(maxOf(0, styleSelect - 1))
                }

                // Auto-scroll to newly added style config (skip initial composition)
                var previousSize by remember { mutableStateOf(configList.size) }
                LaunchedEffect(configList.size) {
                    if (configList.size > previousSize) {
                        styleListState.animateScrollToItem(configList.size)
                    }
                    previousSize = configList.size
                }

                LazyRow(
                    state = styleListState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp)
                        .fadingEdge(styleListState),
                ) {
                    itemsIndexed(configList, key = { _, config -> config.id }) { index, config ->
                        StyleCard(
                            config = config,
                            isSelected = styleSelect == index,
                            onClick = {
                                onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.StyleSelect(index)))
                                onStyleSelect(index)
                            },
                            onLongClick = {
                                onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.StyleSelect(index)))
                                onStyleSelect(index)
                                onOpenBgTextConfig(index)
                            },
                        )
                    }
                    item {
                        NormalCard(
                            onClick = {
                                onIntent(ReadBookIntent.AddReadStyleConfig)
                            },
                            modifier = Modifier
                                .width(40.dp)
                                .height(56.dp),
                            containerColor = LegadoTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        var showPageAnimMenu by remember { mutableStateOf(false) }
        val pageAnimEntries = pageAnimOptions.map { stringResource(it.labelRes) }.toTypedArray()
        val pageAnimEntryValues = pageAnimOptions.map { it.value.toString() }.toTypedArray()
        val currentPageAnimDisplay =
            pageAnimEntries.getOrNull(pageAnimEntryValues.indexOf(pageAnim.toString())) ?: ""

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                TinySettingItem(
                    title = stringResource(R.string.page_anim),
                    modifier = Modifier.fillMaxWidth(),
                    trailingContent = {
                        TextCard(
                            cornerRadius = 8.dp,
                            horizontalPadding = 8.dp,
                            verticalPadding = 4.dp,
                            text = currentPageAnimDisplay,
                            backgroundColor = LegadoTheme.colorScheme.surfaceContainerLow,
                            contentColor = LegadoTheme.colorScheme.onSurface,
                        )
                    },
                    onClick = { showPageAnimMenu = true },
                )
                RoundDropdownMenu(
                    expanded = showPageAnimMenu,
                    onDismissRequest = { showPageAnimMenu = false },
                ) { dismiss ->
                    pageAnimEntries.forEachIndexed { index, display ->
                        RoundDropdownMenuItem(
                            text = display,
                            onClick = {
                                ReadBook.book?.setPageAnim(-1)
                                onIntent(
                                    ReadBookIntent.UpdateConfig(
                                        ConfigUpdate.PageAnim(pageAnimOptions[index].value)
                                    )
                                )
                                dismiss()
                            },
                        )
                    }
                }
            }
            NormalCard(
                onClick = onOpenPaddingConfig,
                modifier = Modifier
                    .height(56.dp)
                    .aspectRatio(1f),
                containerColor = LegadoTheme.colorScheme.surfaceContainerLow,
                cornerRadius = 12.dp
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Icon(
                        imageVector = Icons.Default.SpaceBar,
                        contentDescription = stringResource(R.string.padding),
                        tint = LegadoTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ========== Shared Components ==========

@Composable
private fun SquareIconCard(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NormalCard(
        onClick = onClick,
        modifier = modifier
            .height(56.dp)
            .aspectRatio(1f),
        containerColor = LegadoTheme.colorScheme.surfaceContainerLow,
        cornerRadius = 12.dp
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                tint = LegadoTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StyleCard(
    config: ReadBookConfig.Config,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val bgType = config.curBgType()
    val bgColor = if (bgType == 0) {
        try {
            Color(config.curBgStr().toColorInt())
        } catch (_: Exception) {
            LegadoTheme.colorScheme.surface
        }
    } else {
        LegadoTheme.colorScheme.surface
    }
    val textColor = Color(config.curTextColor())
    val name = config.name.ifBlank { stringResource(R.string.text_bg_style) }
    val bgPath = if (bgType != 0) {
        ReadStyleResolver.backgroundPath(config, when {
            ReadStyleResolver.currentMode() == ReadStyleResolver.ReadStyleMode.Night -> 1
            ReadStyleResolver.currentMode() == ReadStyleResolver.ReadStyleMode.EInk -> 2
            else -> 0
        })
    } else {
        null
    }

    NormalCard(
        modifier = Modifier
            .width(44.dp)
            .height(56.dp),
        cornerRadius = 8.dp,
        containerColor = bgColor,
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (bgPath != null) {
                AsyncImage(
                    model = bgPath,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            AppText(
                text = name,
                style = LegadoTheme.typography.labelSmall,
                color = textColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 8.dp),
            )
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(12.dp)
                        .background(
                            color = LegadoTheme.colorScheme.surfaceContainerHigh
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(10.dp),
                        tint = LegadoTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

