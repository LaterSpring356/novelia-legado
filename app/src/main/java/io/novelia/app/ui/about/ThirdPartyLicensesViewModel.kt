package io.novelia.app.ui.about

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.util.withJson
import io.novelia.app.R
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

class ThirdPartyLicensesViewModel(
    application: Application,
) : ViewModel() {

    private val appContext = application.applicationContext

    private val _uiState = MutableStateFlow(ThirdPartyLicensesUiState())
    val uiState: StateFlow<ThirdPartyLicensesUiState> = _uiState.asStateFlow()

    init {
        loadLibraries()
    }

    fun onIntent(intent: ThirdPartyLicensesIntent) {
        when (intent) {
            is ThirdPartyLicensesIntent.SelectLibrary -> _uiState.update {
                it.copy(selectedLibraryId = intent.libraryId)
            }

            ThirdPartyLicensesIntent.DismissLibrary -> _uiState.update {
                it.copy(selectedLibraryId = null)
            }
        }
    }

    private fun loadLibraries() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    Libs.Builder()
                        .withJson(appContext, R.raw.aboutlibraries)
                        .build()
                        .libraries
                        .map { library ->
                            LicenseLibraryUi(
                                id = library.uniqueId.ifBlank { library.artifactId },
                                name = library.name.ifBlank {
                                    library.uniqueId.ifBlank { library.artifactId }
                                },
                                version = library.artifactVersion,
                                website = library.website,
                                licenses = library.licenses.map { license ->
                                    LicenseUi(
                                        name = license.name,
                                        url = license.url,
                                        content = license.licenseContent,
                                    )
                                }.toImmutableList(),
                            )
                        }
                        .sortedBy { it.name.lowercase() }
                        .toImmutableList()
                }.onFailure {
                    Timber.w(it, "Unable to load third-party licenses")
                }
            }

            _uiState.update { current ->
                result.fold(
                    onSuccess = { libraries ->
                        current.copy(
                            isLoading = false,
                            loadFailed = false,
                            libraries = libraries,
                        )
                    },
                    onFailure = {
                        current.copy(
                            isLoading = false,
                            loadFailed = true,
                        )
                    },
                )
            }
        }
    }
}
