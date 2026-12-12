// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.readaloud.cast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveContentPaddingOnlyVertical
import io.novelia.app.ui.theme.adaptiveHorizontalPadding
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.tabRow.AppTabRow
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel
import java.util.Locale

@Composable
fun CastHubRouteScreen(
    onBackClick: () -> Unit,
    viewModel: CastHubViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is CastHubEffect.ShowToast -> context.toastOnUi(effect.message)
            }
        }
    }

    CastHubScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onBackClick = onBackClick,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastHubScreen(
    state: CastHubUiState,
    onIntent: (CastHubIntent) -> Unit,
    onBackClick: () -> Unit,
) {
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    val tabs = listOf(
        CastHubTab.VOICE_POOLS to stringResource(R.string.cast_tab_voice_pools),
        CastHubTab.REGEX_RULES to stringResource(R.string.cast_tab_regex_rules),
        CastHubTab.CHARACTERS to stringResource(R.string.cast_tab_characters),
        CastHubTab.BGM_POOLS to stringResource(R.string.cast_tab_bgm_pools),
    )

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.cast_hub_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = { TopBarNavigationButton(onClick = onBackClick) },
                actions = {
                    TopBarActionButton(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.cast_hub_add),
                        onClick = { onIntent(CastHubIntent.ShowCreateDialog) },
                    )
                },
                bottomContent = {
                    AppTabRow(
                        tabTitles = tabs.map { it.second },
                        selectedTabIndex = tabs.indexOfFirst { it.first == state.selectedTab }.coerceAtLeast(0),
                        onTabSelected = { idx -> onIntent(CastHubIntent.SelectTab(tabs[idx].first)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveHorizontalPadding()
                            .padding(vertical = 6.dp),
                    )
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = adaptiveContentPaddingOnlyVertical(
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (state.selectedTab) {
                CastHubTab.VOICE_POOLS -> items(state.voicePools, key = { it.label }) { pool ->
                    CastSimpleCard(
                        title = pool.label,
                        subtitle = stringResource(R.string.cast_voice_pool_desc),
                        onDelete = { onIntent(CastHubIntent.DeleteVoicePool(pool.label)) },
                    )
                }

                CastHubTab.REGEX_RULES -> items(state.regexRules, key = { it.id }) { rule ->
                    CastSimpleCard(
                        title = rule.name,
                        subtitle = buildString {
                            append(rule.pattern)
                            if (rule.voiceEffect.isNotBlank()) {
                                append(" · ")
                                append(rule.voiceEffect)
                            }
                        },
                        onDelete = { onIntent(CastHubIntent.DeleteRegexRule(rule.id)) },
                    )
                }

                CastHubTab.CHARACTERS -> items(state.characters, key = { it.id }) { ch ->
                    CastSimpleCard(
                        title = ch.name,
                        subtitle = buildString {
                            append(ch.poolLabel)
                            if (ch.voiceEffect.isNotBlank()) {
                                append(" · ")
                                append(ch.voiceEffect)
                            }
                        },
                        onDelete = { onIntent(CastHubIntent.DeleteCharacter(ch.id)) },
                    )
                }

                CastHubTab.BGM_POOLS -> items(state.bgmPools, key = { it.name }) { pool ->
                    CastSimpleCard(
                        title = pool.name,
                        subtitle = String.format(Locale.getDefault(), "%.0f%%", pool.volume * 100f),
                        onDelete = { onIntent(CastHubIntent.DeleteBgmPool(pool.name)) },
                    )
                }
            }
        }
    }

    if (state.showCreateDialog) {
        CastCreateDialog(
            tab = state.selectedTab,
            onDismiss = { onIntent(CastHubIntent.DismissCreateDialog) },
            onIntent = onIntent,
        )
    }
}

@Composable
private fun CastSimpleCard(
    title: String,
    subtitle: String,
    onDelete: () -> Unit,
) {
    NormalCard(
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveHorizontalPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = title,
                    style = LegadoTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                )
                AppText(
                    text = subtitle,
                    style = LegadoTheme.typography.bodySmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.delete),
                )
            }
        }
    }
}

@Composable
private fun CastCreateDialog(
    tab: CastHubTab,
    onDismiss: () -> Unit,
    onIntent: (CastHubIntent) -> Unit,
) {
    var primary by remember(tab) { mutableStateOf("") }
    var secondary by remember(tab) { mutableStateOf("") }
    var tertiary by remember(tab) { mutableStateOf("") }
    val defaultVolume by remember(tab) { mutableFloatStateOf(0.25f) }

    AppAlertDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.cast_hub_add),
        confirmEnabled = primary.isNotBlank() && (tab != CastHubTab.REGEX_RULES || secondary.isNotBlank()),
        onConfirm = {
            when (tab) {
                CastHubTab.VOICE_POOLS -> onIntent(CastHubIntent.AddVoicePool(primary))
                CastHubTab.REGEX_RULES -> onIntent(CastHubIntent.AddRegexRule(primary, secondary, tertiary))
                CastHubTab.CHARACTERS -> onIntent(CastHubIntent.AddCharacter(primary, secondary, tertiary))
                CastHubTab.BGM_POOLS -> onIntent(CastHubIntent.AddBgmPool(primary, defaultVolume))
            }
        },
        onDismiss = onDismiss,
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppTextField(
                    value = primary,
                    onValueChange = { primary = it },
                    label = stringResource(R.string.name),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (tab == CastHubTab.REGEX_RULES || tab == CastHubTab.CHARACTERS) {
                    AppTextField(
                        value = secondary,
                        onValueChange = { secondary = it },
                        label = stringResource(
                            if (tab == CastHubTab.REGEX_RULES) R.string.cast_regex_pattern else R.string.cast_tab_voice_pools
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppTextField(
                        value = tertiary,
                        onValueChange = { tertiary = it },
                        label = stringResource(R.string.voice_effect_title),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    )
}
