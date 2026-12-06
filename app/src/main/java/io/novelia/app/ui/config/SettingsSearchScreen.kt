// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.config

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.novelia.app.R
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveContentPadding
import io.novelia.app.ui.theme.adaptiveHorizontalPadding
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.SearchBar
import io.novelia.app.ui.widget.components.SplicedColumnGroup
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.settingItem.ClickableSettingItem
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@Composable
internal fun SettingsSearchRouteScreen(
    onBackClick: () -> Unit,
    onOpenSetting: (NavKey) -> Unit,
    viewModel: SettingsSearchViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val index = remember(context, configuration) {
        SettingsSearchCatalog.entries.map { entry ->
            SettingsSearchItem(
                title = context.getString(entry.titleRes),
                groupTitle = context.getString(entry.groupTitleRes),
                keywords = entry.keywords,
                route = entry.route,
            )
        }.toPersistentList()
    }
    LaunchedEffect(index) {
        viewModel.onIntent(SettingsSearchIntent.IndexChanged(index))
    }
    LaunchedEffect(viewModel) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is SettingsSearchEffect.OpenSetting -> onOpenSetting(effect.route)
            }
        }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsSearchScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onBackClick = onBackClick,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSearchScreen(
    state: SettingsSearchUiState,
    onIntent: (SettingsSearchIntent) -> Unit,
    onBackClick: () -> Unit,
) {
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.settings_search_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    TopBarNavigationButton(onClick = onBackClick)
                },
                bottomContent = {
                    SearchBar(
                        modifier = Modifier
                            .adaptiveHorizontalPadding()
                            .padding(bottom = 8.dp),
                        query = state.query,
                        onQueryChange = {
                            onIntent(SettingsSearchIntent.QueryChanged(it))
                        },
                        placeholder = stringResource(R.string.settings_search_placeholder),
                        trailingIcon = if (state.query.isNotEmpty()) {
                            {
                                TopBarActionButton(
                                    onClick = {
                                        onIntent(SettingsSearchIntent.QueryChanged(""))
                                    },
                                    imageVector = AppIcons.Close,
                                    contentDescription = stringResource(R.string.clear),
                                )
                            }
                        } else {
                            null
                        },
                    )
                },
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(paddingValues)
                .imePadding(),
            contentPadding = adaptiveContentPadding(
                top = paddingValues.calculateTopPadding(),
                bottom = paddingValues.calculateBottomPadding() + 24.dp,
            ),
        ) {
            item(key = "status") {
                AppText(
                    text = when {
                        state.query.isBlank() -> stringResource(R.string.settings_search_prompt)
                        state.results.isEmpty() -> stringResource(R.string.search_empty)
                        else -> stringResource(
                            R.string.settings_search_result_count,
                            state.results.size,
                        )
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.results.isNotEmpty()) {
                item(key = "results") {
                    SplicedColumnGroup {
                        state.results.forEach { entry ->
                            ClickableSettingItem(
                                title = entry.title,
                                description = entry.groupTitle,
                                onClick = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    onIntent(SettingsSearchIntent.OpenSetting(entry.route))
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
