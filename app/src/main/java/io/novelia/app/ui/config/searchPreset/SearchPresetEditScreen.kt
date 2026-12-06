package io.novelia.app.ui.config.searchPreset

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.domain.tagdict.TagDictEntry
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveContentPadding
import io.novelia.app.ui.theme.adaptiveHorizontalPadding
import io.novelia.app.ui.widget.components.AppFloatingActionButton
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.utils.toastOnUi
import kotlinx.collections.immutable.ImmutableList
import org.koin.androidx.compose.koinViewModel

@Composable
private fun keyboardAsState(): State<Boolean> {
    val visible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    return rememberUpdatedState(visible)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchPresetEditScreen(
    presetId: String?,
    initialName: String = "",
    initialQuery: String = "",
    onBackClick: () -> Unit,
    onNavigateToTagDict: () -> Unit = {},
    viewModel: SearchPresetEditViewModel = koinViewModel(key = presetId.orEmpty() + initialQuery),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    var showHelp by remember { mutableStateOf(false) }
    val isKeyboardVisible by keyboardAsState()
    val showSuggestions = state.tagSuggestions.isNotEmpty() || state.tagDictCount == 0
    var queryField by remember {
        mutableStateOf(
            TextFieldValue(
                text = state.queryRaw,
                selection = TextRange(state.cursor),
            ),
        )
    }

    LaunchedEffect(presetId, initialName, initialQuery) {
        viewModel.onIntent(
            SearchPresetEditIntent.Initialize(
                presetId = presetId,
                initialName = initialName,
                initialQuery = initialQuery,
            ),
        )
    }

    LaunchedEffect(state.queryRevision) {
        val cursor = state.cursor.coerceIn(0, state.queryRaw.length)
        queryField = TextFieldValue(
            text = state.queryRaw,
            selection = TextRange(cursor),
        )
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SearchPresetEditEffect.ShowMessage -> context.toastOnUi(effect.message)
                SearchPresetEditEffect.NavigateBack -> onBackClick()
                SearchPresetEditEffect.NavigateToTagDict -> onNavigateToTagDict()
            }
        }
    }

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(
                    if (state.isNew) {
                        R.string.search_query_preset_add
                    } else {
                        R.string.search_query_preset_edit
                    },
                ),
                scrollBehavior = scrollBehavior,
                navigationIcon = { TopBarNavigationButton(onClick = onBackClick) },
                actions = {
                    AnimatedVisibility(
                        visible = isKeyboardVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        TopBarActionButton(
                            onClick = { viewModel.onIntent(SearchPresetEditIntent.Save) },
                            imageVector = Icons.Default.Save,
                            contentDescription = stringResource(R.string.action_save),
                        )
                    }
                    TopBarActionButton(
                        onClick = { showHelp = true },
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = stringResource(R.string.help),
                    )
                },
            )
        },
        floatingActionButton = {
            AppFloatingActionButton(
                modifier = Modifier
                    .navigationBarsPadding()
                    .animateFloatingActionButton(
                        visible = !isKeyboardVisible,
                        alignment = Alignment.BottomEnd,
                    ),
                onClick = { viewModel.onIntent(SearchPresetEditIntent.Save) },
                icon = Icons.Default.Save,
                tooltipText = stringResource(R.string.action_save),
            )
        },
    ) { paddingValues ->
        AppAlertDialog(
            show = showHelp,
            onDismissRequest = { showHelp = false },
            title = stringResource(R.string.search_query_preset_help_title),
            text = stringResource(R.string.search_query_preset_help_body),
            confirmText = stringResource(R.string.ok),
            onConfirm = { showHelp = false },
        )

        // Top-anchored compose stack: input stays visible; suggestions fill space above IME.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(
                    adaptiveContentPadding(
                        top = paddingValues.calculateTopPadding(),
                        bottom = if (isKeyboardVisible) 8.dp else 96.dp,
                    ),
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimatedVisibility(visible = !isKeyboardVisible) {
                PresetNameField(
                    value = state.name,
                    onValueChange = { viewModel.onIntent(SearchPresetEditIntent.UpdateName(it)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveHorizontalPadding(),
                )
            }

            if (isKeyboardVisible) {
                // Compact name while typing query.
                BasicTextField(
                    value = state.name,
                    onValueChange = { viewModel.onIntent(SearchPresetEditIntent.UpdateName(it)) },
                    singleLine = true,
                    textStyle = LegadoTheme.typography.titleMedium.copy(
                        color = LegadoTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(LegadoTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveHorizontalPadding(),
                    decorationBox = { inner ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (state.name.isEmpty()) {
                                AppText(
                                    text = stringResource(R.string.search_query_preset_name),
                                    style = LegadoTheme.typography.titleMedium,
                                    color = LegadoTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                )
                            }
                            inner()
                        }
                    },
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .adaptiveHorizontalPadding()
                    .clip(RoundedCornerShape(24.dp))
                    .background(LegadoTheme.colorScheme.surfaceContainerLow)
                    .padding(vertical = 10.dp),
            ) {
                OperatorToolbar(
                    insertAsExclude = state.insertAsExclude,
                    onToggleExclude = {
                        viewModel.onIntent(SearchPresetEditIntent.SetInsertAsExclude(it))
                    },
                    onInsertOperator = {
                        viewModel.onIntent(SearchPresetEditIntent.InsertOperator(it))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                )

                Spacer(modifier = Modifier.height(8.dp))

                QueryEditorField(
                    value = queryField,
                    onValueChange = { next ->
                        queryField = next
                        viewModel.onIntent(
                            SearchPresetEditIntent.UpdateQuery(
                                queryRaw = next.text,
                                cursor = next.selection.end,
                            ),
                        )
                    },
                    compact = isKeyboardVisible,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isKeyboardVisible) {
                                Modifier.heightIn(min = 72.dp, max = 120.dp)
                            } else {
                                Modifier.weight(1f)
                            },
                        )
                        .padding(horizontal = 16.dp),
                )

                val preview = state.normalizedPreview.takeIf {
                    !isKeyboardVisible && it.isNotBlank() && it != state.queryRaw.trim()
                }
                if (preview != null) {
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 8.dp),
                        color = LegadoTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppText(
                            text = stringResource(R.string.search_query_preset_api_preview),
                            style = LegadoTheme.typography.labelMedium,
                            color = LegadoTheme.colorScheme.primary,
                        )
                        AppText(
                            text = preview,
                            style = LegadoTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (showSuggestions) {
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 4.dp),
                        color = LegadoTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                    // Fill remaining space above the keyboard — fully scrollable.
                    PresetTagSuggestionList(
                        suggestions = state.tagSuggestions,
                        dictCount = state.tagDictCount,
                        onSelect = { viewModel.onIntent(SearchPresetEditIntent.InsertTag(it)) },
                        onImportClick = { viewModel.onIntent(SearchPresetEditIntent.OpenTagDict) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetNameField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AppText(
            text = stringResource(R.string.search_query_preset_name),
            style = LegadoTheme.typography.labelMedium,
            color = LegadoTheme.colorScheme.onSurfaceVariant,
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = LegadoTheme.typography.headlineSmall.copy(
                color = LegadoTheme.colorScheme.onSurface,
            ),
            cursorBrush = SolidColor(LegadoTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (value.isEmpty()) {
                        AppText(
                            text = stringResource(R.string.search_query_preset_name),
                            style = LegadoTheme.typography.headlineSmall,
                            color = LegadoTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        )
                    }
                    inner()
                }
            },
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LegadoTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        )
    }
}

@Composable
private fun QueryEditorField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = LegadoTheme.typography.bodyLarge.copy(
            color = LegadoTheme.colorScheme.onSurface,
            fontFamily = FontFamily.Monospace,
            lineHeight = LegadoTheme.typography.bodyLarge.lineHeight * 1.2f,
        ),
        cursorBrush = SolidColor(LegadoTheme.colorScheme.primary),
        modifier = modifier,
        decorationBox = { inner ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (value.text.isEmpty()) {
                    AppText(
                        text = stringResource(R.string.search_query_preset_query_placeholder),
                        style = LegadoTheme.typography.bodyLarge,
                        color = LegadoTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    )
                }
                inner()
            }
        },
    )
}

@Composable
private fun PresetTagSuggestionList(
    suggestions: ImmutableList<TagDictEntry>,
    dictCount: Int,
    onSelect: (TagDictEntry) -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (dictCount == 0) {
        NormalCard(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onImportClick),
            cornerRadius = 16.dp,
        ) {
            AppText(
                text = stringResource(R.string.tag_dict_import_placeholder),
                style = LegadoTheme.typography.bodyMedium,
                color = LegadoTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        return
    }
    if (suggestions.isEmpty()) {
        Box(modifier = modifier)
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        itemsIndexed(suggestions, key = { index, entry -> "$index:${entry.src}" }) { _, entry ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(entry) }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AppText(
                        text = entry.src,
                        style = LegadoTheme.typography.bodyMedium,
                    )
                    if (entry.dst.isNotBlank() && entry.dst != entry.src) {
                        AppText(
                            text = stringResource(R.string.tag_dict_translation, entry.dst),
                            style = LegadoTheme.typography.bodySmall,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (entry.category.isNotBlank()) {
                    AppText(
                        text = entry.category,
                        style = LegadoTheme.typography.labelSmall,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun OperatorToolbar(
    insertAsExclude: Boolean,
    onToggleExclude: (Boolean) -> Unit,
    onInsertOperator: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallPlainButton(
            onClick = { onToggleExclude(false) },
            selected = !insertAsExclude,
            text = stringResource(R.string.search_query_preset_insert_include),
        )
        SmallPlainButton(
            onClick = { onToggleExclude(true) },
            selected = insertAsExclude,
            text = stringResource(R.string.search_query_preset_insert_exclude),
        )
        Spacer(modifier = Modifier.padding(horizontal = 2.dp))
        SmallPlainButton(onClick = { onInsertOperator("|") }, text = "OR")
        SmallPlainButton(onClick = { onInsertOperator("(") }, text = "(")
        SmallPlainButton(onClick = { onInsertOperator(")") }, text = ")")
        SmallPlainButton(onClick = { onInsertOperator("-") }, text = "-")
    }
}
