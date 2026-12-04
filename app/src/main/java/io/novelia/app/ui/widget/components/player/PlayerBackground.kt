package io.novelia.app.ui.widget.components.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.constant.ReadAloudBgMode
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.effect.BgEffectBackground
import io.novelia.app.ui.widget.components.image.cover.CoverBlurBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/**
 * 播放器通用背景：纯色 / 封面模糊 / 流动光 / 透明 四种模式。
 *
 * 上游 3bee4050d 移植。FlowingLight 差异：上游经 BgEffectConfig.customPreset
 * 注入封面衍生配色，本分支 effect 包无该通道（BG 组件被其它界面共用，不改），
 * 降级为 fork 默认光效预设叠在封面模糊底衬上。
 */
@Composable
fun PlayerBackground(
    name: String?,
    author: String?,
    path: String?,
    sourceOrigin: String?,
    bgMode: Int,
    modifier: Modifier = Modifier,
) {
    when (bgMode) {
        ReadAloudBgMode.Blur -> {
            CoverBlurBackdrop(
                name, author, path, sourceOrigin,
                modifier = modifier,
            )
        }

        ReadAloudBgMode.FlowingLight -> {
            val shaderSupported = isRuntimeShaderSupported()
            if (shaderSupported) {
                Box(modifier.fillMaxSize()) {
                    CoverBlurBackdrop(
                        name, author, path, sourceOrigin,
                        blurRadius = 64.dp,
                    )
                    BgEffectBackground(
                        dynamicBackground = true,
                        isOs3Effect = true,
                        isFullSize = true,
                        modifier = Modifier.fillMaxSize(),
                        alpha = { 0.5f },
                    ) {
                        Box(Modifier.fillMaxSize())
                    }
                }
            } else {
                CoverBlurBackdrop(
                    name, author, path, sourceOrigin,
                    modifier = modifier,
                )
            }
        }

        ReadAloudBgMode.Transparent -> {
            Box(modifier = modifier.fillMaxSize())
        }

        else -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(LegadoTheme.colorScheme.surface),
            )
        }
    }
}

@Composable
fun playerBgModeLabel(mode: Int): String = when (mode) {
    ReadAloudBgMode.Solid -> stringResource(R.string.read_aloud_bg_solid)
    ReadAloudBgMode.Blur -> stringResource(R.string.read_aloud_bg_blur)
    ReadAloudBgMode.FlowingLight -> stringResource(R.string.read_aloud_bg_flowing_light)
    ReadAloudBgMode.Transparent -> stringResource(R.string.read_aloud_bg_transparent)
    else -> stringResource(R.string.read_aloud_bg_blur)
}
