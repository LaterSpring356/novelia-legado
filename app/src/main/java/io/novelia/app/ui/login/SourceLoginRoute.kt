package io.novelia.app.ui.login

import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.utils.openUrl
import io.novelia.app.utils.sendToClip
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SourceLoginRoute(
    request: SourceLoginIntent.Initialize,
    viewModel: SourceLoginViewModel,
    host: AppCompatActivity,
    onBack: () -> Unit,
) {
    val state = viewModel.uiState.collectAsStateWithLifecycle().value

    LaunchedEffect(request) {
        viewModel.onIntent(request)
    }

    LaunchedEffect(state.loading, viewModel.source) {
        if (!state.loading) {
            val source = viewModel.source ?: return@LaunchedEffect
            viewModel.attachJsExtensions(
                SourceLoginJsExtensions(
                    activity = host,
                    source = source,
                    bookType = request.bookType,
                    callback = object : SourceLoginJsExtensions.Callback {
                        override fun upUiData(data: Map<String, Any?>?) {
                            viewModel.updateFromJs(data)
                        }

                        override fun reUiView(deltaUp: Boolean) {
                            viewModel.rebuildFromJs(deltaUp)
                        }
                    },
                )
            )
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                SourceLoginEffect.Finish -> onBack()
                is SourceLoginEffect.ShowMessage -> host.toastOnUi(effect.message)
                is SourceLoginEffect.OpenExternalUrl -> host.openUrl(effect.url)
                is SourceLoginEffect.CopyText -> host.sendToClip(effect.text)
            }
        }
    }

    BackHandler {
        val sheet = state.activeSheet
        if (!state.loading && state.mode == SourceLoginMode.Form &&
            sheet != null && sheet != SourceLoginSheet.Form
        ) {
            viewModel.onIntent(SourceLoginIntent.DismissSheet)
        } else {
            viewModel.onIntent(SourceLoginIntent.Back)
        }
    }

    SourceLoginSheetHost(
        state = state,
        onIntent = viewModel::onIntent,
        onOpenExternalUrl = host::openUrl,
    )
}