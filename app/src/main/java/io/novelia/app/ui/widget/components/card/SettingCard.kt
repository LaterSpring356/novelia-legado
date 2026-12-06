package io.novelia.app.ui.widget.components.card

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.widget.components.LocalCouiSettingsGroup
import io.novelia.app.ui.widget.components.LocalMochiSettingsGroup
import top.yukonga.miuix.kmp.basic.BasicComponent

// import top.yukonga.miuix.kmp.basic.theme.LocalColors as MiuixLocalColors

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun SettingCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = CardDefaults.shape,
    colors: CardColors? = null,
    elevation: CardElevation = CardDefaults.cardElevation(),
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val composeEngine = LegadoTheme.composeEngine
    val containerAlpha = ThemeConfig.containerOpacity / 100f

    if ((composeEngine == ComposeEngine.Mochi && LocalMochiSettingsGroup.current) ||
        (composeEngine == ComposeEngine.Coui && LocalCouiSettingsGroup.current != null)
    ) {
        Surface(
            modifier = modifier.then(
                onClick?.let { Modifier.clickable(onClick = it) } ?: Modifier
            ),
            color = androidx.compose.ui.graphics.Color.Transparent,
            contentColor = colors?.contentColor ?: LegadoTheme.colorScheme.onSurface,
        ) {
            Column(content = content)
        }
        return
    }

    if (ThemeResolver.isMiuixEngine(composeEngine)) {
        BasicComponent(
            modifier = modifier,
            onClick = onClick,
            content = content
        )
    } else {
        val baseColors = colors ?: CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )

        val finalColors = CardDefaults.cardColors(
            containerColor = baseColors.containerColor.copy(alpha = containerAlpha),
            contentColor = baseColors.contentColor,
            disabledContainerColor = baseColors.disabledContainerColor.copy(alpha = containerAlpha),
            disabledContentColor = baseColors.disabledContentColor
        )

        if (onClick != null) {
            Card(
                onClick = onClick,
                modifier = modifier,
                shape = shape,
                colors = finalColors,
                elevation = elevation,
                border = border,
                content = content
            )
        } else {
            Card(
                modifier = modifier,
                shape = shape,
                colors = finalColors,
                elevation = elevation,
                border = border,
                content = content
            )
        }
    }
}

