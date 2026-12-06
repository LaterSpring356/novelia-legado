package io.novelia.app.ui.book.audio

import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.ImageLoader
import io.novelia.app.core.ui.player.PlayerMorphAppearance
import io.novelia.app.core.ui.player.PlayerMorphHost
import io.novelia.app.model.AudioPlay
import io.novelia.app.service.AudioPlayService
import io.novelia.app.ui.book.readaloud.morph.ReadAloudMorphState
import io.novelia.app.ui.config.coverConfig.CoverConfig
import io.novelia.app.ui.main.MainActivity
import io.novelia.app.ui.theme.rememberImageSeedColor
import io.novelia.app.ui.theme.rememberThemeOverride
import io.novelia.app.utils.sendToClip
import io.novelia.app.utils.toastOnUi
import org.koin.compose.koinInject
import org.koin.androidx.compose.koinViewModel

/** 有声书与朗读共用同窗口 morph 宿主；播放服务继续由 AudioPlayService 持有。 */
@Composable
fun AudioPlayerMorphHost(
    bookUrl: String,
    inBookshelf: Boolean,
    morph: ReadAloudMorphState,
    visible: Boolean,
    awaitCapsuleAnchor: Boolean,
    predictiveBackEnabled: Boolean,
    onDismiss: () -> Unit,
) {
    if (bookUrl.isBlank()) return
    val context = LocalContext.current
    val playerStoreOwner = remember(bookUrl) {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(playerStoreOwner) {
        onDispose { playerStoreOwner.viewModelStore.clear() }
    }
    val viewModel: AudioPlayViewModel = koinViewModel(
        key = "AudioPlay:$bookUrl",
        viewModelStoreOwner = playerStoreOwner,
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val callbackContext = remember(context, viewModel) {
        object : ContextWrapper(context), AudioPlay.CallBack {
            override fun upLoading(loading: Boolean) = viewModel.onLoadingChanged(loading)
            override fun upLyric(lyric: String?) = viewModel.onLyricChanged()
            override fun upLyricP(position: Int) = Unit
        }
    }
    DisposableEffect(viewModel, callbackContext) {
        AudioPlay.register(callbackContext)
        onDispose { AudioPlay.unregister(callbackContext) }
    }
    LaunchedEffect(bookUrl, inBookshelf, viewModel) {
        viewModel.onIntent(AudioPlayIntent.Init(bookUrl, inBookshelf))
    }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                AudioPlayEffect.Finish -> {
                    morph.animateTo(0f)
                    onDismiss()
                }
                is AudioPlayEffect.ShowToast -> context.toastOnUi(effect.message)
                AudioPlayEffect.CopyPlayUrl -> context.sendToClip(AudioPlayService.url)
                is AudioPlayEffect.OpenBookReader -> {
                    context.startActivity(
                        MainActivity.createReadBookIntent(context, effect.bookUrl)
                    )
                    onDismiss()
                }
            }
        }
    }
    val appearance = PlayerMorphAppearance(
        state.bookName,
        state.author,
        state.coverPath,
        state.sourceOrigin,
        state.bgMode,
    )
    val loader = koinInject<ImageLoader>()
    val onlyWifi = CoverConfig.loadCoverOnlyWifi
    val seed = rememberImageSeedColor(
        loader,
        appearance.coverPath,
        requestKey = listOf(appearance.coverPath, appearance.sourceOrigin, onlyWifi),
    ) {
        setParameter("sourceOrigin", appearance.sourceOrigin)
        setParameter("loadOnlyWifi", onlyWifi)
    }
    PlayerMorphHost(
        appearance = appearance,
        playerTheme = rememberThemeOverride(seed),
        morph = morph,
        visible = visible,
        awaitCapsuleAnchor = awaitCapsuleAnchor,
        predictiveBackEnabled = predictiveBackEnabled,
        backEnabled = state.activeSheet == null,
        onDismiss = onDismiss,
    ) { collapse ->
        AudioPlayScreenContent(
            state = state,
            onIntent = viewModel::onIntent,
            onBack = collapse,
        )
    }
}
