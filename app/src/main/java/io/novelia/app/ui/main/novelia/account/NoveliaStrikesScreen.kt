package io.novelia.app.ui.main.novelia.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import io.novelia.app.domain.novelia.NoveliaStrike
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import org.koin.androidx.compose.koinViewModel

@Composable
fun NoveliaStrikesScreen(
    onBack: () -> Unit,
    viewModel: NoveliaStrikesViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.onIntent(NoveliaStrikesIntent.Load) }

    AppScaffold(
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.forum_strikes_title),
                navigationIcon = { TopBarNavigationButton(onClick = onBack) },
            )
        },
    ) { padding ->
        when {
            state.loading && state.items.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                EmptyMessage(stringResource(R.string.forum_loading))
            }

            state.items.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                EmptyMessage(
                    message = state.error ?: stringResource(R.string.forum_strikes_empty),
                    buttonText = stringResource(R.string.reload).takeIf { state.error != null },
                    buttonImageVector = Icons.Default.Refresh,
                    onButtonClick = { viewModel.onIntent(NoveliaStrikesIntent.Refresh) }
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
                items(state.items, key = { it.id }) { strike ->
                    StrikeCard(strike)
                }
            }
        }
    }
}

@Composable
private fun StrikeCard(strike: NoveliaStrike) {
    val colors = LegadoTheme.colorScheme
    NormalCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.surfaceContainer,
        contentColor = colors.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AppText(
                    text = strike.reason,
                    style = LegadoTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (strike.revokedAt != null) {
                    AppText(
                        text = stringResource(R.string.forum_strikes_revoked),
                        style = LegadoTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            AppText(
                text = stringResource(R.string.forum_strikes_points, strike.point),
                style = LegadoTheme.typography.labelMedium,
                color = colors.primary,
            )
        }
    }
}
