package io.novelia.app.ui.book.cache.manage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun CacheMaintenanceRouteScreen(
    onBackClick: () -> Unit,
    viewModel: CacheMaintenanceViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is CacheMaintenanceEffect.ShowMessage -> context.toastOnUi(effect.message)
                is CacheMaintenanceEffect.ShowMessageRes -> context.toastOnUi(
                    context.getString(effect.messageRes, *effect.formatArgs.toTypedArray())
                )
            }
        }
    }
    CacheMaintenanceScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onBackClick = onBackClick,
    )
}
