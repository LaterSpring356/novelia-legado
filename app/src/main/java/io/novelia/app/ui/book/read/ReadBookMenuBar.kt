package io.novelia.app.ui.book.read

import android.content.Context
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import coil.compose.AsyncImage
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.capsule.ContinuousCapsule
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import io.novelia.app.R
import io.novelia.app.constant.ReadMenuBlurMode
import io.novelia.app.constant.ReadMenuBlurStyle
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.help.config.ReadStyleResolver
import io.novelia.app.ui.animation.DampedDragAnimation
import io.novelia.app.ui.animation.InteractiveHighlight
import io.novelia.app.ui.book.read.sheet.AutoReadContent
import io.novelia.app.ui.book.read.sheet.HeaderFooterPage
import io.novelia.app.ui.book.read.sheet.PaddingConfigContent
import io.novelia.app.ui.book.read.sheet.ReadAloudContent
import io.novelia.app.ui.book.read.sheet.ReadStyleContent
import io.novelia.app.ui.book.read.sheet.ReadStyleTextTitleContent
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.hazeStyle.HazeLegado
import io.novelia.app.ui.widget.components.AppSlider
import io.novelia.app.ui.widget.components.AppVerticalSlider
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.text.AppText
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Compose replacement for ReadMenu — main reading menu overlay.
 */
@Composable
fun ReadBookMenuBar(
    state: ReadBookUiState,
    onIntent: (ReadBookIntent) -> Unit,
    backdrop: Backdrop? = null,
    hazeState: HazeState? = null,
) {
    val context = LocalContext.current
    val currentRoute = state.menuState.currentRoute
    val searchMenuVisible = state.isShowingSearchResult &&
            state.searchMenuVisible &&
            !state.menuVisible
    val contentTarget = if (searchMenuVisible) {
        ReadBookMenuContent.Search
    } else {
        ReadBookMenuContent.Route(currentRoute)
    }
    val dialogLikeRoute = currentRoute == ReadBookMenuRoute.PaddingConfig || currentRoute == ReadBookMenuRoute.HeaderFooterConfig
    var readStylePage by remember { mutableIntStateOf(0) }
    LaunchedEffect(currentRoute) {
        if (currentRoute != ReadBookMenuRoute.ReadStyle) {
            readStylePage = 0
        }
    }
    val hideTopBar = dialogLikeRoute ||
            currentRoute == ReadBookMenuRoute.TextTitle
    val menuColors = readMenuColors()
    val closeReadMenuLabel = stringResource(R.string.a11y_close_read_menu)

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = state.menuVisible || searchMenuVisible,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = closeReadMenuLabel }
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        role = Role.Button,
                        onClickLabel = closeReadMenuLabel,
                    ) {
                        if (searchMenuVisible) {
                            onIntent(ReadBookIntent.HideSearchMenu)
                        } else {
                            onIntent(ReadBookIntent.HideMenu)
                        }
                    }
            )
        }

        // Top title bar + floating icon row (top positions)
        AnimatedVisibility(
            visible = state.menuVisible && !hideTopBar,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Column {
                MenuTitleBar(
                    state = state,
                    colors = menuColors,
                    onIntent = onIntent,
                    backdrop = backdrop,
                    hazeState = hazeState,
                )
                if (state.menuConfig.showTitleBarIcons && state.menuConfig.titleBarIconPosition <= 1) {
                    FloatingIconRow(
                        state = state,
                        colors = menuColors,
                        alignment = if (state.menuConfig.titleBarIconPosition == 0) {
                            Alignment.Start
                        } else {
                            Alignment.End
                        },
                        onIntent = onIntent,
                        backdrop = backdrop,
                    )
                }
            }
        }

        // Vertical brightness bar (right or left side)
        val brightnessMode = state.menuConfig.showBrightnessView
        val brightnessVwPos = state.menuConfig.brightnessVwPos
        val brightnessIsLeft = brightnessVwPos == "0"
        val brightnessShape = RoundedCornerShape(40.dp)
        val useBrightnessHaze = readMenuBottomBarHazeEnabled(
            hazeState = hazeState,
            menuConfig = state.menuConfig,
            isFloating = false,
        )
        AnimatedVisibility(
            visible = brightnessMode == "2" && state.menuVisible && currentRoute == ReadBookMenuRoute.Main,
            enter = slideInHorizontally(
                initialOffsetX = { if (brightnessIsLeft) -it else it }
            ) + fadeIn(),
            exit = slideOutHorizontally(
                targetOffsetX = { if (brightnessIsLeft) -it else it }
            ) + fadeOut(),
            modifier = Modifier.align(
                if (brightnessIsLeft) Alignment.CenterStart else Alignment.CenterEnd
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (brightnessIsLeft) 8.dp else 0.dp,
                        end = if (brightnessIsLeft) 0.dp else 8.dp,
                    ),
                contentAlignment = if (brightnessIsLeft) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Surface(
                    modifier = if (useBrightnessHaze && hazeState != null) {
                        Modifier.readMenuBottomBarHazeEffect(
                            state = hazeState,
                            colors = menuColors,
                            shape = brightnessShape,
                            menuConfig = state.menuConfig,
                            progressive = false,
                        )
                    } else {
                        Modifier
                    },
                    shape = brightnessShape,
                    color = if (useBrightnessHaze) {
                        Color.Transparent
                    } else {
                        menuColors.background.copy(
                            alpha = state.menuConfig.readMenuBlurAlpha.coerceIn(0, 100) / 100f
                        )
                    },
                    contentColor = LegadoTheme.colorScheme.onSurface,
                ) {
                    BrightnessBar(
                        brightness = state.menuConfig.readBrightness,
                        onBrightnessChange = { value ->
                            onIntent(ReadBookIntent.SetBrightness(value))
                        },
                        brightnessAuto = state.menuConfig.brightnessAuto,
                        onToggleAuto = {
                            onIntent(ReadBookIntent.ToggleBrightnessAuto(!state.menuConfig.brightnessAuto))
                        },
                        onTogglePosition = {
                            onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.BrightnessVwPos(if (brightnessIsLeft) "1" else "0")))
                        },
                        vertical = true,
                        colors = menuColors,
                        menuConfig = state.menuConfig,
                        backdrop = backdrop,
                        buttonGlassEnabled = readMenuBottomBarButtonLiquidGlassEnabled(
                            backdrop = backdrop,
                            menuConfig = state.menuConfig,
                        ),
                        glassThumbEnabled = false,
                    )
                }
            }
        }

        // Bottom menu + floating icon row (bottom positions)
        AnimatedVisibility(
            visible = state.menuVisible || searchMenuVisible,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.menuVisible &&
                    state.menuConfig.showTitleBarIcons &&
                    state.menuConfig.titleBarIconPosition >= 2
                ) {
                    FloatingIconRow(
                        state = state,
                        colors = menuColors,
                        alignment = if (state.menuConfig.titleBarIconPosition == 2) {
                            Alignment.Start
                        } else {
                            Alignment.End
                        },
                        onIntent = onIntent,
                        backdrop = backdrop,
                    )
                }
                ReadBookMenuSurface(
                    contentTarget = contentTarget,
                    state = state,
                    colors = menuColors,
                    onIntent = onIntent,
                    context = context,
                    backdrop = backdrop,
                    hazeState = hazeState,
                    readStylePage = readStylePage,
                    onReadStylePageChanged = { readStylePage = it },
                )
            }
        }
    }
}

private sealed interface ReadBookMenuContent {
    data object Search : ReadBookMenuContent
    data class Route(val route: ReadBookMenuRoute) : ReadBookMenuContent
}

@Composable
private fun ReadBookMenuSurface(
    contentTarget: ReadBookMenuContent,
    state: ReadBookUiState,
    colors: ReadMenuColors,
    onIntent: (ReadBookIntent) -> Unit,
    context: Context,
    backdrop: Backdrop?,
    hazeState: HazeState?,
    readStylePage: Int,
    onReadStylePageChanged: (Int) -> Unit,
) {
    val route = when (contentTarget) {
        ReadBookMenuContent.Search -> ReadBookMenuRoute.Main
        is ReadBookMenuContent.Route -> contentTarget.route
    }
    val expanded = route != ReadBookMenuRoute.Main
    val dialogLikeRoute = route == ReadBookMenuRoute.PaddingConfig || route == ReadBookMenuRoute.HeaderFooterConfig
    val density = LocalDensity.current
    val windowSize = LocalWindowInfo.current.containerSize
    var surfaceHeightPx by remember { mutableIntStateOf(0) }
    val morphProgress by animateFloatAsState(
        targetValue = if (dialogLikeRoute) 1f else 0f,
        label = "ReadBookMenuMorph",
    )
    val maxHeight = with(density) {
        windowSize.height.toDp() * 0.64f
    }
    val screenWidth = with(density) { windowSize.width.toDp() }
    val dialogAvailableWidth = screenWidth - 48.dp
    val dialogWidth = if (dialogAvailableWidth < 560.dp) {
        dialogAvailableWidth
    } else {
        560.dp
    }
    val isFloating = state.menuConfig.readMenuFloatingBottomBar
    val orientation = LocalConfiguration.current.orientation
    val currentNavBarHeight = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    var lastValidNavBarHeightValue by rememberSaveable(orientation) { mutableFloatStateOf(currentNavBarHeight.value) }
    if (currentNavBarHeight.value > 0f && lastValidNavBarHeightValue != currentNavBarHeight.value) {
        lastValidNavBarHeightValue = currentNavBarHeight.value
    }
    val navBarHeight = if (currentNavBarHeight.value > 0f) currentNavBarHeight else lastValidNavBarHeightValue.dp
    val floatingHorizontalMargin = if (isFloating) 16.dp else 0.dp
    val floatingBottomMargin = if (isFloating) 16.dp + navBarHeight else 0.dp
    val mainHorizontalMargin =
        if (expanded && !isFloating) 0.dp else floatingHorizontalMargin
    val mainBottomMargin =
        if (expanded && !isFloating) 0.dp else floatingBottomMargin
    val mainCorner = state.menuConfig.readMenuBottomCornerRadius.dp
    val mainWidth = (screenWidth - mainHorizontalMargin * 2).coerceAtLeast(0.dp)
    val surfaceWidth = if (expanded) {
        if (isFloating && !dialogLikeRoute) mainWidth
        else lerp(screenWidth, dialogWidth, morphProgress)
    } else {
        mainWidth
    }
    val bottomTopCorner by animateDpAsState(
        targetValue = if (expanded && !isFloating) 24.dp else 0.dp,
        label = "ReadBookMenuCorner",
    )
    val corner = lerp(bottomTopCorner, 28.dp, morphProgress)
    val bottomCorner = lerp(0.dp, 28.dp, morphProgress)
    val surfaceShape = if (expanded) {
        if (isFloating && !dialogLikeRoute) {
            RoundedCornerShape(mainCorner)
        } else {
            RoundedCornerShape(
                topStart = corner,
                topEnd = corner,
                bottomStart = bottomCorner,
                bottomEnd = bottomCorner,
            )
        }
    } else if (isFloating) {
        RoundedCornerShape(mainCorner)
    } else {
        RoundedCornerShape(topStart = mainCorner, topEnd = mainCorner)
    }

    val bottomBarBorderWidth = state.menuConfig.readMenuBorderWidth
    val bottomBarBorderColor = (if (ReadStyleResolver.isNightTheme()) {
        state.menuConfig.readMenuBorderColorNight
    } else {
        state.menuConfig.readMenuBorderColor
    }).takeIf { it != 0 }
        ?: LegadoTheme.colorScheme.outlineVariant.hashCode()
    val extendSurfaceToNavigationBar = !isFloating && !dialogLikeRoute
    val useLiquidGlass = readMenuBottomBarLiquidGlassEnabled(
        backdrop = backdrop,
        menuConfig = state.menuConfig,
        isFloating = isFloating,
    )
    val useHaze = readMenuBottomBarHazeEnabled(
        hazeState = hazeState,
        menuConfig = state.menuConfig,
        isFloating = isFloating,
    )
    val useBottomBarButtonGlass = readMenuBottomBarButtonLiquidGlassEnabled(
        backdrop = backdrop,
        menuConfig = state.menuConfig,
    )
    val useLens = useLiquidGlass && isFloating && mainCorner > 0.dp
    val bottomBarProgressiveBlur = route == ReadBookMenuRoute.Main &&
            !isFloating &&
            state.menuConfig.readMenuBottomBarBlurStyle == ReadMenuBlurStyle.Progressive
    val bottomBarTextColor = if (bottomBarProgressiveBlur) {
        Color.White.copy(alpha = 0.87f).compositeOver(colors.background)
    } else {
        LegadoTheme.colorScheme.onSurface
    }
    val surfaceWindowInsetSides = when {
        isFloating || extendSurfaceToNavigationBar -> WindowInsetsSides.Horizontal
        else -> WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
    }

    Surface(
        modifier = Modifier
            .padding(
                start = mainHorizontalMargin,
                end = mainHorizontalMargin,
                bottom = mainBottomMargin,
            )
            .then(
                if (route == ReadBookMenuRoute.Main) {
                    Modifier
                } else {
                    Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(surfaceWindowInsetSides)
                    )
                }
            )
            .width(surfaceWidth)
            .heightIn(max = maxHeight)
            .onSizeChanged { surfaceHeightPx = it.height }
            .offset {
                val dialogLiftPx = ((windowSize.height - surfaceHeightPx) / 2f) * morphProgress
                IntOffset(x = 0, y = -dialogLiftPx.roundToInt())
            }
            .then(
                if (useLiquidGlass) {
                    Modifier.readMenuLiquidGlass(
                        backdrop = backdrop,
                        colors = colors,
                        shape = surfaceShape,
                        useTopBarStyle = false,
                        useLens = useLens,
                        menuConfig = state.menuConfig,
                    )
                } else {
                    Modifier
                }
            )
            .then(
                if (useHaze && hazeState != null) {
                    Modifier.readMenuBottomBarHazeEffect(
                        state = hazeState,
                        colors = colors,
                        shape = surfaceShape,
                        menuConfig = state.menuConfig,
                        progressive = bottomBarProgressiveBlur,
                    )
                } else {
                    Modifier
                }
            )
            .drawWithCache {
                val strokeWidthPx = bottomBarBorderWidth.dp.toPx()
                val outline = surfaceShape.createOutline(size, layoutDirection, this)
                val strokeStyle = Stroke(width = strokeWidthPx * 2)
                val outlinePath = when (outline) {
                    is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                    is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
                    is Outline.Generic -> outline.path
                }
                onDrawBehind {
                    if (bottomBarBorderWidth > 0) {
                        drawPath(
                            path = outlinePath,
                            color = Color(bottomBarBorderColor),
                            style = strokeStyle,
                        )
                    }
                }
            },
        shape = surfaceShape,
        color = if (useLiquidGlass || useHaze) Color.Transparent else colors.background.copy(
            alpha = state.menuConfig.readMenuBlurAlpha.coerceIn(0, 100) / 100f
        ),
        contentColor = colors.content
    ) {
        AnimatedContent(
            targetState = contentTarget,
            transitionSpec = {
                (slideInVertically { it / 4 } + fadeIn())
                    .togetherWith(slideOutVertically { -it / 4 } + fadeOut())
                    .using(SizeTransform(clip = true))
            },
            label = "ReadBookMenuRoute",
        ) { target ->
            when (target) {
                ReadBookMenuContent.Search -> {
                    SearchBottomMenuContent(
                        state = state,
                        colors = colors,
                        onIntent = onIntent,
                        bottomPadding = if (extendSurfaceToNavigationBar) navBarHeight + 16.dp else 16.dp,
                        surfaceEffectEnabled = useLiquidGlass || useHaze,
                    )
                }

                is ReadBookMenuContent.Route -> when (val targetRoute = target.route) {
                    ReadBookMenuRoute.Main -> {
                    MenuBottomBar(
                        state = state,
                        colors = colors,
                        onIntent = onIntent,
                        context = context,
                        bottomPadding = if (extendSurfaceToNavigationBar) navBarHeight + 16.dp else 16.dp,
                        surfaceEffectEnabled = useLiquidGlass || useHaze,
                        buttonGlassEnabled = useBottomBarButtonGlass,
                        backdrop = backdrop,
                        labelColor = bottomBarTextColor,
                    )
                }

                    ReadBookMenuRoute.ReadStyle -> {
                        ReadBookMenuRoutePage(
                            title = stringResource(R.string.read_config),
                            maxHeight = maxHeight,
                            bottomPadding = if (extendSurfaceToNavigationBar) navBarHeight else 0.dp,
                            animateSize = false,
                            onBack = { onIntent(ReadBookIntent.ReadMenuBack) },
                        ) {
                            ReadStyleContent(
                                onOpenPaddingConfig = {
                                    onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.PaddingConfig))
                                },
                                onOpenHeaderFooterConfig = {
                                    onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.HeaderFooterConfig))
                                },
                                onOpenMoreConfig = {
                                    onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.MoreConfig))
                                },
                                onOpenBgTextConfig = { index ->
                                    onIntent(ReadBookIntent.OpenBgTextConfig(index))
                                },
                                onOpenTextTitle = {
                                    onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.TextTitle))
                                },
                                onOpenNoveliaDisplay = {
                                    onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.NoveliaWebReader))
                                },
                                onOpenFontSelect = {
                                    onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.FontSelect))
                                },
                                onToggleDayNight = {
                                    onIntent(ReadBookIntent.ToggleDayNight)
                                },
                                onPageChanged = onReadStylePageChanged,
                                readMenuCustomIcons = state.menuConfig.readMenuCustomIcons,
                                bottomBarButtons = state.menuConfig.bottomBarButtons,
                                onIntent = onIntent,
                                styleConfig = state.styleConfig,
                            )
                        }
                    }

                    ReadBookMenuRoute.PaddingConfig -> {
                        ReadBookMenuRoutePage(
                            title = stringResource(R.string.padding),
                            maxHeight = maxHeight,
                            scrollContent = true,
                            bottomPadding = if (extendSurfaceToNavigationBar) navBarHeight else 0.dp,
                            onBack = { onIntent(ReadBookIntent.ReadMenuBack) },
                        ) {
                            PaddingConfigContent(
                                onIntent = onIntent,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }

                    ReadBookMenuRoute.HeaderFooterConfig -> {
                        ReadBookMenuRoutePage(
                            title = stringResource(R.string.header_footer),
                            maxHeight = maxHeight,
                            scrollContent = false,
                            bottomPadding = if (extendSurfaceToNavigationBar) navBarHeight else 0.dp,
                            onBack = { onIntent(ReadBookIntent.ReadMenuBack) },
                        ) {
                            HeaderFooterPage(
                                onIntent = onIntent,
                            )
                        }
                    }

                    ReadBookMenuRoute.TextTitle -> {
                        ReadBookMenuRoutePage(
                            title = stringResource(R.string.read_config_text_effects),
                            maxHeight = maxHeight,
                            bottomPadding = if (extendSurfaceToNavigationBar) navBarHeight else 0.dp,
                            animateSize = false,
                            onBack = { onIntent(ReadBookIntent.ReadMenuBack) },
                        ) {
                            ReadStyleTextTitleContent(
                                onOpenShadowSet = {
                                    onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.ShadowSet))
                                },
                                onOpenUnderlineConfig = {
                                    onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.UnderlineConfig))
                                },
                                onOpenHighlightRule = {
                                    onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.HighlightRuleConfig))
                                },
                                onOpenFontSelect = {
                                    onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.FontSelect))
                                },
                                onOpenTitleFontSelect = {
                                    onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.TitleFontSelect))
                                },
                                onOpenSecondaryFontSelect = {
                                    onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.SecondaryFontSelect))
                                },
                                showSecondaryTypeface = state.styleConfig.showSecondaryTypeface,
                                showReadingLanguage = state.isNoveliaWebBook,
                                noveliaWebReaderSettings = state.noveliaWebReaderSettings,
                                onIntent = onIntent,
                            )
                        }
                    }

                    ReadBookMenuRoute.ReadAloud -> {
                        ReadBookMenuRoutePage(
                            title = stringResource(R.string.aloud_config),
                            maxHeight = maxHeight,
                            scrollContent = true,
                            bottomPadding = if (extendSurfaceToNavigationBar) navBarHeight else 0.dp,
                            onBack = { onIntent(ReadBookIntent.ReadMenuBack) },
                        ) {
                            ReadAloudContent(
                                state = state,
                                onIntent = onIntent,
                                onDismissRequest = { onIntent(ReadBookIntent.HideMenu) },
                                onOpenChapterList = {
                                    onIntent(ReadBookIntent.HideMenu)
                                    onIntent(ReadBookIntent.OpenChapterList)
                                },
                                onGoToBackground = {
                                    onIntent(ReadBookIntent.CloseReadBook(keepReadAloud = true))
                                },
                                onShowReadAloudConfig = {
                                    onIntent(ReadBookIntent.ShowReadAloudConfig)
                                },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }

                ReadBookMenuRoute.AutoRead -> {
                    ReadBookMenuRoutePage(
                        title = stringResource(R.string.auto_page_speed),
                        maxHeight = maxHeight,
                        scrollContent = true,
                        bottomPadding = if (extendSurfaceToNavigationBar) navBarHeight else 0.dp,
                        onBack = { onIntent(ReadBookIntent.ReadMenuBack) },
                    ) {
                        AutoReadContent(
                            onDismissRequest = { onIntent(ReadBookIntent.HideMenu) },
                            onIntent = onIntent,
                            onOpenChapterList = {
                                onIntent(ReadBookIntent.HideMenu)
                                onIntent(ReadBookIntent.OpenChapterList)
                            },
                            onStopAutoPage = { onIntent(ReadBookIntent.StopAutoPage) },
                            onShowPageAnimConfig = {
                                onIntent(ReadBookIntent.ShowPageAnimConfig)
                            },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }

                ReadBookMenuRoute.NoveliaWebReader -> {
                    ReadBookMenuRoutePage(
            title = stringResource(R.string.novelia_display),
                        maxHeight = maxHeight,
                        scrollContent = true,
                        bottomPadding = if (extendSurfaceToNavigationBar) navBarHeight else 0.dp,
                        onBack = { onIntent(ReadBookIntent.ReadMenuBack) },
                    ) {
                        NoveliaWebReaderSettingsContent(
                            settings = state.noveliaWebReaderSettings,
                            llmTranslationEnabled = state.translationMode,
                            chapterAvailableEngines = state.noveliaChapterAvailableEngines,
                            showTranslationSourceToggle =
                                state.book?.origin == NoveliaBookMirror.ORIGIN_WEB,
                            unavailableEngineLabel = stringResource(R.string.novelia_no_translation_for_chapter),
                            onSettingsChange = {
                                onIntent(ReadBookIntent.UpdateNoveliaWebReaderSettings(it))
                            },
                            onToggleLlmTranslation = {
                                onIntent(ReadBookIntent.ToggleTranslation)
                            },
                        )
                    }
                }

                }
            }
        }
    }
}

@Composable
private fun ReadBookMenuRoutePage(
    title: String,
    maxHeight: Dp,
    scrollContent: Boolean = false,
    bottomPadding: Dp = 0.dp,
    animateSize: Boolean = true,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .let { if (animateSize) it.animateContentSize() else it }
            .padding(top = 16.dp, bottom = 16.dp + bottomPadding),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallTonalButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
            )
            Text(
                text = title,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                style = LegadoTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(48.dp))
        }

        if (scrollContent) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                content()
            }
        } else {
            content()
        }
    }
}

@Composable
private fun MenuTitleBar(
    state: ReadBookUiState,
    colors: ReadMenuColors,
    onIntent: (ReadBookIntent) -> Unit,
    backdrop: Backdrop?,
    hazeState: HazeState?,
) {
    val titleBarMode = ReadConfig.titleBarMode

    val topBarBorderWidth = state.menuConfig.readMenuBorderWidth
    val topBarBorderColor = (if (ReadStyleResolver.isNightTheme()) {
        state.menuConfig.readMenuBorderColorNight
    } else {
        state.menuConfig.readMenuBorderColor
    }).takeIf { it != 0 }
        ?: LegadoTheme.colorScheme.outlineVariant.hashCode()
    val topBarAlpha = state.menuConfig.readMenuBlurAlpha.coerceIn(0, 100) / 100f
    val useTopBarBlur = readMenuTopBarHazeEnabled(hazeState, state.menuConfig)
    val topBarProgressiveBlur = state.menuConfig.readMenuTopBarBlurStyle ==
            ReadMenuBlurStyle.Progressive
    val progressiveBlurActive = useTopBarBlur && topBarProgressiveBlur
    val titleTextColor = if (progressiveBlurActive) {
        Color.White.copy(alpha = 0.72f).compositeOver(colors.background)
    } else {
        LegadoTheme.colorScheme.onSurface
    }
    val labelStyle = if (progressiveBlurActive) {
        LegadoTheme.typography.labelSmallEmphasized.copy(
            shadow = androidx.compose.ui.graphics.Shadow(
                color = Color.Black.copy(alpha = 0.12f),
                offset = Offset.Zero,
                blurRadius = 12f,
            )
        )
    } else {
        LegadoTheme.typography.labelSmallEmphasized
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (useTopBarBlur && hazeState != null) {
                    Modifier
                        .background(
                            if (topBarProgressiveBlur) {
                                readMenuTopBarSurfaceBrush(
                                    colors = colors,
                                    alpha = topBarAlpha,
                                )
                            } else {
                                readMenuTopBarSurfaceBrush(colors, topBarAlpha)
                            }
                        )
                        .readMenuHazeEffect(
                            state = hazeState,
                            colors = colors,
                            menuConfig = state.menuConfig,
                            progressive = topBarProgressiveBlur,
                        )
                } else {
                    Modifier.background(colors.background.copy(alpha = topBarAlpha))
                }
            )
            .then(
                if (topBarBorderWidth > 0) {
                    Modifier.drawBehind {
                        val strokeWidth = topBarBorderWidth.dp.toPx()
                        drawLine(
                            color = Color(topBarBorderColor),
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = strokeWidth,
                        )
                    }
                } else Modifier
            )
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            )
    ) {
        val useTitleCapsule = readMenuTopBarTitleCapsuleEnabled(backdrop, state.menuConfig)
                && progressiveBlurActive
        val capsuleIconColor = LegadoTheme.colorScheme.onSurfaceVariant

        // Title row: left group (back + capsule/title) + right group (actions)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Left group: back + capsule/title — fills remaining space
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MenuTitleGlassButton(
                    onClick = { onIntent(ReadBookIntent.CloseReadBook()) },
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    state = state,
                    colors = colors,
                    backdrop = backdrop,
                )

                if (useTitleCapsule) {
                    TitleCapsuleGlassLayout(
                        state = state,
                        colors = colors,
                        onIntent = onIntent,
                        backdrop = backdrop,
                        titleTextColor = capsuleIconColor,
                    )
                } else if (titleBarMode != "1" && titleBarMode != "3") {
                    AppText(
                        text = state.bookName,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onIntent(ReadBookIntent.OpenBookInfo) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        style = LegadoTheme.typography.titleMedium.copy(
                            shadow = androidx.compose.ui.graphics.Shadow(
                                color = Color.Black.copy(alpha = 0.12f),
                                offset = Offset.Zero,
                                blurRadius = 12f
                            )
                        ),
                        color = titleTextColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Right group: actions driven by titleBarActions
            TitleBarActionButtons(
                state = state,
                colors = colors,
                onIntent = onIntent,
                backdrop = backdrop,
            )
        }

        // Book name on its own line (mode "1") — hidden when capsule is active
        if (titleBarMode == "1" && !useTitleCapsule) {
            AppText(
                text = state.bookName,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onIntent(ReadBookIntent.OpenBookInfo) }
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                style = LegadoTheme.typography.titleMedium.copy(
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = Color.Black.copy(alpha = 0.12f),
                        offset = Offset.Zero,
                        blurRadius = 12f
                    )
                ),
                color = titleTextColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Chapter name + source action (modes "0" and "1") — hidden when capsule is active
        if ((titleBarMode == "0" || titleBarMode == "1") && !useTitleCapsule) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = state.chapterName,
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (!state.isLocalBook) {
                                Modifier.combinedClickable(
                                    onClick = { onIntent(ReadBookIntent.OpenChapterUrl) },
                                    onLongClick = {
                                        onIntent(ReadBookIntent.ToggleReadUrlInBrowser)
                                    },
                                )
                            } else {
                                Modifier
                            }
                        ),
                    style = labelStyle,
                    color = titleTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

            }
        }

        Spacer(Modifier.height(4.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MenuTitleGlassButton(
    onClick: () -> Unit,
    icon: ImageVector,
    state: ReadBookUiState,
    colors: ReadMenuColors,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    contentDescription: String? = null,
    customIconPath: String? = null,
    selected: Boolean = false,
) {
    ReadMenuGlassButtonSurface(
        onClick = onClick,
        colors = colors,
        backdrop = backdrop,
        menuConfig = state.menuConfig,
        glassEnabled = readMenuTopBarButtonLiquidGlassEnabled(backdrop, state.menuConfig),
        modifier = modifier,
        onLongClick = onLongClick,
        selected = selected,
    ) { tint ->
        if (customIconPath.isNullOrBlank()) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        } else {
            AsyncImage(
                model = customIconPath,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReadMenuGlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    colors: ReadMenuColors,
    backdrop: Backdrop?,
    menuConfig: ReadMenuConfig,
    glassEnabled: Boolean,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
    contentDescription: String? = null,
) {
    ReadMenuGlassButtonSurface(
        onClick = onClick,
        colors = colors,
        backdrop = backdrop,
        menuConfig = menuConfig,
        glassEnabled = glassEnabled,
        modifier = modifier,
        onLongClick = onLongClick,
        selected = selected,
    ) { tint ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReadMenuGlassButtonSurface(
    onClick: () -> Unit,
    colors: ReadMenuColors,
    backdrop: Backdrop?,
    menuConfig: ReadMenuConfig,
    glassEnabled: Boolean,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
    content: @Composable (Color) -> Unit,
) {
    val shape = CircleShape
    val tint = when {
        selected -> LegadoTheme.colorScheme.primary
        else -> LegadoTheme.colorScheme.onSurfaceVariant
    }
    val containerColor = when {
        selected -> LegadoTheme.colorScheme.secondaryContainer
        else -> LegadoTheme.colorScheme.surfaceContainerLow
    }
    val border = if (selected) {
        BorderStroke(1.5.dp, LegadoTheme.colorScheme.secondary)
    } else {
        null
    }
    val outerSize = if (glassEnabled) 48.dp else 40.dp
    val innerSize = 40.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(outerSize),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(innerSize)
                .then(
                    if (glassEnabled) {
                        Modifier.readMenuLiquidGlass(
                            backdrop = backdrop,
                            colors = colors,
                            shape = shape,
                            useTopBarStyle = true,
                            useLens = true,
                            blurRadius = 32.dp,
                            interactive = true,
                            menuConfig = menuConfig,
                        )
                    } else {
                        Modifier
                            .clip(shape)
                            .background(containerColor, shape)
                    }
                )
                .then(if (border != null) Modifier.border(border, shape) else Modifier)
                .combinedClickable(
                    indication = if (glassEnabled) null else LocalIndication.current,
                    interactionSource = remember { MutableInteractionSource() },
                    role = Role.Button,
                    onLongClick = onLongClick,
                    onClick = onClick,
                )
                .semantics {
                    if (selected) {
                        this.selected = true
                    }
                },
        ) {
            content(tint)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.TitleCapsuleGlassLayout(
    state: ReadBookUiState,
    colors: ReadMenuColors,
    onIntent: (ReadBookIntent) -> Unit,
    backdrop: Backdrop?,
    titleTextColor: Color,
) {
    val pillShape = RoundedCornerShape(50)

    Row(
        modifier = Modifier
            .weight(1f)
            .padding(start = 12.dp)
            .height(40.dp)
            .readMenuLiquidGlass(
                backdrop = backdrop,
                colors = colors,
                shape = pillShape,
                useTopBarStyle = true,
                useLens = false,
                blurRadius = 32.dp,
                menuConfig = state.menuConfig,
            )
            .then(
                if (!state.isLocalBook) {
                    Modifier.combinedClickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = { onIntent(ReadBookIntent.OpenBookInfo) },
                        onLongClick = { onIntent(ReadBookIntent.OpenChapterUrl) },
                    )
                } else {
                    Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                    ) { onIntent(ReadBookIntent.OpenBookInfo) }
                }
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
        ) {
            AppText(
                text = state.bookName,
                style = LegadoTheme.typography.labelMediumEmphasized,
                color = titleTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (state.chapterName.isNotBlank()) {
                AppText(
                    text = state.chapterName,
                    style = LegadoTheme.typography.labelSmall,
                    color = titleTextColor.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ReadMenuLongPressDropdown(
    menu: ReadMenuLongPressMenu?,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onIntent: (ReadBookIntent) -> Unit,
) {
    if (menu == null) return
    RoundDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
    ) { dismiss ->
        when (menu) {
            ReadMenuLongPressMenu.Refresh -> {
                RoundDropdownMenuItem(
                    text = stringResource(R.string.menu_refresh_dur),
                    onClick = {
                        dismiss()
                        onIntent(ReadBookIntent.MenuRefreshDur)
                    },
                )
                RoundDropdownMenuItem(
                    text = stringResource(R.string.menu_refresh_after),
                    onClick = {
                        dismiss()
                        onIntent(ReadBookIntent.MenuRefreshAfter)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MergedGlassIconButton(
    icon: ImageVector,
    tint: Color,
    description: String?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
    customIconPath: String? = null,
) {
    val iconTint = if (selected) LegadoTheme.colorScheme.primary else tint
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        role = Role.Button,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                } else {
                    Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        role = Role.Button,
                        onClick = onClick,
                    )
                }
            )
            .semantics {
                if (selected) {
                    this.selected = true
                }
                if (description != null) {
                    contentDescription = description
                }
            },
    ) {
        if (customIconPath.isNullOrBlank()) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        } else {
            AsyncImage(
                model = customIconPath,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape),
            )
        }
    }
}

@Composable
private fun MenuTitleBarMergedGlassButton(
    state: ReadBookUiState,
    colors: ReadMenuColors,
    backdrop: Backdrop?,
    actions: List<ReadMenuActionDef>,
    itemContent: @Composable (ReadMenuActionDef) -> Unit,
) {
    val pillShape = RoundedCornerShape(50)
    val tint = LegadoTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .height(40.dp)
            .readMenuLiquidGlass(
                backdrop = backdrop,
                colors = colors,
                shape = pillShape,
                useTopBarStyle = true,
                useLens = true,
                blurRadius = 32.dp,
                interactive = true,
                menuConfig = state.menuConfig,
            )
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEachIndexed { index, def ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(20.dp)
                        .background(tint.copy(alpha = 0.15f)),
                )
            }
            itemContent(def)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TitleBarActionButtons(
    state: ReadBookUiState,
    colors: ReadMenuColors,
    onIntent: (ReadBookIntent) -> Unit,
    backdrop: Backdrop?,
) {
    val context = LocalContext.current
    val actions = loadTitleBarActions(context, state, onIntent)
    val customIcons = state.menuConfig.titleBarCustomIcons
    val merged = readMenuTopBarButtonLiquidGlassEnabled(backdrop, state.menuConfig)
    var expandedMenuId by remember { mutableStateOf<String?>(null) }

    val itemContent: @Composable (ReadMenuActionDef) -> Unit = { def ->
        val longPressMenu = def.longPressMenu
        val onLongClick = when {
            longPressMenu != null -> ({ expandedMenuId = def.id })
            def.onLongClick != null -> def.onLongClick
            else -> null
        }
        Box {
            if (merged) {
                MergedGlassIconButton(
                    icon = def.icon,
                    tint = LegadoTheme.colorScheme.onSurfaceVariant,
                    description = def.label,
                    onClick = def.onClick,
                    onLongClick = onLongClick,
                    selected = def.isActive,
                    customIconPath = customIcons[def.id],
                )
            } else {
                MenuTitleGlassButton(
                    onClick = def.onClick,
                    icon = def.icon,
                    state = state,
                    colors = colors,
                    backdrop = backdrop,
                    onLongClick = onLongClick,
                    contentDescription = def.label,
                    customIconPath = customIcons[def.id],
                    selected = def.isActive,
                )
            }
            ReadMenuLongPressDropdown(
                menu = longPressMenu,
                expanded = expandedMenuId == def.id,
                onDismissRequest = { expandedMenuId = null },
                onIntent = onIntent,
            )
        }
    }

    if (merged) {
        MenuTitleBarMergedGlassButton(
            state = state,
            colors = colors,
            backdrop = backdrop,
            actions = actions,
            itemContent = itemContent,
        )
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEach { def -> itemContent(def) }
        }
    }
}

@Composable
private fun FloatingIconRow(
    state: ReadBookUiState,
    colors: ReadMenuColors,
    alignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    onIntent: (ReadBookIntent) -> Unit,
    backdrop: Backdrop?,
) {
    val context = LocalContext.current
    val defs = buildAllReadMenuActionDefs(context, state, onIntent)
    val titleBarIcons = selectConfiguredReadMenuActions(state.menuConfig.titleBarButtons, defs)

    if (titleBarIcons.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(all = 16.dp),
        horizontalArrangement = when (alignment) {
            Alignment.Start -> Arrangement.Start
            Alignment.End -> Arrangement.End
            else -> Arrangement.Center
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        titleBarIcons.forEach { action ->
            var expanded by remember(action.id) { mutableStateOf(false) }
            val onLongClick = if (action.longPressMenu != null) {
                { expanded = true }
            } else {
                action.onLongClick
            }
            val customPath = state.menuConfig.titleBarCustomIcons[action.id]
            val isCustom = !customPath.isNullOrBlank()
            Box {
                ReadMenuGlassButtonSurface(
                    onClick = action.onClick,
                    colors = colors,
                    backdrop = backdrop,
                    menuConfig = state.menuConfig,
                    glassEnabled = !isCustom && state.menuConfig.readMenuFloatingIconLiquidGlass &&
                        readMenuLiquidGlassAvailable(backdrop),
                    selected = action.isActive,
                    modifier = Modifier.padding(horizontal = 4.dp),
                    onLongClick = onLongClick,
                ) { _ ->
                    if (isCustom) {
                        AsyncImage(
                            model = customPath,
                            contentDescription = action.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Icon(
                            imageVector = action.icon,
                            contentDescription = action.label,
                            tint = if (action.isActive) {
                                LegadoTheme.colorScheme.primary
                            } else {
                                colors.content
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                ReadMenuLongPressDropdown(
                    menu = action.longPressMenu,
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    onIntent = onIntent,
                )
            }
        }
    }
}

@Composable
private fun SearchBottomMenuContent(
    state: ReadBookUiState,
    colors: ReadMenuColors,
    onIntent: (ReadBookIntent) -> Unit,
    bottomPadding: Dp = 0.dp,
    surfaceEffectEnabled: Boolean = false,
) {
    val totalResults = state.searchResultList.size
    val currentIndex = state.searchResultIndex.coerceIn(0, (totalResults - 1).coerceAtLeast(0))
    val percent = if (totalResults > 0) {
        ((currentIndex + 1) * 100 / totalResults)
    } else {
        0
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
            )
            .padding(top = 12.dp, bottom = bottomPadding)
            .animateContentSize(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchInfoPill(
                modifier = Modifier.weight(0.7f),
            ) {
                Text(
                    text = if (totalResults > 0) "${currentIndex + 1} / $totalResults" else "0 / 0",
                    style = LegadoTheme.typography.titleSmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$percent%",
                    style = LegadoTheme.typography.bodySmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            SearchInfoPill(
                modifier = Modifier.weight(1.3f),
            ) {
                Text(
                    text = state.chapterName.ifBlank { "-" },
                    style = LegadoTheme.typography.bodyMedium,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchMenuActionButton(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Search,
                text = stringResource(R.string.search_content),
                onClick = { onIntent(ReadBookIntent.OpenSearch(null)) },
            )
            SearchMenuActionButton(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Menu,
                text = stringResource(R.string.main_menu),
                onClick = {
                    onIntent(ReadBookIntent.HideSearchMenu)
                    onIntent(ReadBookIntent.ShowMenu)
                },
            )
            SearchMenuActionButton(
                modifier = Modifier.weight(0.55f),
                icon = Icons.Default.Close,
                text = stringResource(R.string.exit),
                onClick = { onIntent(ReadBookIntent.ExitSearch) },
            )
        }
    }
}

@Composable
private fun SearchInfoPill(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(LegadoTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content,
    )
}

@Composable
private fun SearchMenuActionButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(LegadoTheme.colorScheme.surfaceContainerLow)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = LegadoTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = LegadoTheme.typography.labelMediumEmphasized,
            color = LegadoTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MenuBottomBar(
    state: ReadBookUiState,
    colors: ReadMenuColors,
    onIntent: (ReadBookIntent) -> Unit,
    context: Context,
    bottomPadding: Dp = 0.dp,
    surfaceEffectEnabled: Boolean = false,
    buttonGlassEnabled: Boolean = false,
    backdrop: Backdrop? = null,
    labelColor: Color = LegadoTheme.colorScheme.onSurface,
) {
    val seekMax = state.seekMax.coerceAtLeast(0)
    val sliderMax = seekMax.toFloat().coerceAtLeast(1f)
    var sliderValue by remember { mutableFloatStateOf(state.seekProgress.coerceIn(0, seekMax).toFloat()) }
    var sliderDragging by remember { mutableStateOf(false) }
    var previewPageIndex by remember { mutableIntStateOf(state.seekProgress.coerceIn(0, seekMax)) }
    val toolButtonsBottomPadding = if (buttonGlassEnabled) 6.dp else 0.dp
    val contentBottomPadding = if (bottomPadding > toolButtonsBottomPadding) {
        bottomPadding - toolButtonsBottomPadding
    } else {
        0.dp
    }
    val progressBarBehavior = ReadConfig.progressBarBehavior

    // 按页预览已经执行跳页，松手、轨道点击和无障碍提交共享同一个去重判断。
    fun skipToPageIfChanged(target: Int) {
        if (target == previewPageIndex) return
        previewPageIndex = target
        onIntent(ReadBookIntent.SkipToPage(target))
    }

    fun commitSliderValue(value: Float) {
        val target = value.roundToInt().coerceIn(0, seekMax)
        sliderDragging = false
        sliderValue = target.toFloat()
        if (progressBarBehavior == "page") {
            skipToPageIfChanged(target)
        } else {
            onIntent(ReadBookIntent.SeekToChapter(target))
        }
    }

    fun updateSliderValue(value: Float) {
        val coercedValue = value.coerceIn(0f, sliderMax)
        sliderDragging = true
        sliderValue = coercedValue
        if (progressBarBehavior == "page") {
            skipToPageIfChanged(coercedValue.roundToInt().coerceIn(0, seekMax))
        }
    }

    LaunchedEffect(state.seekProgress, seekMax, progressBarBehavior) {
        // 阅读器会延迟回报页码，拖动期间不要用较早的回报覆盖刚预览的目标。
        if (!sliderDragging) {
            val progress = state.seekProgress.coerceIn(0, seekMax)
            previewPageIndex = progress
            sliderValue = progress.toFloat()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
            )
            .padding(top = 8.dp, bottom = contentBottomPadding)
            .animateContentSize(),
    ) {
        if (state.menuConfig.showBrightnessView == "1") {
            BrightnessBar(
                brightness = state.menuConfig.readBrightness,
                onBrightnessChange = { value ->
                    onIntent(ReadBookIntent.SetBrightness(value))
                },
                brightnessAuto = state.menuConfig.brightnessAuto,
                onToggleAuto = {
                    onIntent(ReadBookIntent.ToggleBrightnessAuto(!state.menuConfig.brightnessAuto))
                },
                onTogglePosition = {},
                vertical = false,
                colors = colors,
                menuConfig = state.menuConfig,
                backdrop = backdrop,
                buttonGlassEnabled = buttonGlassEnabled,
                glassThumbEnabled = buttonGlassEnabled,
            )
            Spacer(Modifier.height(4.dp))
        }

        // Seek bar row: prev + slider + next
        AnimatedVisibility(visible = state.menuConfig.readSliderMode != "1") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BottomBarGlassIconButton(
                    onClick = { onIntent(ReadBookIntent.PrevChapter) },
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    colors = colors,
                    backdrop = backdrop,
                    menuConfig = state.menuConfig,
                    glassEnabled = buttonGlassEnabled,
                )

                ReadMenuSlider(
                    value = sliderValue.coerceIn(0f, sliderMax),
                    onValueChange = ::updateSliderValue,
                    onValueChangeFinished = {
                        commitSliderValue(sliderValue)
                    },
                    onValueCommit = ::commitSliderValue,
                    onDragCancel = {
                        sliderDragging = false
                        val progress = state.seekProgress.coerceIn(0, seekMax)
                        previewPageIndex = progress
                        sliderValue = progress.toFloat()
                    },
                    valueRange = 0f..sliderMax,
                    steps = (seekMax - 1).coerceAtLeast(0),
                    enabled = seekMax > 0,
                    backdrop = backdrop,
                    glassThumbEnabled = buttonGlassEnabled,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )

                BottomBarGlassIconButton(
                    onClick = { onIntent(ReadBookIntent.NextChapter) },
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    colors = colors,
                    backdrop = backdrop,
                    menuConfig = state.menuConfig,
                    glassEnabled = buttonGlassEnabled,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Tool buttons
        val toolButtons = loadToolButtons(context, state, onIntent)
        val itemsPerRow = state.menuConfig.readMenuIconItemsPerRow
        val rowCount = state.menuConfig.readMenuIconRowCount
        val pageSize = (itemsPerRow * rowCount).coerceAtLeast(1)
        val pageCount = ceil(toolButtons.size / pageSize.toFloat()).roundToInt().coerceAtLeast(1)
        val pagerState = rememberPagerState(pageCount = { pageCount })

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth(),
        ) { page ->
            val pageButtons = toolButtons.drop(page * pageSize).take(pageSize)
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = toolButtonsBottomPadding),
            ) {
                pageButtons.chunked(itemsPerRow).forEach { rowButtons ->
                    Row(
                        horizontalArrangement = when {
                            rowButtons.size > 1 -> Arrangement.SpaceBetween
                            else -> Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally)
                        },
                        modifier = Modifier
                            .fillMaxWidth(),
                    ) {
                        rowButtons.forEach { button ->
                            ToolButtonItem(
                                button = button,
                                state = state,
                                colors = colors,
                                onIntent = onIntent,
                                backdrop = backdrop,
                                glassEnabled = buttonGlassEnabled,
                                labelColor = labelColor,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomBarGlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    colors: ReadMenuColors,
    backdrop: Backdrop?,
    menuConfig: ReadMenuConfig,
    glassEnabled: Boolean,
    contentDescription: String? = null,
) {
    ReadMenuGlassIconButton(
        onClick = onClick,
        icon = icon,
        colors = colors,
        backdrop = backdrop,
        menuConfig = menuConfig,
        glassEnabled = glassEnabled,
        contentDescription = contentDescription,
    )
}

@Composable
internal fun ReadMenuSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    onValueCommit: ((Float) -> Unit)? = null,
    backdrop: Backdrop?,
    glassThumbEnabled: Boolean,
    onDragCancel: (() -> Unit)? = null,
    accessibilityLabel: String? = null,
    accessibilityValue: String? = null,
) {
    if (glassThumbEnabled && backdrop != null) {
        ReadMenuLiquidSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            visibilityThreshold = 0.001f,
            backdrop = backdrop,
            modifier = modifier,
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
            onValueCommit = onValueCommit,
            onDragCancel = onDragCancel,
            accessibilityLabel = accessibilityLabel,
            accessibilityValue = accessibilityValue,
        )
        return
    }

    val commitAction = onValueChangeFinished ?: onValueCommit?.let { commit -> { commit(value) } }

    AppSlider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.padding(horizontal = 5.dp),
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = commitAction,
    )
}

@Composable
private fun ReadMenuLiquidSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    visibilityThreshold: Float,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    onValueCommit: ((Float) -> Unit)? = null,
    onDragCancel: (() -> Unit)? = null,
    accessibilityLabel: String? = null,
    accessibilityValue: String? = null,
) {
    val accentColor = LegadoTheme.colorScheme.secondary
    val trackColor = LegadoTheme.colorScheme.surfaceContainerLow
    val thumbColor =
        Color.White.copy(alpha = 0.9f).compositeOver(LegadoTheme.colorScheme.surfaceContainerLow)
    val enabledAlpha = if (enabled) 1f else 0.38f

    // Keep callbacks fresh without recreating an in-flight drag animation.
    val currentEnabled by rememberUpdatedState(enabled)
    var currentOnValueChange by remember {
        mutableStateOf(onValueChange, referentialEqualityPolicy())
    }
    var currentOnValueCommit by remember {
        mutableStateOf(onValueCommit, referentialEqualityPolicy())
    }
    var currentOnValueChangeFinished by remember {
        mutableStateOf(onValueChangeFinished, referentialEqualityPolicy())
    }
    var currentOnDragCancel by remember {
        mutableStateOf(onDragCancel, referentialEqualityPolicy())
    }
    currentOnValueChange = onValueChange
    currentOnValueCommit = onValueCommit
    currentOnValueChangeFinished = onValueChangeFinished
    currentOnDragCancel = onDragCancel
    val trackBackdrop = rememberLayerBackdrop()

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .semantics {
                accessibilityLabel?.let { contentDescription = it }
                accessibilityValue?.let { stateDescription = it }
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = value.coerceIn(valueRange),
                    range = valueRange,
                    steps = steps,
                )
                if (!enabled) disabled()
                setProgress { target ->
                    if (!currentEnabled) {
                        false
                    } else {
                        val nextValue = target.coerceIn(valueRange)
                        currentOnValueChange(nextValue)
                        currentOnValueCommit?.invoke(nextValue)
                            ?: currentOnValueChangeFinished?.invoke()
                        true
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidth = constraints.maxWidth
        val rangeStart = valueRange.start
        val rangeEnd = valueRange.endInclusive
        val range = rangeEnd - rangeStart
        val animationScope = rememberCoroutineScope()
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        var currentDragAnimation by remember { mutableStateOf<DampedDragAnimation?>(null) }
        var activeDrag by remember { mutableStateOf<DampedDragAnimation?>(null) }
        val dampedDragAnimation = remember(animationScope, trackWidth, rangeStart, rangeEnd, isLtr) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = value,
                valueRange = valueRange,
                visibilityThreshold = visibilityThreshold,
                initialScale = 1f,
                pressedScale = 1.5f,
                onDragStarted = { activeDrag = this },
                onDragStopped = {
                    if (currentEnabled && this === currentDragAnimation && this === activeDrag) {
                        activeDrag = null
                        currentOnValueChange(targetValue)
                        currentOnValueCommit?.invoke(targetValue)
                            ?: currentOnValueChangeFinished?.invoke()
                    }
                },
                onDrag = { _, dragAmount ->
                    if (currentEnabled && this === currentDragAnimation) {
                        val delta = range * (dragAmount.x / trackWidth)
                        val nextValue = if (isLtr) {
                            (targetValue + delta).coerceIn(valueRange)
                        } else {
                            (targetValue - delta).coerceIn(valueRange)
                        }
                        updateValue(nextValue)
                        currentOnValueChange(nextValue)
                    }
                },
            )
        }

        // A replaced thumb can receive a cancellation while its old node is detached.
        // Ignore that gesture before it can submit an old chapter's value to fresh callbacks.
        currentDragAnimation = dampedDragAnimation
        DisposableEffect(dampedDragAnimation, enabled) {
            onDispose {
                if (activeDrag === dampedDragAnimation) {
                    activeDrag = null
                    currentOnDragCancel?.invoke()
                }
            }
        }

        LaunchedEffect(dampedDragAnimation, value) {
            if (dampedDragAnimation.targetValue != value) {
                dampedDragAnimation.updateValue(value)
            }
        }

        val progress = if (range == 0f) {
            0f
        } else {
            ((dampedDragAnimation.value - rangeStart) / range).coerceIn(0f, 1f)
        }

        Box(Modifier.layerBackdrop(trackBackdrop)) {
            Box(
                Modifier
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { ContinuousCapsule },
                        effects = {},
                        highlight = null,
                        shadow = {
                            Shadow(
                                radius = 8.dp,
                                color = Color.Black.copy(alpha = 0.12f),
                            )
                        },
                        innerShadow = null,
                        onDrawSurface = {
                            drawRect(trackColor.copy(alpha = enabledAlpha))
                        },
                    )
                    .pointerInput(enabled, dampedDragAnimation) {
                        if (!enabled) return@pointerInput
                        detectTapGestures { position ->
                            if (!currentEnabled) return@detectTapGestures
                            val delta = range * (position.x / trackWidth)
                            val targetValue =
                                (if (isLtr) rangeStart + delta else rangeEnd - delta)
                                    .coerceIn(valueRange)
                            dampedDragAnimation.animateToValue(targetValue)
                            currentOnValueChange(targetValue)
                            currentOnValueCommit?.invoke(targetValue)
                                ?: currentOnValueChangeFinished?.invoke()
                        }
                    }
                    .height(6f.dp)
                    .fillMaxWidth(),
            )
            Box(
                Modifier
                    .clip(ContinuousCapsule)
                    .background(accentColor.copy(alpha = enabledAlpha))
                    .height(6f.dp)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val width = (constraints.maxWidth * progress).roundToInt()
                        layout(width, placeable.height) {
                            placeable.place(0, 0)
                        }
                    },
            )
        }

        key(dampedDragAnimation) {
            Box(
                Modifier
                    .graphicsLayer {
                        alpha = enabledAlpha
                        translationX =
                            (-size.width / 2f + trackWidth * progress)
                                .coerceIn(-size.width / 4f, trackWidth - size.width * 3f / 4f) *
                                    if (isLtr) 1f else -1f
                    }
                    .then(if (enabled) dampedDragAnimation.modifier else Modifier)
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(
                            backdrop,
                            rememberBackdrop(trackBackdrop) { drawBackdrop ->
                                val pressProgress = dampedDragAnimation.pressProgress
                                val scaleX = 2f / 3f + (1f / 3f) * pressProgress
                                scale(scaleX, pressProgress) {
                                    drawBackdrop()
                                }
                            },
                        ),
                        shape = { ContinuousCapsule },
                        effects = {
                            val pressProgress = dampedDragAnimation.pressProgress
                            blur(8.dp.toPx() * (1f - pressProgress))
                            lens(
                                10.dp.toPx() * pressProgress,
                                14.dp.toPx() * pressProgress,
                                chromaticAberration = true,
                            )
                        },
                        highlight = {
                            Highlight.Ambient.copy(
                                width = Highlight.Ambient.width / 1.5f,
                                blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                                alpha = dampedDragAnimation.pressProgress,
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = 8.dp,
                                color = Color.Black.copy(alpha = 0.12f),
                            )
                        },
                        innerShadow = {
                            InnerShadow(
                                radius = 4.dp * dampedDragAnimation.pressProgress,
                                alpha = dampedDragAnimation.pressProgress,
                            )
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 10f
                            scaleX /= 1f - (velocity * 0.75f).coerceIn(-0.2f, 0.2f)
                            scaleY *= 1f - (velocity * 0.25f).coerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val pressProgress = dampedDragAnimation.pressProgress
                            drawRect(thumbColor.copy(alpha = 1f - pressProgress))
                        },
                    )
                    .size(40f.dp, 24f.dp),
            )
        }
    }
}
@Composable
private fun ToolButtonItem(
    button: ReadMenuActionDef,
    state: ReadBookUiState,
    colors: ReadMenuColors,
    onIntent: (ReadBookIntent) -> Unit,
    backdrop: Backdrop?,
    glassEnabled: Boolean,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    var longPressExpanded by remember(button.id) { mutableStateOf(false) }
    val onLongClick = if (button.longPressMenu != null) {
        { longPressExpanded = true }
    } else {
        button.onLongClick
    }
    val iconTint = if (button.isActive) LegadoTheme.colorScheme.primary else colors.content
    val customIconPath = state.menuConfig.readMenuCustomIcons[button.id]
    val badgeCount = when (button.id) {
        "replace_badge" -> state.effectiveReplaceCount
        else -> 0
    }
    val buttonShape = RoundedCornerShape(16.dp)
    val containerColor = when {
        button.isActive -> LegadoTheme.colorScheme.secondaryContainer
        state.menuConfig.readMenuIconStyle == 1 -> LegadoTheme.colorScheme.surfaceContainerLow
        else -> Color.Transparent
    }
    val borderStroke = when {
        button.isActive -> BorderStroke(1.5.dp, LegadoTheme.colorScheme.primary)
        state.menuConfig.readMenuIconStyle == 2 -> BorderStroke(1.dp, iconTint.copy(alpha = 0.45f))
        else -> null
    }

    Box(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (glassEnabled) {
                ReadMenuGlassButtonSurface(
                    onClick = button.onClick,
                    colors = colors,
                    backdrop = backdrop,
                    menuConfig = state.menuConfig,
                    glassEnabled = true,
                    selected = button.isActive,
                    onLongClick = onLongClick,
                ) { tint ->
                    ToolButtonContent(
                        button = button,
                        customIconPath = customIconPath,
                        tint = if (button.isActive) iconTint else tint,
                        badgeCount = badgeCount,
                    )
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(buttonShape)
                        .background(containerColor, buttonShape)
                        .then(
                            if (borderStroke != null) Modifier.border(
                                borderStroke,
                                buttonShape
                            ) else Modifier
                        )
                        .combinedClickable(
                            indication = LocalIndication.current,
                            interactionSource = remember { MutableInteractionSource() },
                            role = Role.Button,
                            onLongClick = onLongClick,
                            onClick = button.onClick,
                        )
                        .semantics {
                            if (button.isActive) {
                                this.selected = true
                            }
                        },
                ) {
                    ToolButtonContent(
                        button = button,
                        customIconPath = customIconPath,
                        tint = iconTint,
                        badgeCount = badgeCount,
                    )
                }
            }
            if (state.menuConfig.readMenuIconShowText) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = button.label,
                    style = LegadoTheme.typography.labelSmall.copy(
                        shadow = androidx.compose.ui.graphics.Shadow(
                            color = Color.Black.copy(alpha = 0.12f),
                            offset = Offset.Zero,
                            blurRadius = 12f,
                        )
                    ),
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        ReadMenuLongPressDropdown(
            menu = button.longPressMenu,
            expanded = longPressExpanded,
            onDismissRequest = { longPressExpanded = false },
            onIntent = onIntent,
        )
    }
}

@Composable
private fun ToolButtonContent(
    button: ReadMenuActionDef,
    customIconPath: String?,
    tint: Color,
    badgeCount: Int,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize(),
    ) {
        if (customIconPath.isNullOrBlank()) {
            Icon(
                imageVector = button.icon,
                contentDescription = button.label,
                modifier = Modifier.size(20.dp),
                tint = tint,
            )
        } else {
            AsyncImage(
                model = customIconPath,
                contentDescription = button.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape),
            )
        }
        if (badgeCount > 0) {
            Text(
                text = badgeCount.toString(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(
                        LegadoTheme.colorScheme.error,
                        RoundedCornerShape(8.dp),
                    )
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                style = LegadoTheme.typography.labelSmall,
                color = LegadoTheme.colorScheme.onError,
            )
        }
    }
}

private fun loadToolButtons(
    context: Context,
    state: ReadBookUiState,
    onIntent: (ReadBookIntent) -> Unit,
): List<ReadMenuActionDef> = selectConfiguredReadMenuActions(
    config = state.menuConfig.bottomBarButtons,
    defs = buildAllReadMenuActionDefs(context, state, onIntent),
)

private data class ReadMenuColors(
    val background: Color,
    val content: Color,
)

private fun readMenuLiquidGlassAvailable(backdrop: Backdrop?): Boolean {
    return backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
}

private fun readMenuTopBarButtonLiquidGlassEnabled(
    backdrop: Backdrop?,
    menuConfig: ReadMenuConfig,
): Boolean {
    return menuConfig.readMenuTopBarBlurMode != ReadMenuBlurMode.None &&
            menuConfig.readMenuTopBarLiquidGlassButtons &&
            readMenuLiquidGlassAvailable(backdrop)
}

private fun readMenuTopBarTitleCapsuleEnabled(
    backdrop: Backdrop?,
    menuConfig: ReadMenuConfig,
): Boolean {
    return menuConfig.readMenuTopBarBlurMode != ReadMenuBlurMode.None &&
            menuConfig.readMenuTopBarTitleCapsule &&
            readMenuLiquidGlassAvailable(backdrop)
}

private fun readMenuBottomBarButtonLiquidGlassEnabled(
    backdrop: Backdrop?,
    menuConfig: ReadMenuConfig,
): Boolean {
    return menuConfig.readMenuBottomBarLiquidGlassButtons &&
            readMenuLiquidGlassAvailable(backdrop)
}

private fun readMenuTopBarHazeEnabled(
    hazeState: HazeState?,
    menuConfig: ReadMenuConfig,
): Boolean {
    return hazeState != null && menuConfig.readMenuTopBarBlurMode == ReadMenuBlurMode.Haze
}

private fun readMenuBottomBarEffectiveBlurMode(
    menuConfig: ReadMenuConfig,
    isFloating: Boolean,
): Int {
    val mode = menuConfig.readMenuBottomBarBlurMode
    return if (!isFloating && mode == ReadMenuBlurMode.LiquidGlass) {
        ReadMenuBlurMode.Haze
    } else {
        mode
    }
}

private fun readMenuBottomBarLiquidGlassEnabled(
    backdrop: Backdrop?,
    menuConfig: ReadMenuConfig,
    isFloating: Boolean,
): Boolean {
    return isFloating &&
            readMenuBottomBarEffectiveBlurMode(
                menuConfig,
                isFloating
            ) == ReadMenuBlurMode.LiquidGlass &&
            readMenuLiquidGlassAvailable(backdrop)
}

private fun readMenuBottomBarHazeEnabled(
    hazeState: HazeState?,
    menuConfig: ReadMenuConfig,
    isFloating: Boolean,
): Boolean {
    return hazeState != null &&
            readMenuBottomBarEffectiveBlurMode(menuConfig, isFloating) == ReadMenuBlurMode.Haze
}

@Composable
private fun Modifier.readMenuLiquidGlass(
    backdrop: Backdrop?,
    colors: ReadMenuColors,
    shape: Shape,
    useTopBarStyle: Boolean,
    useLens: Boolean,
    blurRadius: Dp? = null,
    interactive: Boolean = false,
    menuConfig: ReadMenuConfig,
): Modifier {
    if (!readMenuLiquidGlassAvailable(backdrop)) return this
    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = if (interactive) {
        remember(animationScope) { InteractiveHighlight(animationScope = animationScope) }
    } else {
        null
    }
    val resolvedBlurRadius = blurRadius ?: menuConfig.readMenuBlurRadius.dp
    val blurAlpha = menuConfig.readMenuBlurAlpha
    val containerColor = colors.background.copy(
        alpha = (blurAlpha.coerceIn(0, 100) / 100f).coerceAtMost(0.6f)
    )
    val topBarSurfaceBrush = readMenuTopBarSurfaceBrush(
        colors = colors,
        alpha = containerColor.alpha,
    )

    return drawBackdrop(
        backdrop = backdrop!!,
        shape = { shape },
        effects = {
            vibrancy()
            blur(resolvedBlurRadius.coerceAtLeast(0.dp).toPx())
            if (useLens) {
                val lensRadius = menuConfig.readMenuLensRadius
                lens(lensRadius.dp.toPx(), lensRadius.dp.toPx())
            }
        },
        highlight = {
            Highlight.Default
        },
        shadow = null,
        layerBlock = if (interactiveHighlight != null) {
            {
                val width = size.width
                val height = size.height
                if (width > 0f && height > 0f) {
                    val progress = interactiveHighlight.pressProgress
                    val scale = 1f + 4.dp.toPx() / height * progress
                    val maxOffset = size.minDimension
                    val initialDerivative = 0.05f
                    val offset = interactiveHighlight.offset
                    translationX = maxOffset * tanh(initialDerivative * offset.x / maxOffset)
                    translationY = maxOffset * tanh(initialDerivative * offset.y / maxOffset)

                    val maxDragScale = 4.dp.toPx() / height
                    val offsetAngle = atan2(offset.y, offset.x)
                    scaleX = scale + maxDragScale *
                            abs(cos(offsetAngle) * offset.x / size.maxDimension) *
                            (width / height).coerceAtMost(1f)
                    scaleY = scale + maxDragScale *
                            abs(sin(offsetAngle) * offset.y / size.maxDimension) *
                            (height / width).coerceAtMost(1f)
                }
            }
        } else {
            null
        },
        onDrawSurface = {
            if (useTopBarStyle) {
                drawRect(topBarSurfaceBrush)
            } else {
                drawRect(containerColor)
            }
        },
    )
        .then(interactiveHighlight?.modifier ?: Modifier)
        .then(interactiveHighlight?.gestureModifier ?: Modifier)
}

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
private fun Modifier.readMenuBottomBarHazeEffect(
    state: HazeState,
    colors: ReadMenuColors,
    shape: Shape,
    menuConfig: ReadMenuConfig,
    progressive: Boolean,
): Modifier {
    val surfaceAlpha = menuConfig.readMenuBlurAlpha.coerceIn(0, 100) / 100f
    val backgroundModifier = if (progressive) {
        Modifier.background(
            readMenuBottomBarSurfaceBrush(
                colors = colors,
                alpha = surfaceAlpha,
            )
        )
    } else {
        Modifier
    }
    return clip(shape)
        .then(backgroundModifier)
        .readMenuHazeEffect(
            state = state,
            colors = colors,
            menuConfig = menuConfig,
            progressive = progressive,
            progressiveBottomToTop = progressive,
        )
}

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
private fun Modifier.readMenuHazeEffect(
    state: HazeState,
    colors: ReadMenuColors,
    menuConfig: ReadMenuConfig,
    progressive: Boolean = false,
    progressiveBottomToTop: Boolean = false,
): Modifier {
    val surfaceAlpha = menuConfig.readMenuBlurAlpha.coerceIn(0, 100) / 100f
    val blurTintColor = menuConfig.readMenuBlurColor.takeIf { it != 0 }?.let { Color(it) }
    val hazeContainerColor = if (progressive) {
        (blurTintColor ?: Color.Black).copy(alpha = surfaceAlpha)
    } else {
        colors.background.copy(alpha = surfaceAlpha)
    }
    val style = HazeLegado.custom(
        containerColor = hazeContainerColor,
        blurRadius = menuConfig.readMenuBlurRadius,
        blurAlpha = menuConfig.readMenuBlurAlpha,
    )

    return hazeEffect(
        state = state,
        style = style,
    ) {
        this.progressive = if (progressive) {
            HazeProgressive.verticalGradient(
                startIntensity = if (progressiveBottomToTop) 0f else 1f,
                endIntensity = if (progressiveBottomToTop) 1f else 0f,
            )
        } else {
            null
        }
    }
}

@Composable
private fun readMenuTopBarSurfaceBrush(
    colors: ReadMenuColors,
    alpha: Float,
): Brush {
    val topColor = colors.background.copy(
        alpha = alpha.coerceIn(0f, 1f),
    )
    val bottomColor = colors.background.copy(
        alpha = (alpha * 0.72f).coerceIn(0f, 1f),
    )
    return Brush.verticalGradient(
        colors = listOf(topColor, bottomColor),
    )
}

@Composable
private fun readMenuBottomBarSurfaceBrush(
    colors: ReadMenuColors,
    alpha: Float,
): Brush {
    val strongColor = colors.background.copy(
        alpha = alpha.coerceIn(0f, 1f),
    )
    val weakColor = colors.background.copy(
        alpha = (alpha * 0.72f).coerceIn(0f, 1f),
    )
    return Brush.verticalGradient(
        colors = listOf(weakColor, strongColor),
    )
}

@Composable
private fun readMenuColors(): ReadMenuColors {
    val themeBackground = LegadoTheme.colorScheme.surfaceContainerHigh
    val themeContent = LegadoTheme.colorScheme.onSurface
    return when (ReadConfig.readBarStyle) {
        1 -> ReadMenuColors(
            background = themeBackground,
            content = themeContent,
        )

        2 -> ReadMenuColors(
            background = LegadoTheme.colorScheme.surfaceContainerHigh,
            content = LegadoTheme.colorScheme.primary,
        )

        else -> ReadMenuColors(themeBackground, themeContent)
    }
}

// ========== Brightness Bar ==========

@Composable
private fun BrightnessBar(
    brightness: Int,
    onBrightnessChange: (Int) -> Unit,
    brightnessAuto: Boolean,
    onToggleAuto: () -> Unit,
    onTogglePosition: () -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    colors: ReadMenuColors,
    menuConfig: ReadMenuConfig,
    backdrop: Backdrop? = null,
    buttonGlassEnabled: Boolean = false,
    glassThumbEnabled: Boolean = false,
) {
    val activity = LocalActivity.current
    var sliderValue by remember(vertical, buttonGlassEnabled) {
        mutableFloatStateOf(brightness.toFloat())
    }
    var sliderDragging by remember(vertical, buttonGlassEnabled) {
        mutableStateOf(false)
    }

    LaunchedEffect(brightness, brightnessAuto) {
        if (brightnessAuto) {
            sliderDragging = false
            sliderValue = brightness.toFloat()
        } else if (!sliderDragging) {
            sliderValue = brightness.toFloat()
        }
    }

    fun applyWindowBrightness(level: Int) {
        activity?.let { act ->
            val lp = act.window.attributes
            val targetBrightness = level / 100f
            if (lp.screenBrightness != targetBrightness) {
                lp.screenBrightness = targetBrightness
                act.window.attributes = lp
            }
        }
    }

    fun updateSliderValue(value: Float) {
        if (brightnessAuto) return
        sliderDragging = true
        sliderValue = value.coerceIn(0f, 100f)
        val target = value.roundToInt().coerceIn(0, 100)

        //直接先改亮度，如果在这里onBrightnessChange，会ANR
        applyWindowBrightness(target)
    }

    fun commitSliderValue(value: Float) {
        val target = value.roundToInt().coerceIn(0, 100)
        sliderDragging = false
        sliderValue = target.toFloat()
        if (brightnessAuto) return
        onBrightnessChange(target)
    }

    fun toggleAuto() {
        sliderDragging = false
        sliderValue = brightness.toFloat()
        onToggleAuto()
    }

    if (vertical) {
        Column(
            modifier = modifier
                .width(if (buttonGlassEnabled) 64.dp else 56.dp)
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ReadMenuGlassIconButton(
                onClick = ::toggleAuto,
                icon = Icons.Filled.BrightnessAuto,
                colors = colors,
                backdrop = backdrop,
                menuConfig = menuConfig,
                glassEnabled = buttonGlassEnabled,
                selected = brightnessAuto,
                contentDescription = stringResource(R.string.brightness_follow_system),
            )
            AppVerticalSlider(
                value = sliderValue.coerceIn(0f, 100f),
                onValueChange = { value ->
                    if (brightnessAuto) return@AppVerticalSlider
                    updateSliderValue(value)
                },
                onValueChangeFinished = {
                    commitSliderValue(sliderValue)
                },
                valueRange = 0f..100f,
                enabled = !brightnessAuto,
                height = 168.dp,
            )
            ReadMenuGlassIconButton(
                onClick = onTogglePosition,
                icon = Icons.Filled.SwapHoriz,
                colors = colors,
                backdrop = backdrop,
                menuConfig = menuConfig,
                glassEnabled = buttonGlassEnabled,
                contentDescription = stringResource(R.string.brightness_bar_position),
            )
        }
    } else {
        val buttonSize = if (buttonGlassEnabled) 48.dp else 40.dp
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReadMenuGlassIconButton(
                onClick = ::toggleAuto,
                icon = Icons.Filled.BrightnessAuto,
                colors = colors,
                backdrop = backdrop,
                menuConfig = menuConfig,
                glassEnabled = buttonGlassEnabled,
                selected = brightnessAuto,
                contentDescription = stringResource(R.string.brightness_follow_system),
            )
            ReadMenuSlider(
                value = sliderValue.coerceIn(0f, 100f),
                onValueChange = { value ->
                    if (brightnessAuto) return@ReadMenuSlider
                    updateSliderValue(value)
                },
                onValueChangeFinished = {
                    commitSliderValue(sliderValue)
                },
                onValueCommit = ::commitSliderValue,
                onDragCancel = {
                    sliderDragging = false
                    sliderValue = brightness.toFloat()
                    if (!brightnessAuto) applyWindowBrightness(brightness)
                },
                valueRange = 0f..100f,
                enabled = !brightnessAuto,
                backdrop = backdrop,
                glassThumbEnabled = glassThumbEnabled,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            )
            Spacer(Modifier.width(buttonSize))
        }
    }
}

