package io.novelia.app.ui.config.coverConfig

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.help.DefaultData
import io.novelia.app.model.BookCover
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.checkBox.CheckboxItem
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetActionStyle
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import splitties.init.appCtx

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverRuleConfigSheet(
    show: Boolean,
    onDismissRequest: () -> Unit
) {
    var ruleState by remember { mutableStateOf<BookCover.CoverRule?>(null) }
    var enable by remember { mutableStateOf(false) }
    var searchUrl by remember { mutableStateOf("") }
    var coverRule by remember { mutableStateOf("") }

    LaunchedEffect(show) {
        if (show) {
            val rule = withContext(Dispatchers.IO) {
                BookCover.getCoverRule()
            }
            ruleState = rule
            enable = rule.enable
            searchUrl = rule.searchUrl
            coverRule = rule.coverRule
        }
    }

    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.cover_rule),
        startSheetAction = SheetAction(
            onClick = {
                DefaultData.coverRule.let {
                    enable = it.enable
                    searchUrl = it.searchUrl
                    coverRule = it.coverRule
                }
                appCtx.toastOnUi(R.string.restore_default)
            },
            icon = Icons.Default.SettingsBackupRestore,
            contentDescription = stringResource(R.string.restore_default),
            style = SheetActionStyle.PLAIN,
        ),
        endSheetAction = SheetAction(
            onClick = {
                if (searchUrl.isBlank() || coverRule.isBlank()) {
                    appCtx.toastOnUi(R.string.cover_rule_fields_required)
                } else {
                    val newConfig = ruleState?.copy(
                        enable = enable,
                        searchUrl = searchUrl,
                        coverRule = coverRule
                    ) ?: BookCover.CoverRule(enable, searchUrl, coverRule)

                    if (newConfig == DefaultData.coverRule) {
                        BookCover.delCoverRule()
                    } else {
                        BookCover.saveCoverRule(newConfig)
                    }
                    onDismissRequest()
                }
            },
            icon = Icons.Default.Save,
            contentDescription = stringResource(R.string.action_save),
            style = SheetActionStyle.PLAIN,
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CheckboxItem(
                title = stringResource(R.string.enable),
                checked = enable,
                onCheckedChange = { enable = it }
            )

            AppTextField(
                value = searchUrl,
                onValueChange = { searchUrl = it },
                label = stringResource(R.string.search_via_url),
                modifier = Modifier.fillMaxWidth()
            )

            AppTextField(
                value = coverRule,
                onValueChange = { coverRule = it },
                label = stringResource(R.string.cover_rule_edit),
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )
        }
    }
}

