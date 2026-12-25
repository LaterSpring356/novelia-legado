package io.novelia.app.ui.widget.components.alert

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogActionStyle
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.CouiDialogPlacement
import com.itos.coui.dialog.Dialog as CouiDialog
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.theme.CouiTheme
import io.novelia.app.R
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.LegadoTheme.composeEngine
import io.novelia.app.ui.theme.LocalAppUiConfiguration
import io.novelia.app.ui.theme.LocalHasMiuixPopupHost
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.theme.LocalMiuixBarBackdrop
import io.novelia.app.ui.theme.ProvideAppDensity
import io.novelia.app.ui.theme.rememberPopupThemeOverride
import io.novelia.app.ui.theme.ProvidePopupThemeOverride
import io.novelia.app.ui.theme.rememberMochiOverlayBackdrop
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import io.novelia.app.ui.widget.components.mochi.MochiOverlayAccessibility
import io.novelia.app.ui.widget.components.mochi.mochiOverlayContentModifier
import io.novelia.app.ui.widget.components.LocalAppGlassOverlay
import io.novelia.app.ui.widget.components.button.PrimaryButton
import io.novelia.app.ui.widget.components.button.SecondaryButton
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * 通用弹窗容器，按当前 [composeEngine] 分发至对应主题/引擎实现。
 *
 * 跨引擎契约说明：
 * - [contentMaxHeight]：设置自定义内容区的最大高度。`Material` / `Oxygen` 作用于 `text + content`
 *   整体滚动区；其余引擎仅作用于自定义 [content] 槽位。
 * - [fixedContentHeight]：仅在 [contentMaxHeight] 非 `null` 时生效；启用后使用精确高度并交由内部
 *   自滚动列表承载滚动。
 * - [actionTopPadding]：自绘操作按钮行顶部间距，作用于 `Miuix`、`Mochi`。
 * - [dismissible]：为 `false` 时禁止遮罩或返回键关闭，并隐藏 `Mochi` 的关闭语义与 Escape 动作。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppAlertDialog(
    modifier: Modifier = Modifier,
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    text: String? = null,
    content: (@Composable () -> Unit)? = null,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    /** 确定按钮是否可点：表单类弹窗里输入还不合法时置 false，而不是点了才弹一句提示。 */
    confirmEnabled: Boolean = true,
    dismissText: String? = null,
    onDismiss: (() -> Unit)? = null,
    contentMaxHeight: Dp? = null,
    fixedContentHeight: Boolean = false,
    actionTopPadding: Dp? = null,
    /** 为 false 时禁止点遮罩或按返回键关闭（用于进行中的备份/恢复等不可中断进度弹窗）。 */
    dismissible: Boolean = true,
) {
    val safeOnDismissRequest: () -> Unit = {
        if (dismissible) onDismissRequest()
    }
    val resolvedConfirmText = confirmText ?: stringResource(R.string.dialog_confirm)
    val resolvedDismissText = dismissText ?: stringResource(R.string.dialog_cancel)
    when (composeEngine) {
        ComposeEngine.Oxygen -> {
            io.oxygenx.material3.ProvideMaterial3Content {
                if (show) {
                    io.oxygenx.ui.basic.AlertDialog(
                        onDismissRequest = safeOnDismissRequest,
                        modifier = modifier,
                        properties = DialogProperties(
                            dismissOnBackPress = dismissible,
                            dismissOnClickOutside = dismissible,
                            usePlatformDefaultWidth = false,
                        ),
                        title = title?.let { value -> { io.novelia.app.ui.widget.components.text.AppText(value) } },
                        text = if (text != null || content != null) {
                            {
                                ProvideAppDensity {
                                    Column(
                                        modifier = dialogContentModifier(
                                            contentMaxHeight = contentMaxHeight,
                                            fixedContentHeight = fixedContentHeight,
                                        )
                                    ) {
                                        text?.let { value -> SelectionContainer { io.novelia.app.ui.widget.components.text.AppText(value) } }
                                        content?.invoke()
                                    }
                                }
                            }
                        } else null,
                        confirmButton = {
                            onConfirm?.let { action ->
                                io.oxygenx.ui.basic.TextButton(action, enabled = confirmEnabled) {
                                    io.novelia.app.ui.widget.components.text.AppText(resolvedConfirmText)
                                }
                            }
                        },
                        dismissButton = onDismiss?.let { action ->
                            { io.oxygenx.ui.basic.TextButton(action) { io.novelia.app.ui.widget.components.text.AppText(resolvedDismissText) } }
                        },
                    )
                }
            }
        }
        ComposeEngine.Miuix -> {
            val themeOverride = rememberPopupThemeOverride()
            val themeSettings = LocalAppUiConfiguration.current.theme
            // 开关打开后只走玻璃；没有玻璃采样设施的独立窗口才退回窗口弹窗。
            val useGlassContainer = themeSettings.useHyperOs4Components &&
                ThemeResolver.isBlurSupported() &&
                LocalAppGlassOverlay.current != null
            val backdrop = LocalMiuixBarBackdrop.current
            val glassOverlay = LocalAppGlassOverlay.current
            val rawDialogBody: @Composable () -> Unit = {
                // WindowDialog has no popup host; its content must not inherit the Scaffold's
                // host signal. A glass dialog shares the root host with its dropdowns.
                CompositionLocalProvider(
                    LocalHasMiuixPopupHost provides useGlassContainer,
                    LocalAppGlassOverlay provides glassOverlay.takeIf { useGlassContainer },
                    LocalMiuixBarBackdrop provides backdrop.takeIf { useGlassContainer },
                ) {
                    ProvideAppDensity {
                        if (content != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                                    .then(
                                        dialogContentModifier(
                                            contentMaxHeight = contentMaxHeight,
                                            fixedContentHeight = fixedContentHeight,
                                        )
                                    )
                            ) {
                                content()
                            }
                        }

                        if (onDismiss != null || onConfirm != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = actionTopPadding ?: 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (onDismiss != null) {
                                    if (useGlassContainer) {
                                        GlassDialogButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                                            MiuixText(resolvedDismissText, style = MiuixTheme.textStyles.button)
                                        }
                                    } else {
                                        SecondaryButton(
                                            text = resolvedDismissText,
                                            modifier = Modifier.weight(1f),
                                            onClick = onDismiss,
                                        )
                                    }
                                }

                                if (onConfirm != null) {
                                    if (useGlassContainer) {
                                        GlassDialogButton(
                                            onClick = onConfirm,
                                            modifier = Modifier.weight(1f),
                                            enabled = confirmEnabled,
                                            role = GlassDialogButtonRole.Primary,
                                        ) {
                                            MiuixText(resolvedConfirmText, style = MiuixTheme.textStyles.button)
                                        }
                                    } else {
                                        PrimaryButton(
                                            text = resolvedConfirmText,
                                            modifier = Modifier.weight(1f),
                                            enabled = confirmEnabled,
                                            onClick = onConfirm,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // 玻璃 dialog 在 root popup host 的独立 composition 中执行，重放宿主侧页面色板。
            val dialogBody: @Composable () -> Unit = {
                ProvidePopupThemeOverride(themeOverride) {
                    rawDialogBody()
                }
            }
            if (useGlassContainer) {
                GlassDialog(
                    onDismissRequest = safeOnDismissRequest,
                    show = show,
                    backdrop = backdrop,
                    modifier = modifier,
                    title = title,
                    summary = text,
                    content = dialogBody,
                )
            } else {
                WindowDialog(
                    show = show,
                    modifier = modifier,
                    title = title,
                    summary = text,
                    onDismissRequest = if (dismissible) onDismissRequest else null,
                    content = dialogBody,
                )
            }
        }
        ComposeEngine.Mochi -> {
            MochiOverlayAccessibility(show)
            val backdrop = rememberMochiOverlayBackdrop(show)
            CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                MochiDialog(
                    visible = show,
                    onDismissRequest = safeOnDismissRequest,
                    title = title.orEmpty(),
                    modifier = modifier,
                    dismissOnOutsideTap = dismissible,
                    dismissOnBack = dismissible,
                    // Native actions auto-dismiss. Forms keep ownership of their asynchronous
                    // confirmation and validation, so render the app buttons in the content slot.
                    actions = persistentListOf(),
                ) {
                    ProvideAppDensity {
                        val useScopedContentHeight = content != null && contentMaxHeight != null
                        Column(
                            modifier = mochiOverlayContentModifier(
                                onDismiss = safeOnDismissRequest,
                                title = title,
                                dismissible = dismissible,
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                if (text != null) SelectionContainer {
                                    Text(text, Modifier.padding(bottom = if (content != null) 16.dp else 0.dp))
                                }
                                if (content != null) {
                                    if (useScopedContentHeight) {
                                        // 定高/限高只作用在内容区容器，并将正文与操作行拆分，避免长 text 或
                                        // fillMaxHeight 内容把底部操作按钮挤出弹窗可视区域。
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(
                                                    dialogContentModifier(
                                                        contentMaxHeight = contentMaxHeight,
                                                        fixedContentHeight = fixedContentHeight,
                                                    )
                                                )
                                        ) {
                                            content()
                                        }
                                    } else {
                                        content()
                                    }
                                }
                            }
                            if (onDismiss != null || onConfirm != null) {
                                Row(
                                    Modifier.fillMaxWidth().padding(top = actionTopPadding ?: 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (onDismiss != null) SecondaryButton(
                                        text = resolvedDismissText, modifier = Modifier.weight(1f), onClick = onDismiss,
                                    )
                                    if (onConfirm != null) PrimaryButton(
                                        text = resolvedConfirmText, modifier = Modifier.weight(1f),
                                        enabled = confirmEnabled, onClick = onConfirm,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        ComposeEngine.Coui -> {
            val windowBackdrop = rememberCouiWindowBackdrop()
            // COUI 弹窗只有材质形态；AppTheme 在 COUI 引擎下必定提供页面背景源。
            val useMaterial = windowBackdrop != null && CouiDialogDefaults.isMaterialSupported()
            val dark = CouiTheme.isDark
            CouiDialog(
                modifier = modifier,
                onDismissRequest = safeOnDismissRequest,
                title = title,
                message = text,
                dark = dark,
                confirmAction = onConfirm?.let {
                    CouiDialogAction(
                        text = resolvedConfirmText,
                        onClick = it,
                        enabled = confirmEnabled,
                        style = CouiDialogActionStyle.Primary,
                        colors = CouiDialogDefaults.primaryActionColors(CouiTheme.colorScheme.accent),
                    )
                },
                dismissAction = onDismiss?.let {
                    CouiDialogAction(text = resolvedDismissText, onClick = it)
                },
                placement = CouiDialogPlacement.Bottom,
                material = if (useMaterial) CouiDialogDefaults.material(dark) else null,
                backdrop = windowBackdrop.takeIf { useMaterial },
                properties = DialogProperties(
                    dismissOnBackPress = dismissible,
                    dismissOnClickOutside = dismissible,
                    usePlatformDefaultWidth = false,
                    windowTitle = title.orEmpty(),
                ),
                visible = show,
            ) {
                if (content != null) {
                    ProvideAppDensity {
                        // CouiDialog 外层自带 verticalScroll（无高度上限时传入无限高度约束）：
                        // - contentMaxHeight == null 时跳过内层 verticalScroll，避免嵌套无限约束崩溃；
                        // - contentMaxHeight != null 且非固定高度时，heightIn 提供有限视口；
                        // - fixedContentHeight == true 时使用精确高度，交由内部 LazyColumn 自滚动。
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = CouiDialogDefaults.contentPadding,
                                    end = CouiDialogDefaults.contentPadding,
                                    top = if (title.isNullOrEmpty() && text.isNullOrEmpty()) {
                                        CouiDialogDefaults.contentPadding
                                    } else {
                                        16.dp
                                    },
                                    bottom = if (onConfirm == null && onDismiss == null) {
                                        CouiDialogDefaults.messageBottom
                                    } else {
                                        0.dp
                                    },
                                )
                                .then(
                                    dialogContentModifier(
                                        contentMaxHeight = contentMaxHeight,
                                        fixedContentHeight = fixedContentHeight,
                                        enableScrollWhenUnfixed = contentMaxHeight != null,
                                    )
                                ),
                        ) {
                            content()
                        }
                    }
                }
            }
        }
        ComposeEngine.Material -> {
            if (show) {
                AlertDialog(
                    onDismissRequest = safeOnDismissRequest,
                    properties = DialogProperties(
                        dismissOnBackPress = dismissible,
                        dismissOnClickOutside = dismissible,
                    ),
                    modifier = modifier,
                    containerColor = LegadoTheme.colorScheme.surfaceContainer,
                    iconContentColor = LegadoTheme.colorScheme.primary,
                    titleContentColor = LegadoTheme.colorScheme.onSurface,
                    textContentColor = LegadoTheme.colorScheme.onSurfaceVariant,
                    tonalElevation = AlertDialogDefaults.TonalElevation,
                    title = title?.let { { ProvideAppDensity { Text(text = it) } } },
                    text = {
                        ProvideAppDensity {
                            Column(
                                modifier = dialogContentModifier(
                                    contentMaxHeight = contentMaxHeight,
                                    fixedContentHeight = fixedContentHeight,
                                )
                            ) {
                                if (text != null) {
                                    SelectionContainer {
                                        Text(
                                            text = text,
                                            modifier = Modifier.padding(bottom = if (content != null) 16.dp else 0.dp)
                                        )
                                    }
                                }
                                if (content != null) {
                                    content()
                                }
                            }
                        }
                    },
                    confirmButton = {
                        if (onConfirm != null) {
                            ProvideAppDensity {
                                PrimaryButton(
                                    onClick = onConfirm,
                                    enabled = confirmEnabled,
                                    text = resolvedConfirmText
                                )
                            }
                        }
                    },
                    dismissButton = {
                        if (onDismiss != null) {
                            ProvideAppDensity {
                                SecondaryButton(
                                    onClick = {
                                        onDismiss()
                                    },
                                    text = resolvedDismissText
                                )
                            }
                        }
                    }
                )
            }
        }
    }
}

/**
 * 专为 nullable 数据设计的 AppAlertDialog 重载。
 * 当 [data] 不为 null 时显示弹窗；当 [data] 变为 null 时，自动缓存最后一次数据并播放退出动画。
 */
@Composable
fun <T> AppAlertDialog(
    data: T?,
    onDismissRequest: () -> Unit,
    title: String? = null,
    text: String? = null,
    textProvider: @Composable (T.() -> String)? = null,
    confirmText: String? = null,
    onConfirm: ((T) -> Unit)? = null,
    confirmEnabled: Boolean = true,
    dismissText: String? = null,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    contentMaxHeight: Dp? = null,
    fixedContentHeight: Boolean = false,
    actionTopPadding: Dp? = null,
    dismissible: Boolean = true,
    content: (@Composable (T) -> Unit)? = null
) {
    var cachedData by remember { mutableStateOf(data) }
    val resolvedConfirmText = confirmText ?: stringResource(R.string.dialog_confirm)
    val resolvedDismissText = dismissText ?: stringResource(R.string.dialog_cancel)

    if (data != null) {
        cachedData = data
    }

    val currentData = cachedData
    if (currentData != null) {
        val currentText = text ?: textProvider?.invoke(currentData)
        var lastValidText by remember { mutableStateOf(currentText) }
        
        if (currentText != null) {
            lastValidText = currentText
        }

        AppAlertDialog(
            show = data != null,
            onDismissRequest = onDismissRequest,
            title = title,
            text = currentText ?: lastValidText,
            modifier = modifier,
            confirmText = resolvedConfirmText,
            onConfirm = onConfirm?.let { { it(currentData) } },
            confirmEnabled = confirmEnabled,
            dismissText = resolvedDismissText,
            onDismiss = onDismiss,
            contentMaxHeight = contentMaxHeight,
            fixedContentHeight = fixedContentHeight,
            actionTopPadding = actionTopPadding,
            dismissible = dismissible,
            content = content?.let { { it(currentData) } }
        )
    }
}

@Composable
private fun dialogContentModifier(
    contentMaxHeight: Dp?,
    fixedContentHeight: Boolean,
    enableScrollWhenUnfixed: Boolean = true,
): Modifier {
    val effectiveFixedHeight = contentMaxHeight != null && fixedContentHeight
    val heightModifier = when {
        contentMaxHeight == null -> Modifier
        effectiveFixedHeight -> Modifier.height(contentMaxHeight)
        else -> Modifier.heightIn(max = contentMaxHeight)
    }
    return heightModifier.then(
        if (!enableScrollWhenUnfixed || effectiveFixedHeight) {
            Modifier
        } else {
            Modifier.verticalScroll(rememberScrollState())
        }
    )
}
