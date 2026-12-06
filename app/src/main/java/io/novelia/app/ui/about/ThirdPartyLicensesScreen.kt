package io.novelia.app.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveContentPadding
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.settingItem.ClickableSettingItem
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThirdPartyLicensesScreen(
    state: ThirdPartyLicensesUiState,
    onIntent: (ThirdPartyLicensesIntent) -> Unit,
    onBack: () -> Unit,
) {
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    val selectedLibrary = state.libraries.firstOrNull { it.id == state.selectedLibraryId }

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.about_third_party_licenses),
                navigationIcon = {
                    TopBarNavigationButton(onClick = onBack)
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        when {
            state.isLoading -> LicensesStatusMessage(
                text = stringResource(R.string.loading),
                modifier = Modifier.padding(padding),
            )

            state.loadFailed -> LicensesStatusMessage(
                text = stringResource(R.string.novelia_error_load_failed),
                modifier = Modifier.padding(padding),
            )

            state.libraries.isEmpty() -> LicensesStatusMessage(
                text = stringResource(R.string.empty),
                modifier = Modifier.padding(padding),
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = adaptiveContentPadding(
                    top = padding.calculateTopPadding(),
                    bottom = 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(
                    items = state.libraries,
                    key = { it.id },
                ) { library ->
                    ClickableSettingItem(
                        title = library.name,
                        description = library.summary,
                        onClick = {
                            onIntent(ThirdPartyLicensesIntent.SelectLibrary(library.id))
                        },
                    )
                }
            }
        }
    }

    AppModalBottomSheet(
        data = selectedLibrary,
        title = selectedLibrary?.name,
        onDismissRequest = { onIntent(ThirdPartyLicensesIntent.DismissLibrary) },
    ) { library ->
        LibraryLicenseDetails(library)
    }
}

@Composable
private fun LicensesStatusMessage(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        AppText(text = text)
    }
}

@Composable
private fun LibraryLicenseDetails(library: LicenseLibraryUi) {
    SelectionContainer {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            library.version?.takeIf(String::isNotBlank)?.let { version ->
                AppText(text = version)
            }
            LicenseLink(library.website)
            library.licenses.forEach { license ->
                AppText(
                    text = license.name.ifBlank { stringResource(R.string.license) },
                    modifier = Modifier.semantics { heading() },
                    style = LegadoTheme.typography.titleSmall,
                )
                LicenseLink(license.url)
                license.content?.takeIf(String::isNotBlank)?.let { content ->
                    AppText(
                        text = content
                            .replace("<br />", "\n")
                            .replace("<br/>", "\n"),
                    )
                }
            }
        }
    }
}

@Composable
private fun LicenseLink(url: String?) {
    val safeUrl = httpUrlOrNull(url) ?: return
    AppText(
        text = buildAnnotatedString {
            withLink(LinkAnnotation.Url(safeUrl)) {
                append(safeUrl)
            }
        },
        color = LegadoTheme.colorScheme.primary,
    )
}

internal fun httpUrlOrNull(url: String?): String? {
    val trimmed = url?.trim() ?: return null
    return trimmed.takeIf {
        it.startsWith("https://", ignoreCase = true) ||
            it.startsWith("http://", ignoreCase = true)
    }
}
