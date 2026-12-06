package io.novelia.app.ui.config.otherConfig

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.help.DirectLinkUpload
import io.novelia.app.lib.dialogs.selector
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.ConfirmDismissButtonsRow
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.checkBox.CheckboxItem
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetActionStyle
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetMenuAction
import kotlinx.collections.immutable.persistentListOf
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.utils.GSON
import io.novelia.app.utils.fromJsonObject
import io.novelia.app.utils.getClipText
import io.novelia.app.utils.sendToClip
import io.novelia.app.utils.toastOnUi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectLinkUploadBottomSheet(
    show: Boolean,
    viewModel: OtherConfigViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showTestResult by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.initDirectLinkRule()
    }

    AppModalBottomSheet(
        show = show,
        title = stringResource(R.string.direct_link_upload_config),
        startSheetAction = SheetAction(
            onClick = { viewModel.testRule { result -> showTestResult = result } },
            icon = Icons.Default.Checklist,
            contentDescription = stringResource(R.string.test),
            style = SheetActionStyle.PLAIN,
        ),
        endSheetAction = SheetAction(
            icon = Icons.Default.MoreVert,
            contentDescription = stringResource(R.string.more_menu),
            style = SheetActionStyle.PLAIN,
            menu = persistentListOf(
                SheetMenuAction(
                    id = "default-rule",
                    label = stringResource(R.string.import_default_rule),
                    icon = Icons.Default.Download,
                    onClick = {
                        context.selector(DirectLinkUpload.defaultRules) { _, rule, _ ->
                            viewModel.upView(rule)
                        }
                    },
                ),
                SheetMenuAction(
                    id = "copy-rule",
                    label = stringResource(R.string.copy_rule),
                    icon = Icons.Default.ContentCopy,
                    onClick = {
                        val rule = DirectLinkUpload.Rule(
                            viewModel.uploadUrl,
                            viewModel.downloadUrlRule,
                            viewModel.summary,
                            viewModel.compress
                        )
                        context.sendToClip(GSON.toJson(rule))
                    },
                ),
                SheetMenuAction(
                    id = "paste-rule",
                    label = stringResource(R.string.paste_rule),
                    icon = Icons.Default.ContentPaste,
                    onClick = {
                        runCatching {
                            context.getClipText()?.let {
                                val rule = GSON.fromJsonObject<DirectLinkUpload.Rule>(it)
                                    .getOrThrow()
                                viewModel.upView(rule)
                            }
                        }.onFailure {
                            context.toastOnUi(R.string.clipboard_empty_or_invalid)
                        }
                    },
                ),
            ),
        ),
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            AppTextField(
                value = viewModel.uploadUrl,
                onValueChange = { viewModel.uploadUrl = it },
                backgroundColor = LegadoTheme.colorScheme.onSheetContent,
                label = stringResource(R.string.upload_url),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))

            AppTextField(
                value = viewModel.downloadUrlRule,
                onValueChange = { viewModel.downloadUrlRule = it },
                backgroundColor = LegadoTheme.colorScheme.onSheetContent,
                label = stringResource(R.string.download_url_rule),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))

            AppTextField(
                value = viewModel.summary,
                onValueChange = { viewModel.summary = it },
                backgroundColor = LegadoTheme.colorScheme.onSheetContent,
                label = stringResource(R.string.summary),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))

            CheckboxItem(
                title = stringResource(R.string.is_compress),
                color = LegadoTheme.colorScheme.onSheetContent,
                checked = viewModel.compress,
                onCheckedChange = { viewModel.compress = it }
            )

            Spacer(Modifier.height(24.dp))

            ConfirmDismissButtonsRow(
                modifier = Modifier.fillMaxWidth(),
                onDismiss = onDismiss,
                onConfirm = {
                    if (viewModel.saveDirectLinkRule()) {
                        onDismiss()
                    } else {
                        context.toastOnUi(R.string.complete_required_information)
                    }
                },
                dismissText = stringResource(R.string.cancel),
                confirmText = stringResource(R.string.ok)
            )
        }
    }

    AppAlertDialog(
        data = showTestResult,
        onDismissRequest = { showTestResult = null },
        title = "Result",
        content = { result ->
            SelectionContainer {
                AppText(text = result)
            }
        },
        confirmText = stringResource(R.string.ok),
        onConfirm = {
            showTestResult = null
        },
        dismissText = stringResource(R.string.copy_text),
        onDismiss = {
            showTestResult?.let { context.sendToClip(it) }
        }
    )
}

