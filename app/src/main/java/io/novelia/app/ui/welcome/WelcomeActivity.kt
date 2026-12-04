package io.novelia.app.ui.welcome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.base.BaseComposeActivity
import io.novelia.app.ui.main.MainActivity
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

class WelcomeActivity : BaseComposeActivity(fullScreen = false) {

    @Composable
    override fun Content() {
        val viewModel = koinViewModel<WelcomeViewModel>()
        LaunchedEffect(Unit) {
            viewModel.effects.collectLatest { effect ->
                when (effect) {
                    WelcomeEffect.Finished -> {
                        startActivity(MainActivity.createHomeIntent(this@WelcomeActivity))
                        finish()
                    }
                    is WelcomeEffect.ShowToast -> toastOnUi(effect.messageRes)
                }
            }
        }
        WelcomeScreen(
            state = viewModel.uiState.collectAsStateWithLifecycle().value,
            onIntent = viewModel::onIntent,
        )
    }
}

