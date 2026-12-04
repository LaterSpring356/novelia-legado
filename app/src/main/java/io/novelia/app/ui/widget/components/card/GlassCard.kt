package io.novelia.app.ui.widget.components.card

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.ThemeResolver
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.SinkFeedback
import top.yukonga.miuix.kmp.utils.TiltFeedback
import top.yukonga.miuix.kmp.utils.pressable
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import ui.feice.mochi.effect.elastic.mochiPressDeform

@OptIn(ExperimentalMaterialApi::class)
@Composable
private fun BaseCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    cornerRadius: Dp = MiuixCardDefaults.CornerRadius,
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    containerColor: Color? = null,
    contentColor: Color? = null,
    elevation: Dp = 0.dp,
    border: BorderStroke? = null,
    alpha: Float = 1f,
    content: @Composable ColumnScope.() -> Unit
) {
    val resolvedContainerColor = (containerColor ?: LegadoTheme.colorScheme.surfaceContainer)
        .let { it.copy(alpha = it.alpha * alpha) }
    val resolvedCornerRadius = if (
        LegadoTheme.composeEngine == ComposeEngine.Mochi &&
        cornerRadius == MiuixCardDefaults.CornerRadius
    ) {
        22.dp
    } else {
        cornerRadius
    }
    val isTransparent = containerColor == Color.Transparent
    val shape = RoundedCornerShape(resolvedCornerRadius)
    val pressIndication = remember(pressFeedbackType) {
        when (pressFeedbackType) {
            PressFeedbackType.None -> null
            PressFeedbackType.Sink -> SinkFeedback()
            PressFeedbackType.Tilt -> TiltFeedback()
        }
    }
    val pressFeedbackModifier = if (pressIndication != null) {
        Modifier.pressable(
            interactionSource = null,
            indication = pressIndication,
            delay = null,
        )
    } else {
        Modifier
    }
    val mochiPressModifier = if (
        LegadoTheme.composeEngine == ComposeEngine.Mochi &&
        (onClick != null || onLongClick != null)
    ) {
        Modifier.mochiPressDeform(scale = 0.985f, follow = 0.dp)
    } else {
        Modifier
    }

    if (isTransparent) {
        val clickableModifier = if (onClick != null || onLongClick != null) {
            modifier
                .then(mochiPressModifier)
                .then(pressFeedbackModifier)
                .clip(shape)
                .combinedClickable(
                    onClick = { onClick?.invoke() },
                    onLongClick = onLongClick
                )
        } else {
            modifier
                .then(mochiPressModifier)
                .then(pressFeedbackModifier)
                .clip(shape)
        }
        Box(
            modifier = clickableModifier
        ) {
            Column(content = content)
        }
    } else if (LegadoTheme.composeEngine == ComposeEngine.Oxygen) {
        val clickableModifier = if (onClick != null || onLongClick != null) {
            modifier
                .then(pressFeedbackModifier)
                .clip(shape)
                .combinedClickable(
                    onClick = { onClick?.invoke() },
                    onLongClick = onLongClick
                )
        } else {
            modifier.then(pressFeedbackModifier)
        }
        io.oxygenx.material3.ProvideMaterial3Content {
            io.oxygenx.ui.basic.Surface(
                modifier = clickableModifier,
                shape = shape,
                color = resolvedContainerColor,
                contentColor = contentColor ?: LegadoTheme.colorScheme.onSurface,
                border = border,
            ) {
                Column(content = content)
            }
        }
    } else if (ThemeResolver.isMiuixEngine(LegadoTheme.composeEngine)) {
        val colors = MiuixCardDefaults.defaultColors(
            color = resolvedContainerColor,
            contentColor = contentColor ?: LegadoTheme.colorScheme.onSurface
        )
        if (onClick != null) {
            MiuixCard(
                modifier = modifier,
                cornerRadius = resolvedCornerRadius,
                pressFeedbackType = pressFeedbackType,
                showIndication = true,
                onClick = onClick,
                onLongPress = onLongClick,
                content = content,
                colors = colors
            )
        } else {
            MiuixCard(
                modifier = modifier.then(pressFeedbackModifier),
                cornerRadius = resolvedCornerRadius,
                content = content,
                colors = colors
            )
        }
    } else {
        val colors = CardDefaults.cardColors(
            containerColor = resolvedContainerColor,
            contentColor = contentColor ?: LegadoTheme.colorScheme.onSecondaryContainer,
            disabledContainerColor = LegadoTheme.colorScheme.onSecondaryContainer.copy(alpha = alpha * 0.38f),
            disabledContentColor = LegadoTheme.colorScheme.onSecondaryContainer.copy(alpha = alpha * 0.38f)
        )
        val clickableModifier = if (onClick != null || onLongClick != null) {
            modifier
                .then(mochiPressModifier)
                .then(pressFeedbackModifier)
                .clip(RoundedCornerShape(resolvedCornerRadius))
                .combinedClickable(
                    onClick = { onClick?.invoke() },
                    onLongClick = onLongClick
                )
        } else {
            modifier.then(pressFeedbackModifier)
        }
        Surface(
            modifier = clickableModifier,
            shape = RoundedCornerShape(resolvedCornerRadius),
            color = colors.containerColor,
            contentColor = colors.contentColor,
            tonalElevation = 0.dp,
            shadowElevation = elevation,
            border = border
        ) {
            Column(content = content)
        }
    }
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    cornerRadius: Dp = MiuixCardDefaults.CornerRadius,
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    containerColor: Color? = null,
    contentColor: Color? = null,
    elevation: Dp = 0.dp,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    BaseCard(
        modifier = modifier,
        onClick = onClick,
        onLongClick = onLongClick,
        cornerRadius = cornerRadius,
        pressFeedbackType = pressFeedbackType,
        containerColor = containerColor,
        contentColor = contentColor,
        elevation = elevation,
        border = border,
        alpha = ThemeConfig.containerOpacity / 100f,
        content = content
    )
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun NormalCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    cornerRadius: Dp = MiuixCardDefaults.CornerRadius,
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    containerColor: Color? = null,
    contentColor: Color? = null,
    elevation: Dp = 0.dp,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    BaseCard(
        modifier = modifier,
        onClick = onClick,
        onLongClick = onLongClick,
        cornerRadius = cornerRadius,
        pressFeedbackType = pressFeedbackType,
        containerColor = containerColor,
        contentColor = contentColor,
        elevation = elevation,
        border = border,
        alpha = 1f,
        content = content
    )
}

