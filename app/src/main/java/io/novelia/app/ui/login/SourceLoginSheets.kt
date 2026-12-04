package io.novelia.app.ui.login

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.constant.AppConst
import io.novelia.app.ui.rss.read.VisibleWebViewCompose
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.button.series.MediumTonalButton
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.log.AppLogSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetMenuAction
import kotlinx.collections.immutable.persistentListOf
import io.novelia.app.ui.widget.components.text.AppText

@Composable
fun SourceLoginSheetHost(
    state: SourceLoginUiState,
    onIntent: (SourceLoginIntent) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
) {
    when {
        state.loading -> SourceLoginLoadingSheet(onIntent)
        state.mode == SourceLoginMode.Web -> SourceLoginWebSheet(
            state = state,
            onIntent = onIntent,
            onOpenExternalUrl = onOpenExternalUrl,
        )

        else -> SourceLoginFormSheet(state = state, onIntent = onIntent)
    }

    val header = state.activeSheet as? SourceLoginSheet.LoginHeader
    SourceLoginHeaderSheet(
        content = header?.content,
        onDismiss = { onIntent(SourceLoginIntent.DismissSheet) },
        onCopy = { content -> onIntent(SourceLoginIntent.CopyLoginHeader(content)) },
    )
    AppLogSheet(
        show = state.activeSheet == SourceLoginSheet.Log,
        onDismissRequest = { onIntent(SourceLoginIntent.DismissSheet) },
    )
}

@Composable
private fun SourceLoginLoadingSheet(onIntent: (SourceLoginIntent) -> Unit) {
    AppModalBottomSheet(
        show = true,
        onDismissRequest = { onIntent(SourceLoginIntent.Back) },
        title = stringResource(R.string.login),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun SourceLoginFormSheet(
    state: SourceLoginUiState,
    onIntent: (SourceLoginIntent) -> Unit,
) {
    AppModalBottomSheet(
        show = state.mode == SourceLoginMode.Form && !state.loading,
        onDismissRequest = { onIntent(SourceLoginIntent.Back) },
        title = state.title.ifBlank { stringResource(R.string.login) },
        startSheetAction = SheetAction(
            icon = AppIcons.MoreVert,
            contentDescription = stringResource(R.string.menu),
            menu = persistentListOf(
                SheetMenuAction(
                    id = "show-login-header",
                    label = stringResource(R.string.show_login_header),
                    onClick = { onIntent(SourceLoginIntent.ShowLoginHeader) },
                ),
                SheetMenuAction(
                    id = "delete-login-header",
                    label = stringResource(R.string.del_login_header),
                    onClick = { onIntent(SourceLoginIntent.DeleteLoginHeader) },
                ),
                SheetMenuAction(
                    id = "login-log",
                    label = stringResource(R.string.log),
                    onClick = { onIntent(SourceLoginIntent.ShowLog) },
                ),
            ),
        ),
        endSheetAction = SheetAction(
            onClick = { onIntent(SourceLoginIntent.Confirm) },
            icon = AppIcons.Check,
            contentDescription = stringResource(R.string.ok),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.rows.forEachIndexed { index, row ->
                key(index, row.key) {
                    SourceLoginRow(
                        row = row,
                        value = state.values[row.key].orEmpty(),
                        onValueChange = {
                            onIntent(SourceLoginIntent.ValueChanged(row.key, it))
                        },
                        onValueCommit = {
                            onIntent(SourceLoginIntent.ValueCommitted(row.key))
                        },
                        onSelectValue = {
                            onIntent(SourceLoginIntent.SelectValueChanged(row.key, it))
                        },
                        onRunAction = { longClick ->
                            onIntent(SourceLoginIntent.RunAction(row.key, longClick))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceLoginRow(
    row: LoginRowUi,
    value: String,
    onValueChange: (String) -> Unit,
    onValueCommit: () -> Unit,
    onSelectValue: (String) -> Unit,
    onRunAction: (Boolean) -> Unit,
) {
    when (row) {
        is LoginRowUi.Text -> {
            var hadFocus by remember(row.key) { mutableStateOf(false) }
            AppTextField(
                value = value,
                onValueChange = onValueChange,
                label = row.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focusState ->
                        if (hadFocus && !focusState.isFocused) {
                            onValueCommit()
                        }
                        hadFocus = focusState.isFocused
                    },
                singleLine = true,
                visualTransformation = if (row.password) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                keyboardActions = KeyboardActions(onDone = { onValueCommit() }),
            )
        }

        is LoginRowUi.Select -> {
            var expanded by remember(row.key) { mutableStateOf(false) }
            Box(modifier = Modifier.fillMaxWidth()) {
                MediumTonalButton(
                    text = if (value.isBlank()) row.title else "${row.title}: $value",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { expanded = true },
                )
                RoundDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) { dismiss ->
                    row.options.forEach { option ->
                        RoundDropdownMenuItem(
                            text = option,
                            isSelected = option == value,
                            onClick = {
                                dismiss()
                                expanded = false
                                if (option != value) onSelectValue(option)
                            },
                        )
                    }
                }
            }
        }

        is LoginRowUi.Button -> {
            MediumTonalButton(
                text = row.title,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onRunAction(false) },
                onLongClick = if (row.action == null) null else {
                    { onRunAction(true) }
                },
            )
        }

        is LoginRowUi.Toggle -> {
            val display = when {
                value.isBlank() -> row.title
                row.valueOnStart -> "$value${row.title}"
                else -> "${row.title}$value"
            }
            MediumTonalButton(
                text = display,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onRunAction(false) },
                onLongClick = if (row.options.isEmpty()) null else {
                    { onRunAction(true) }
                },
            )
        }
    }
}

@Composable
private fun SourceLoginHeaderSheet(
    content: String?,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
) {
    AppModalBottomSheet(
        show = content != null,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.login_header),
        endSheetAction = SheetAction(
            onClick = { content?.let(onCopy) },
            icon = Icons.Default.ContentCopy,
            contentDescription = stringResource(R.string.copy_text),
        ),
    ) {
        SelectionContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                AppText(text = content.orEmpty())
            }
        }
    }
}

@Composable
private fun SourceLoginWebSheet(
    state: SourceLoginUiState,
    onIntent: (SourceLoginIntent) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
) {
    AppModalBottomSheet(
        show = state.mode == SourceLoginMode.Web && !state.loading,
        onDismissRequest = { onIntent(SourceLoginIntent.Back) },
        title = state.title.ifBlank { stringResource(R.string.login) },
        endSheetAction = SheetAction(
            onClick = { onIntent(SourceLoginIntent.Confirm) },
            icon = AppIcons.Check,
            contentDescription = stringResource(R.string.ok),
        ),
        contentPaddingEnabled = false,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 520.dp),
        ) {
            SourceLoginWebView(
                state = state,
                onIntent = onIntent,
                onOpenExternalUrl = onOpenExternalUrl,
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "WebViewClientOnReceivedSslError")
@Composable
private fun SourceLoginWebView(
    state: SourceLoginUiState,
    onIntent: (SourceLoginIntent) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
) {
    val currentIntent by rememberUpdatedState(onIntent)
    val currentOpenExternalUrl by rememberUpdatedState(onOpenExternalUrl)
    var webView by remember { mutableStateOf<WebView?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        VisibleWebViewCompose(
            modifier = Modifier.fillMaxSize(),
            onCreated = { createdWebView ->
                createdWebView.apply {
                    settings.apply {
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        domStorageEnabled = true
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        builtInZoomControls = true
                        javaScriptEnabled = true
                        displayZoomControls = false
                        state.headers[AppConst.UA_NAME]?.let { userAgentString = it }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            url?.let { currentIntent(SourceLoginIntent.WebPageStarted(it)) }
                            super.onPageStarted(view, url, favicon)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            url?.let { currentIntent(SourceLoginIntent.WebPageFinished(it)) }
                            super.onPageFinished(view, url)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest,
                        ): Boolean = handleUrl(request.url)

                        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
                        override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                            handleUrl(Uri.parse(url))

                        private fun handleUrl(uri: Uri): Boolean {
                            if (uri.scheme == "http" || uri.scheme == "https") return false
                            currentOpenExternalUrl(uri.toString())
                            return true
                        }

                        override fun onReceivedSslError(
                            view: WebView?,
                            handler: SslErrorHandler?,
                            error: SslError?,
                        ) {
                            handler?.proceed()
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            currentIntent(SourceLoginIntent.WebProgressChanged(newProgress))
                        }
                    }
                    state.webUrl?.let { loadUrl(it, state.headers) }
                    webView = this
                }
            },
            onDestroyed = { webView = null },
        )
        if (state.webProgress in 0..99) {
            LinearProgressIndicator(
                progress = { state.webProgress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
            )
        }
        LaunchedEffect(state.checkingCookie) {
            if (state.checkingCookie) {
                state.webUrl?.let { webView?.loadUrl(it, state.headers) }
            }
        }
    }
}