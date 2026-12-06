package io.novelia.app.ui.main.novelia.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
fun NoveliaBlacklistScreen(
    onBack: () -> Unit,
    onRequireLogin: (String) -> Unit,
    viewModel: NoveliaBlacklistViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is NoveliaBlacklistEffect.RequireLogin -> onRequireLogin(effect.target)
            }
        }
    }
    LaunchedEffect(Unit) { viewModel.onIntent(NoveliaBlacklistIntent.Load) }

    AppScaffold(
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.forum_blacklist_title),
                navigationIcon = { TopBarNavigationButton(onClick = onBack) },
            )
        },
    ) { padding ->
        when {
            state.loading && state.ids.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                EmptyMessage(stringResource(R.string.forum_loading))
            }

            state.ids.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                EmptyMessage(
                    message = state.error ?: stringResource(R.string.forum_blacklist_empty),
                    buttonText = stringResource(R.string.reload).takeIf { state.error != null },
                    buttonImageVector = Icons.Default.Refresh,
                    onButtonClick = { viewModel.onIntent(NoveliaBlacklistIntent.Refresh) }
                        .takeIf { state.error != null },
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.ids, key = { it }) { id ->
                    BlockedUserCard(
                        id = id,
                        pending = state.pendingId == id,
                        onUnblock = { viewModel.onIntent(NoveliaBlacklistIntent.Unblock(id)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BlockedUserCard(
    id: String,
    pending: Boolean,
    onUnblock: () -> Unit,
) {
    val colors = LegadoTheme.colorScheme
    NormalCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.surfaceContainer,
        contentColor = colors.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 接口只回 userId，没有昵称可显示。
            AppText(
                text = stringResource(R.string.forum_blocked_notice, id),
                style = LegadoTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            SmallPlainButton(
                onClick = onUnblock,
                enabled = !pending,
                text = stringResource(R.string.forum_unblock),
            )
        }
    }
}
