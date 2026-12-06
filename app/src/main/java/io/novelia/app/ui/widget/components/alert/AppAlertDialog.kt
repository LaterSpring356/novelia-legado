package io.novelia.app.ui.widget.components.alert

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
) {
    val resolvedConfirmText = confirmText ?: stringResource(R.string.dialog_confirm)
    val resolvedDismissText = dismissText ?: stringResource(R.string.dialog_cancel)
    when (composeEngine) {
        ComposeEngine.Oxygen -> {
            io.oxygenx.material3.ProvideMaterial3Content {
                if (show) {
                    io.oxygenx.ui.basic.AlertDialog(
                        onDismissRequest = onDismissRequest,
                        modifier = modifier,
                        title = title?.let { value -> { io.novelia.app.ui.widget.components.text.AppText(value) } },
                        text = if (text != null || content != null) {
                            {
                                ProvideAppDensity {
                                    Column(Modifier.verticalScroll(rememberScrollState())) {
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
                                    .verticalScroll(rememberScrollState())
                            ) {
                                content()
                            }
                        }

                        if (onDismiss != null || onConfirm != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 24.dp),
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
                    onDismissRequest = onDismissRequest,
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
                    onDismissRequest = onDismissRequest,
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
                    onDismissRequest = onDismissRequest,
                    title = title.orEmpty(),
                    modifier = modifier,
                    dismissOnOutsideTap = true,
                    // Native actions auto-dismiss. Forms keep ownership of their asynchronous
                    // confirmation and validation, so render the app buttons in the content slot.
                    actions = persistentListOf(),
                ) {
                    ProvideAppDensity {
                        Column(mochiOverlayContentModifier(onDismissRequest, title).verticalScroll(rememberScrollState())) {
                            if (text != null) SelectionContainer {
                                Text(text, Modifier.padding(bottom = if (content != null) 16.dp else 0.dp))
                            }
                            content?.invoke()
                            if (onDismiss != null || onConfirm != null) {
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 20.dp),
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
                onDismissRequest = onDismissRequest,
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
                    usePlatformDefaultWidth = false,
                    windowTitle = title.orEmpty(),
                ),
                visible = show,
            ) {
                if (content != null) {
                    ProvideAppDensity {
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
                    onDismissRequest = onDismissRequest,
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
                                modifier = Modifier.verticalScroll(rememberScrollState())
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
            content = content?.let { { it(currentData) } }
        )
    }
}
