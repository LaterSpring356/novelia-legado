package io.novelia.app.ui.about

import androidx.compose.runtime.Stable
import io.novelia.app.utils.FileDoc

@Stable
data class AboutReleaseUi(
    val tagName: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val prerelease: Boolean,
)

@Stable
data class AboutUiState(
    val sheet: AboutSheet = AboutSheet.None,
    val crashLogFiles: List<FileDoc> = emptyList(),
    val latestRelease: AboutReleaseUi? = null,
    val updateAvailable: Boolean = false,
    val checkingUpdate: Boolean = false,
    val updateCheckFailed: Boolean = false,
)

sealed interface AboutSheet {
    data object None : AboutSheet
    data class Markdown(val title: String, val content: String) : AboutSheet
    data object CrashLogs : AboutSheet
}

sealed interface AboutIntent {
    data object DismissSheet : AboutIntent
    data object CheckUpdate : AboutIntent
    data object OpenRelease : AboutIntent
    data object ShowUpdateNotes : AboutIntent
    data object OpenUpstreamLegado : AboutIntent
    data object OpenUpstreamMd3 : AboutIntent
    data class ShowMdFile(val title: String, val fileName: String) : AboutIntent
    data object ShowCrashLogs : AboutIntent
    data object OpenSourceCode : AboutIntent
    data object SaveLog : AboutIntent
    data object CreateHeapDump : AboutIntent
    data object ClearCrashLogs : AboutIntent
    data class ReadCrashFile(val fileDoc: FileDoc) : AboutIntent
}

sealed interface AboutEffect {
    data class ShowToast(val message: String) : AboutEffect
    data class OpenUrl(val url: String) : AboutEffect
}
