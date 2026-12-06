package io.novelia.app.ui.book.readaloud

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.domain.gateway.PlaybackCapsuleGateway
import io.novelia.app.domain.gateway.ReadAloudCapsuleSettingsGateway
import io.novelia.app.domain.model.PlaybackCapsuleState
import io.novelia.app.ui.book.read.ReadAloudCapsule
import io.novelia.app.ui.book.readaloud.morph.LocalReadAloudMorph
import io.novelia.app.ui.book.readaloud.morph.ReadAloudMorphState
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** The non-home capsule shares the same window/root coordinates as the morph host. */
@Composable
fun ReadAloudShellHost(
    enabled: Boolean,
    obscured: Boolean,
    morph: ReadAloudMorphState,
    anchorPreview: PlaybackCapsuleState?,
    onOpenPlayer: (PlaybackCapsuleState) -> Unit,
    settingsGateway: ReadAloudCapsuleSettingsGateway = koinInject(),
    playbackGateway: PlaybackCapsuleGateway = koinInject(),
) {
    val settings by settingsGateway.settings.collectAsStateWithLifecycle(settingsGateway.currentSettings)
    val playback by playbackGateway.state.collectAsStateWithLifecycle()
    val state = playback.takeIf { it.source != null } ?: anchorPreview
    val scope = rememberCoroutineScope()
    if (!enabled || !settings.showReadAloudCapsule || state == null) return
    val previewOnly = playback.source == null
    CompositionLocalProvider(LocalReadAloudMorph provides morph) {
        Box(Modifier.then(if (obscured || previewOnly) Modifier.clearAndSetSemantics { } else Modifier)
            .graphicsLayer { if (previewOnly) alpha = 0f }) {
            ReadAloudCapsule(bookName = state.bookName, author = state.author, coverPath = state.coverPath,
                sourceOrigin = state.sourceOrigin, isPaused = state.isPaused, progress = state.progress,
                offsetXDp = settings.capsuleOffsetX, offsetYDp = settings.capsuleOffsetY,
                autoCollapse = settings.capsuleAutoCollapse,
                onPositionChanged = { x, y -> scope.launch {
                    settingsGateway.update { it.copy(capsuleOffsetX = x, capsuleOffsetY = y) }
                } },
                onTogglePause = { if (!previewOnly) state.source?.let(playbackGateway::togglePause) },
                onStop = { if (!previewOnly) state.source?.let(playbackGateway::stop) },
                onOpenPlayer = { if (!previewOnly) onOpenPlayer(state) })
        }
    }
}
