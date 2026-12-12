package io.novelia.app.ui.book.readaloud

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import coil.ImageLoader
import io.novelia.app.core.ui.player.PlayerMorphAppearance
import io.novelia.app.core.ui.player.PlayerMorphHost
import io.novelia.app.model.ReadAloud
import io.novelia.app.ui.book.readaloud.morph.ReadAloudMorphState
import io.novelia.app.ui.book.readaloud.player.ReadAloudPlayerEffect
import io.novelia.app.ui.book.readaloud.player.ReadAloudPlayerIntent
import io.novelia.app.ui.book.readaloud.player.ReadAloudPlayerScreen
import io.novelia.app.ui.book.readaloud.player.ReadAloudPlayerSheet
import io.novelia.app.ui.book.readaloud.player.ReadAloudPlayerViewModel
import io.novelia.app.ui.book.readaloud.player.ReadAloudPlayerUiState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.ui.config.coverConfig.CoverConfig
import io.novelia.app.ui.theme.rememberImageSeedColor
import io.novelia.app.ui.theme.rememberThemeOverride
import io.novelia.app.utils.toastOnUi
import org.koin.compose.koinInject

@Composable
fun ReadAloudPlayerMorphHost(
    viewModel: ReadAloudPlayerViewModel,
    morph: ReadAloudMorphState,
    visible: Boolean,
    awaitCapsuleAnchor: Boolean,
    predictiveBackEnabled: Boolean = true,
    onDismiss: () -> Unit,
    onRestore: () -> Unit,
    onOpenClassic: (String) -> Unit,
    onOpenCache: () -> Unit = {},
    onOpenVoiceEffect: () -> Unit = {},
    onOpenCastHub: () -> Unit = {},
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onIntent = viewModel::onIntent
    val currentDismiss by rememberUpdatedState(onDismiss)
    val currentRestore by rememberUpdatedState(onRestore)
    val currentClassic by rememberUpdatedState(onOpenClassic)
    val currentOnIntent by rememberUpdatedState(onIntent)
    var settingsReturnBook by rememberSaveable { mutableStateOf<String?>(null) }
    val subpage = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val expectedBook = settingsReturnBook
        settingsReturnBook = null
        if (expectedBook != null && ReadAloud.bookSession.owns(expectedBook)) {
            currentOnIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Settings))
            currentRestore()
        }
    }
    LaunchedEffect(viewModel) {
        // Serialize navigation effects so a toast cannot cancel a half-finished collapse.
        viewModel.effects.collect { effect ->
            when (effect) {
                is ReadAloudPlayerEffect.ShowToast -> context.toastOnUi(effect.message)
                is ReadAloudPlayerEffect.OpenClassicControls -> {
                    morph.animateTo(0f)
                    currentDismiss()
                    currentClassic(effect.bookUrl)
                }
                ReadAloudPlayerEffect.OpenCache -> {
                    if (settingsReturnBook != null) return@collect
                    currentOnIntent(ReadAloudPlayerIntent.DismissSheet)
                    morph.animateTo(0f)
                    currentDismiss()
                    onOpenCache()
                }
                ReadAloudPlayerEffect.OpenVoiceEffect -> {
                    if (settingsReturnBook != null) return@collect
                    currentOnIntent(ReadAloudPlayerIntent.DismissSheet)
                    morph.animateTo(0f)
                    currentDismiss()
                    onOpenVoiceEffect()
                }
                ReadAloudPlayerEffect.OpenCastHub -> {
                    if (settingsReturnBook != null) return@collect
                    currentOnIntent(ReadAloudPlayerIntent.DismissSheet)
                    morph.animateTo(0f)
                    currentDismiss()
                    onOpenCastHub()
                }
                ReadAloudPlayerEffect.OpenSystemSettings -> {
                    if (settingsReturnBook != null) return@collect
                    settingsReturnBook = ReadAloud.bookSession.book?.bookUrl
                    currentOnIntent(ReadAloudPlayerIntent.DismissSheet)
                    morph.animateTo(0f)
                    currentDismiss()
                    runCatching { subpage.launch(Intent("com.android.settings.TTS_SETTINGS")) }.onFailure {
                        settingsReturnBook = null
                        context.toastOnUi(it.localizedMessage.orEmpty())
                        currentOnIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Settings))
                        currentRestore()
                    }
                }
            }        }
    }
    val requestedAppearance = PlayerMorphAppearance(state.bookName, state.author, state.coverPath, state.sourceOrigin, state.bgMode)
    var appearance by remember { mutableStateOf(requestedAppearance) }
    val settled by remember { derivedStateOf { morph.expanded || morph.progress.value <= 0f } }
    var transitionState by remember { mutableStateOf<ReadAloudPlayerUiState?>(null) }
    LaunchedEffect(settled) { transitionState = if (settled) null else state }
    LaunchedEffect(state.target.bookUrl) {
        val previous = transitionState
        if (!settled && previous != null && previous.target.bookUrl != state.target.bookUrl) {
            // A new session must not fly the previous book's cover onto the new book's text.
            morph.animateTo(0f)
            currentDismiss()
        }
    }
    SideEffect { if (settled) appearance = requestedAppearance }
    val displayState = transitionState?.takeIf { !settled && it.target.bookUrl != state.target.bookUrl } ?: state
    val loader = koinInject<ImageLoader>()
    val onlyWifi = CoverConfig.loadCoverOnlyWifi
    val seed = rememberImageSeedColor(loader, appearance.coverPath,
        requestKey = listOf(appearance.coverPath, appearance.sourceOrigin, onlyWifi)) {
        setParameter("sourceOrigin", appearance.sourceOrigin)
        setParameter("loadOnlyWifi", onlyWifi)
    }
    PlayerMorphHost(appearance = appearance, playerTheme = rememberThemeOverride(seed), morph = morph,
        visible = visible, awaitCapsuleAnchor = awaitCapsuleAnchor,
        predictiveBackEnabled = predictiveBackEnabled,
        backEnabled = state.activeSheet == null, onDismiss = onDismiss) { collapse ->
        ReadAloudPlayerScreen(displayState, appearance, onIntent, onCollapse = collapse)
    }
}
