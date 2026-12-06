package io.novelia.app.ui.about

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Stable
data class ThirdPartyLicensesUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val libraries: ImmutableList<LicenseLibraryUi> = persistentListOf(),
    val selectedLibraryId: String? = null,
)

@Stable
data class LicenseLibraryUi(
    val id: String,
    val name: String,
    val version: String? = null,
    val website: String? = null,
    val licenses: ImmutableList<LicenseUi> = persistentListOf(),
) {
    val summary: String?
        get() = (listOfNotNull(version?.takeIf(String::isNotBlank)) +
            licenses.map { it.name }.filter(String::isNotBlank))
            .joinToString(" · ")
            .takeIf(String::isNotBlank)
}

@Stable
data class LicenseUi(
    val name: String,
    val url: String? = null,
    val content: String? = null,
)

sealed interface ThirdPartyLicensesIntent {
    data class SelectLibrary(val libraryId: String) : ThirdPartyLicensesIntent
    data object DismissLibrary : ThirdPartyLicensesIntent
}
