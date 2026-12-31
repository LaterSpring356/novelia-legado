package io.novelia.app.ui.widget.components

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.LocalHazeState
import io.novelia.app.ui.theme.LocalHasMiuixPopupHost
import io.novelia.app.ui.theme.LocalMiuixBarBackdrop
import io.novelia.app.ui.theme.LocalTopBarBackdrop
import io.novelia.app.ui.theme.LocalMochiBackdropRegistry
import io.novelia.app.ui.theme.LocalMochiScrollBlurProgress
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LocalAppUiConfiguration
import io.novelia.app.ui.theme.responsiveHazeSource
import io.novelia.app.ui.widget.components.coui.AppCouiTopBarHost
import io.novelia.app.ui.widget.components.coui.LocalAppCouiTopBarHost
import io.novelia.app.ui.widget.components.coui.LocalCouiPageBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop as miuixLayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop as rememberMiuixLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.FabPosition as MiuixFabPosition
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme

internal val LocalAppContentDrawsBehindBars = compositionLocalOf { false }
internal val LocalTopBarInMotion = compositionLocalOf { false }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable (HazeState) -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    contentColor: Color = if (LegadoTheme.composeEngine == ComposeEngine.Oxygen) {
        io.oxygenx.theme.OxygenTheme.colorScheme.onSurface
    } else {
        contentColorFor(MiuixTheme.colorScheme.surface)
    },
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    alwaysDrawBehindBars: Boolean = false,
    disableHazeSource: Boolean = false,
    disableContentSampling: Boolean = false,
    /**
     * 页面级浮层（多选操作栏等），绘制在正文采样源之外。
     *
     * COUI 玻璃材质会把采样源图层画进自己的 patch；浮层若位于采样源子树内，源图层会成为
     * 自己的子节点，Hwui 在 prepareTree 阶段可能递归到 RenderThread 栈溢出。
     */
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val isDark = LegadoTheme.isDark
    val configuration = LocalAppUiConfiguration.current
    val hasImageBg = ThemeConfig.hasImageBg(isDark)
    val hazeState = remember { HazeState() }
    val composeEngine = LegadoTheme.composeEngine
    val nativeSamplingSupported = !disableContentSampling &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val couiBackdropBaseColor = LegadoTheme.colorScheme.background
    // COUI 的顶栏/正文材质是外观的一部分，不再受 enableBlur 控制。
    val couiBackdrop = if (
        composeEngine == ComposeEngine.Coui &&
        ThemeResolver.isCouiSupported() &&
        nativeSamplingSupported
    ) {
        rememberCouiBackdrop {
            drawRect(couiBackdropBaseColor)
            drawContent()
        }
    } else {
        null
    }
    val couiTopBarHost = if (composeEngine == ComposeEngine.Coui) {
        val view = LocalView.current
        remember(couiBackdrop, view) { AppCouiTopBarHost(couiBackdrop, view) }
    } else {
        null
    }
    val density = LocalDensity.current
    val miuixEngine = composeEngine == ComposeEngine.Miuix
    val miuixSurfaceColor = MiuixTheme.colorScheme.surface
    // Miuix 的顶/底栏模糊同样常开，enableBlur 只作用于 Material / Mochi。
    val miuixBarBlur = miuixEngine && nativeSamplingSupported
    val miuixGlassMenus = miuixEngine && configuration.theme.useHyperOs4Components &&
        ThemeResolver.isBlurSupported()
    val miuixBackdrop = if (nativeSamplingSupported && (miuixBarBlur || miuixGlassMenus)) {
        rememberMiuixLayerBackdrop {
            drawRect(miuixSurfaceColor)
            drawContent()
        }
    } else {
        null
    }
    val glassOverlay = if (miuixGlassMenus) remember { AppGlassOverlayState() } else null
    val glassOwner = remember { Any() }
    if (glassOverlay != null) {
        DisposableEffect(glassOverlay, miuixBackdrop) {
            glassOverlay.registerBackdrop(glassOwner, miuixBackdrop)
            onDispose { glassOverlay.unregisterBackdrop(glassOwner) }
        }
    }
    val canSampleContent = !disableHazeSource && !disableContentSampling
    val materialLiquidGlass = composeEngine == ComposeEngine.Material &&
        configuration.theme.topBarButtonStyle == "liquid"
    val mochiTopBarGlass = composeEngine == ComposeEngine.Mochi &&
        configuration.theme.mochiTopBarLiquidGlass
    val mochiScrollBlur = composeEngine == ComposeEngine.Mochi &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        canSampleContent && configuration.theme.mochiScrollEdgeBlurEnabled
    val mochiScrollProgress = if (mochiScrollBlur) {
        remember { mutableStateOf<() -> Float>({ 1f }) }
    } else {
        null
    }
    val mochiBackdrop = if (
        composeEngine == ComposeEngine.Mochi &&
        Build.VERSION.SDK_INT >= 31 &&
        canSampleContent &&
        (mochiTopBarGlass || configuration.appShell.useFloatingBottomBarLiquidGlass)
    ) {
        rememberMochiBackdrop(LegadoTheme.colorScheme.background)
    } else {
        null
    }
    val mochiRegistry = LocalMochiBackdropRegistry.current
    val mochiOwner = remember { Any() }
    if (composeEngine == ComposeEngine.Mochi) {
        DisposableEffect(mochiRegistry, mochiBackdrop) {
            mochiRegistry?.register(mochiOwner, mochiBackdrop)
            onDispose { mochiRegistry?.unregister(mochiOwner) }
        }
    }
    val backdropBaseColor = LegadoTheme.colorScheme.background
    val topBarBackgroundBackdrop = if (materialLiquidGlass && canSampleContent) {
        rememberLayerBackdrop {
            drawRect(backdropBaseColor)
            drawContent()
        }
    } else {
        null
    }
    val topBarContentBackdrop = if (materialLiquidGlass && canSampleContent) {
        rememberLayerBackdrop()
    } else {
        null
    }
    val topBarBackdrop = if (topBarBackgroundBackdrop != null && topBarContentBackdrop != null) {
        rememberCombinedBackdrop(topBarBackgroundBackdrop, topBarContentBackdrop)
    } else {
        topBarBackgroundBackdrop
    }
    val contentDrawsBehindBars =
        alwaysDrawBehindBars || ThemeConfig.enableBlur ||
            ThemeConfig.enableProgressiveBlur || mochiBackdrop != null || mochiScrollBlur ||
            couiBackdrop != null || miuixBackdrop != null || topBarBackdrop != null

    val containerColor = if (hasImageBg) {
        Color.Transparent
    } else {
        LegadoTheme.colorScheme.background
    }

    val miuixContainerColor = if (hasImageBg) {
        Color.Transparent
    } else {
        MiuixTheme.colorScheme.surface
    }

    CompositionLocalProvider(
        LocalAppContentDrawsBehindBars provides contentDrawsBehindBars,
        LocalHazeState provides if (ThemeConfig.enableBlur) hazeState else null,
        LocalTopBarBackdrop provides topBarBackdrop,
        LocalMiuixBarBackdrop provides miuixBackdrop,
        LocalHasMiuixPopupHost provides (composeEngine == ComposeEngine.Miuix),
        LocalAppGlassOverlay provides glassOverlay,
        LocalMochiBackdrop provides mochiBackdrop,
        LocalMochiScrollBlurProgress provides mochiScrollProgress,
    ) {
        when {
            ThemeResolver.isMiuixEngine(composeEngine) -> {
                val miuixFabPosition = when (floatingActionButtonPosition) {
                    FabPosition.End -> MiuixFabPosition.End
                    FabPosition.Center -> MiuixFabPosition.Center
                    else -> MiuixFabPosition.End
                }
                Box(modifier = modifier.fillMaxSize()) {
                    if (miuixBackdrop == null) {
                        BackgroundImageContent(isDark = isDark, hazeState = hazeState)
                    }
                    MiuixScaffold(
                        modifier = Modifier.fillMaxSize(),
                        topBar = {
                            topBar(hazeState)
                        },
                        bottomBar = bottomBar,
                        snackbarHost = snackbarHost,
                        floatingActionButton = floatingActionButton,
                        floatingActionButtonPosition = miuixFabPosition,
                        containerColor = miuixContainerColor,
                        contentWindowInsets = contentWindowInsets
                    ) { paddingValues ->
                        val scaffoldPadding = if (ThemeConfig.useFloatingBottomBar) {
                            PaddingValues(top = paddingValues.calculateTopPadding())
                        } else {
                            paddingValues
                        }
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (miuixBackdrop != null) {
                                            Modifier.miuixLayerBackdrop(miuixBackdrop)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .then(
                                        if (canSampleContent) Modifier.responsiveHazeSource(hazeState)
                                        else Modifier
                                    )
                                    .then(
                                        if (contentDrawsBehindBars) Modifier
                                        else Modifier.padding(scaffoldPadding)
                                    )
                            ) {
                                if (miuixBackdrop != null) {
                                    BackgroundImageContent(isDark = isDark, hazeState = hazeState)
                                }
                                content(
                                    if (contentDrawsBehindBars) scaffoldPadding
                                    else PaddingValues(0.dp)
                                )
                            }
                            CompositionLocalProvider(LocalCouiPageBackdrop provides couiBackdrop) {
                                overlay()
                            }
                        }
                    }
                    if (glassOverlay != null) {
                        AppGlassOverlayLayer(glassOverlay)
                    }
                }
            }

            else -> {
                Box(modifier = modifier.fillMaxSize()) {
                    if (mochiBackdrop == null && !mochiScrollBlur && couiBackdrop == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (topBarBackgroundBackdrop != null) {
                                        Modifier.layerBackdrop(topBarBackgroundBackdrop)
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            BackgroundImageContent(isDark = isDark, hazeState = hazeState)
                        }
                    }
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        topBar = {
                            when (composeEngine) {
                                ComposeEngine.Coui -> {
                                    CompositionLocalProvider(
                                        LocalAppCouiTopBarHost provides couiTopBarHost
                                    ) {
                                        topBar(hazeState)
                                    }
                                }
                                ComposeEngine.Mochi -> {
                                    val materials = MochiTheme.materials.let {
                                        if (mochiScrollBlur) it else it.copy(scrollEdge = null)
                                    }
                                    val barMaterials = if (mochiTopBarGlass && !LocalTopBarInMotion.current) {
                                        materials.copy(control = MochiGlassDefaults.Regular)
                                    } else {
                                        materials.copy(bar = null, control = null)
                                    }
                                    MochiMaterialsScope(barMaterials) {
                                        topBar(hazeState)
                                    }
                                }
                                else -> topBar(hazeState)
                            }
                        },
                        bottomBar = bottomBar,
                        snackbarHost = snackbarHost,
                        floatingActionButton = {
                            CompositionLocalProvider(LocalCouiPageBackdrop provides couiBackdrop) {
                                floatingActionButton()
                            }
                        },
                        floatingActionButtonPosition = floatingActionButtonPosition,
                        containerColor = containerColor,
                        contentColor = contentColor,
                        contentWindowInsets = contentWindowInsets
                    ) { paddingValues ->
                        val baseScaffoldPadding = if (ThemeConfig.useFloatingBottomBar) {
                            PaddingValues(top = paddingValues.calculateTopPadding())
                        } else {
                            paddingValues
                        }
                        val scaffoldPadding = couiTopBarHost?.scrollBehavior?.state
                            ?.contentPadding(baseScaffoldPadding, density) ?: baseScaffoldPadding
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (couiBackdrop != null) Modifier.couiBackdrop(couiBackdrop) else Modifier)
                                    .mochiBackdropSource(mochiBackdrop)
                                    .then(
                                        if (mochiScrollProgress != null &&
                                            scaffoldPadding.calculateTopPadding() > 0.dp
                                        ) {
                                            Modifier.mochiScrollEdgeBlur(
                                                scaffoldPadding.calculateTopPadding()
                                            ) { mochiScrollProgress.value() }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .then(
                                        if (topBarContentBackdrop != null) {
                                            Modifier.layerBackdrop(topBarContentBackdrop)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .then(
                                        if (canSampleContent) Modifier.responsiveHazeSource(hazeState)
                                        else Modifier
                                    )
                                    .then(
                                        if (contentDrawsBehindBars) Modifier
                                        else Modifier
                                            .padding(scaffoldPadding)
                                            .consumeWindowInsets(scaffoldPadding)
                                    )
                            ) {
                                if (mochiBackdrop != null || mochiScrollBlur || couiBackdrop != null ||
                                    topBarBackgroundBackdrop != null
                                ) {
                                    BackgroundImageContent(isDark = isDark, hazeState = hazeState)
                                }
                                content(
                                    if (contentDrawsBehindBars) scaffoldPadding
                                    else PaddingValues(0.dp)
                                )
                            }
                            CompositionLocalProvider(LocalCouiPageBackdrop provides couiBackdrop) {
                                overlay()
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun BackgroundImageContent(
    isDark: Boolean,
    hazeState: HazeState
) {
    val hasImageBg = ThemeConfig.hasImageBg(isDark)
    val bgImagePath = if (isDark) ThemeConfig.bgImageDark else ThemeConfig.bgImageLight
    val blur = if (isDark) {
        ThemeConfig.bgImageNBlurring
    } else {
        ThemeConfig.bgImageBlurring
    }

    if (hasImageBg && !bgImagePath.isNullOrBlank()) {
        if (ThemeConfig.enableBlur) {
            AsyncImage(
                model = bgImagePath,
                contentDescription = null,
                imageLoader = org.koin.compose.koinInject(),
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState),
                contentScale = ContentScale.Crop
            )
        } else {
            AsyncImage(
                model = bgImagePath,
                contentDescription = null,
                imageLoader = org.koin.compose.koinInject(),
                modifier = Modifier
                    .fillMaxSize()
                    .blur(blur.dp),
                contentScale = ContentScale.Crop
            )
        }
    }
}
