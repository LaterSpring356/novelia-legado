package io.novelia.app.ui.widget.components.mochi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.theme.LocalAppUiConfiguration
import io.novelia.app.ui.theme.LocalMochiScrollBlurProgress
import io.novelia.app.ui.widget.components.GlassDefaults
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarScrollBehavior
import io.novelia.app.ui.widget.components.topbar.M3GlassScrollBehavior
import io.novelia.app.ui.widget.components.topbar.TopBarActionsRow
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.mochiBlurReveal
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppMochiTitleBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleContent: (@Composable () -> Unit)? = null,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    scrollBehavior: GlassTopAppBarScrollBehavior? = null,
    expandable: Boolean = false,
) {
    val flexible = expandable && LocalAppUiConfiguration.current.theme.useFlexibleTopAppBar
    val backgroundProgress = {
        if (flexible) scrollBehavior?.collapsedFraction ?: 0f else 1f
    }
    ProvideMochiScrollBlurProgress(backgroundProgress)
    val background = if (LocalMochiScrollBlurProgress.current != null) {
        GlassDefaults.secondaryColorOr { MochiTheme.colorScheme.surface }
    } else {
        GlassTopAppBarDefaults.containerColor()
    }
    val state = (scrollBehavior as? M3GlassScrollBehavior)?.m3Behavior?.state
    val materials = MochiTheme.materials
    var navigationWidth by remember { mutableIntStateOf(0) }
    var actionsWidth by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    MochiMaterialsScope(materials) {
        Column(
            modifier.windowInsetsPadding(
                TopAppBarDefaults.windowInsets.only(WindowInsetsSides.Horizontal)
            )
        ) {
            Box {
                MochiTitleBar(
                    title = "",
                    navigationIcon = {
                        Box(Modifier.onSizeChanged { navigationWidth = it.width }) {
                            navigationIcon()
                        }
                    },
                    actions = {
                        TopBarActionsRow(
                            Modifier.onSizeChanged { actionsWidth = it.width }
                        ) {
                            actions()
                        }
                    },
                    background = background,
                    backgroundProgress = backgroundProgress,
                )
                Column(
                    modifier = Modifier
                        .matchParentSize()
                        .statusBarsPadding()
                        .padding(
                            start = with(density) { navigationWidth.toDp() } + 20.dp,
                            end = with(density) { actionsWidth.toDp() } + 20.dp,
                        )
                        .clearAndSetSemantics {
                            heading()
                            text = AnnotatedString(
                                listOfNotNull(title, subtitle?.takeIf { it.isNotBlank() })
                                    .joinToString("\n")
                            )
                        },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        modifier = Modifier.mochiBlurReveal(
                            { if (flexible) scrollBehavior?.collapsedFraction ?: 0f else 1f },
                            rise = 6.dp,
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (titleContent != null) {
                            CompositionLocalProvider(
                                LocalTextStyle provides MochiTheme.textStyles.navTitle
                            ) {
                                titleContent()
                            }
                        } else {
                            MochiBlurText(
                                title,
                                style = MochiTheme.textStyles.navTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!flexible && !subtitle.isNullOrBlank()) {
                            MochiBlurText(
                                subtitle,
                                style = MochiTheme.textStyles.footnote,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (flexible) {
                Layout(
                    modifier = Modifier.clipToBounds().clearAndSetSemantics {},
                    content = {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            if (titleContent != null) {
                                CompositionLocalProvider(
                                    LocalTextStyle provides MochiTheme.textStyles.largeTitle
                                ) {
                                    titleContent()
                                }
                            } else {
                                MochiBlurText(
                                    title,
                                    style = MochiTheme.textStyles.largeTitle,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!subtitle.isNullOrBlank()) {
                                Text(subtitle, style = MochiTheme.textStyles.footnote)
                            }
                        }
                    },
                ) { measurables, constraints ->
                    val child = measurables.single().measure(constraints.copy(minHeight = 0))
                    state?.heightOffsetLimit = -child.height.toFloat()
                    val visible = (child.height + (state?.heightOffset ?: 0f))
                        .roundToInt()
                        .coerceAtLeast(0)
                    layout(child.width, visible) { child.place(0, visible - child.height) }
                }
            }
        }
    }
}

@Composable
internal fun ProvideMochiScrollBlurProgress(progress: () -> Float) {
    val scrollBlur = LocalMochiScrollBlurProgress.current ?: return
    val currentProgress by rememberUpdatedState(progress)
    DisposableEffect(scrollBlur) {
        val readProgress = { currentProgress() }
        scrollBlur.value = readProgress
        onDispose { if (scrollBlur.value === readProgress) scrollBlur.value = { 1f } }
    }
}
