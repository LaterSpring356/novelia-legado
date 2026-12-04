package io.novelia.app.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.text.AppText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 普通触底导航栏（Activity chrome 层）。
 *
 * 直接用 Row + weight(1f) 自绘而不走 AppNavigationBar 的 M3 ShortNavigationBar 抽象：
 * chrome 位于 SharedTransitionLayout 之外的 AnimatedContent 内，实测该上下文中
 * ShortNavigationBar 的均分测量不生效（每个 item 被量成全宽并顺序溢出屏幕）。
 *
 * 按压反馈对齐 M3 ShortNavigationBarItem：整格 selectable 且 indication = null，
 * 涟漪只出现在选中胶囊上（focus-ring，按压坐标经 [MappedPressInteractionSource]
 * 从格子空间重映射进胶囊空间），胶囊出现/切换走 MotionScheme 动画。
 */
@Composable
internal fun MainNavigationBar(
    destinations: List<MainDestination>,
    selectedIndex: () -> Int,
    showLabel: Boolean,
    alwaysShowLabel: Boolean,
    modifier: Modifier = Modifier,
    onDestinationClick: (Int, MainDestination) -> Unit,
) {
    Surface(
        modifier = modifier,
        color = LegadoTheme.colorScheme.surface,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                // 六项及以上时每格宽度会接近 64dp 胶囊宽度；给两端留出安全边距，
                // 避免最外侧的选中胶囊贴住或越过屏幕边缘。
                .padding(horizontal = 12.dp)
                .height(80.dp),
        ) {
            destinations.forEachIndexed { index, destination ->
                val selected = selectedIndex() == index
                MainNavigationItem(
                    selected = selected,
                    showLabel = showLabel,
                    alwaysShowLabel = alwaysShowLabel,
                    onClick = { onDestinationClick(index, destination) },
                    iconVector = AppIcons.mainDestination(destination, selected),
                    label = stringResource(destination.labelId),
                    contentDescription = "nav_${destination.route}",
                    indicatorColor = LegadoTheme.colorScheme.secondaryContainer,
                    selectedColor = LegadoTheme.colorScheme.onSecondaryContainer,
                    unselectedColor = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val IndicatorPillShape = RoundedCornerShape(16.dp)

@Composable
private fun RowScope.MainNavigationItem(
    selected: Boolean,
    showLabel: Boolean,
    alwaysShowLabel: Boolean,
    onClick: () -> Unit,
    iconVector: ImageVector,
    label: String,
    contentDescription: String,
    indicatorColor: Color,
    selectedColor: Color,
    unselectedColor: Color,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var itemOrigin by remember { mutableStateOf(Offset.Zero) }
    var pillOrigin by remember { mutableStateOf(Offset.Zero) }
    val pillInteractionSource = remember(interactionSource) {
        MappedPressInteractionSource(
            underlyingInteractionSource = interactionSource,
            calculateDelta = { pillOrigin - itemOrigin },
        )
    }

    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val iconTint by animateColorAsState(
        targetValue = if (selected) selectedColor else unselectedColor,
        animationSpec = colorSpec,
        label = "navIconTint",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) selectedColor else unselectedColor,
        animationSpec = colorSpec,
        label = "navLabelColor",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>(),
        label = "navPillAlpha",
    )
    val pillSize by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>(),
        label = "navPillSize",
    )

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .selectable(
                selected = selected,
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
            }
            .onGloballyPositioned { itemOrigin = it.positionInRoot() },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                // 涟漪层固定在满尺寸胶囊边界内，与做宽度展开动画的胶囊分离（对齐 M3 时序）
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 32.dp)
                        .onGloballyPositioned { pillOrigin = it.positionInRoot() }
                        .clip(IndicatorPillShape)
                        .indication(
                            interactionSource = pillInteractionSource,
                            indication = ripple(focusRingShape = IndicatorPillShape),
                        ),
                )
                Box(
                    modifier = Modifier
                        .width(64.dp * pillSize)
                        .height(32.dp)
                        .graphicsLayer { alpha = pillAlpha }
                        .background(color = indicatorColor, shape = IndicatorPillShape),
                )
                AppIcon(
                    iconVector,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp),
                )
            }
            if (showLabel && (alwaysShowLabel || selected)) {
                AppText(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 把格子空间的按压坐标平移进胶囊空间（等价 material3 内部 MappedInteractionSource）。 */
private class MappedPressInteractionSource(
    underlyingInteractionSource: InteractionSource,
    private val calculateDelta: () -> Offset,
) : InteractionSource {

    private val mappedPresses = mutableMapOf<PressInteraction.Press, PressInteraction.Press>()

    override val interactions: Flow<Interaction> =
        underlyingInteractionSource.interactions.map { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    val mappedPress =
                        PressInteraction.Press(interaction.pressPosition - calculateDelta())
                    mappedPresses[interaction] = mappedPress
                    mappedPress
                }
                is PressInteraction.Cancel -> {
                    mappedPresses.remove(interaction.press)?.let { PressInteraction.Cancel(it) }
                        ?: interaction
                }
                is PressInteraction.Release -> {
                    mappedPresses.remove(interaction.press)?.let { PressInteraction.Release(it) }
                        ?: interaction
                }
                else -> interaction
            }
        }
}
