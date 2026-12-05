package io.novelia.app.ui.book.readaloud.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import io.novelia.app.R
import io.novelia.app.constant.ReadAloudBgMode
import io.novelia.app.constant.Status
import io.novelia.app.domain.model.readaloud.ReadAloudSpeedLimit
import io.novelia.app.core.ui.player.PlayerMorphAppearance
import io.novelia.app.core.ui.player.PlayerMorphCover
import io.novelia.app.core.ui.player.TrackPlayerMorphCoverPage
import io.novelia.app.ui.theme.hazeStyle.HazeLegado
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.button.series.MediumTonalButton
import io.novelia.app.ui.widget.components.card.TextCard
import io.novelia.app.ui.widget.components.player.AnimatedPlayPauseButton
import io.novelia.app.ui.widget.components.player.PlayerBackground
import io.novelia.app.ui.widget.components.player.PlayerProgressSlider
import io.novelia.app.ui.widget.components.player.PlayerTocPage
import io.novelia.app.ui.widget.components.text.AppText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ReadAloudPlayerScreen(
    state: ReadAloudPlayerUiState,
    appearance: PlayerMorphAppearance,
    onIntent: (ReadAloudPlayerIntent) -> Unit,
    onCollapse: () -> Unit,
) {
    val pager = rememberPagerState(initialPage = 1, pageCount = { 3 })
    TrackPlayerMorphCoverPage(pager)
    var textScrolling by remember { mutableStateOf(false) }
    val haze = remember { HazeState() }
    val hazeEnabled = state.bgMode != ReadAloudBgMode.Solid && state.bgMode != ReadAloudBgMode.Transparent
    val hazeStyle = HazeLegado.ultraThinPlus(containerColor = LegadoTheme.colorScheme.surface)
    val overlay = if (hazeEnabled) Modifier.hazeEffect(state = haze, style = hazeStyle) else Modifier
    val pagePadding = PaddingValues(
        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 88.dp,
        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 224.dp,
    )
    LaunchedEffect(pager.currentPage) { if (pager.currentPage != 2) textScrolling = false }
    AppScaffold(
        alwaysDrawBehindBars = true,
        disableHazeSource = true,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Row(
                Modifier.fillMaxWidth().clip(RectangleShape).then(overlay)
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                    .windowInsetsPadding(WindowInsets.statusBars).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MediumPlainButton(onClick = onCollapse, icon = Icons.Default.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.read_aloud_player_collapse))
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    AppText(state.bookName.ifBlank { stringResource(R.string.read_aloud_player_title) },
                        style = LegadoTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    AppText(state.chapterTitle, style = LegadoTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                MediumPlainButton(onClick = { onIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Settings)) },
                    enabled = state.target.bookUrl.isNotBlank(), icon = Icons.Default.Settings,
                    contentDescription = stringResource(R.string.setting))
            }
        },
        bottomBar = {
            AnimatedVisibility(visible = state.target.bookUrl.isNotBlank() && !textScrolling,
                enter = fadeIn(tween(240)), exit = fadeOut(tween(180))) {
                Column(Modifier.fillMaxWidth().clip(RectangleShape).then(overlay)
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                    .windowInsetsPadding(WindowInsets.navigationBars).padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    key(state.target) {
                        PlayerProgressSlider(
                            value = state.position.toFloat(),
                            valueRange = 0f..(state.chapterLength - 1).coerceAtLeast(1).toFloat(),
                            onValueChange = { onIntent(ReadAloudPlayerIntent.SeekTo(state.target, it.toInt())) },
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        AppText(stringResource(R.string.read_aloud_player_position, state.position), style = LegadoTheme.typography.labelSmall)
                        AppText("${(state.position.toLong() * 100 / state.chapterLength.coerceAtLeast(1)).coerceIn(0, 100)}%",
                            style = LegadoTheme.typography.labelSmall)
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically) {
                        MediumPlainButton(onClick = { onIntent(ReadAloudPlayerIntent.PreviousParagraph(state.target)) },
                            enabled = state.status != Status.STOP, icon = Icons.Default.SkipPrevious,
                            contentDescription = stringResource(R.string.prev_sentence))
                        MediumTonalButton(onClick = { onIntent(ReadAloudPlayerIntent.SelectChapter(state.target, state.target.chapterIndex - 1)) },
                            enabled = state.target.chapterIndex > 0, icon = Icons.Default.FastRewind,
                            contentDescription = stringResource(R.string.previous_chapter))
                        AnimatedPlayPauseButton(isPlaying = state.status == Status.PLAY,
                            isLoading = state.loading && state.status == Status.PLAY,
                            onClick = { onIntent(ReadAloudPlayerIntent.TogglePlay(state.target)) },
                            contentDescription = stringResource(if (state.status == Status.PLAY) R.string.pause else R.string.resume))
                        MediumTonalButton(onClick = { onIntent(ReadAloudPlayerIntent.SelectChapter(state.target, state.target.chapterIndex + 1)) },
                            enabled = state.chapters.lastOrNull()?.index?.let { state.target.chapterIndex < it } == true,
                            icon = Icons.Default.FastForward, contentDescription = stringResource(R.string.next_chapter))
                        MediumPlainButton(onClick = { onIntent(ReadAloudPlayerIntent.NextParagraph(state.target)) },
                            enabled = state.status != Status.STOP, icon = Icons.Default.SkipNext,
                            contentDescription = stringResource(R.string.next_sentence))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MediumPlainButton(onClick = { onIntent(ReadAloudPlayerIntent.Stop(state.target)) }, icon = Icons.Default.Stop,
                            contentDescription = stringResource(R.string.stop))
                        MediumPlainButton(onClick = { onIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Engine)) },
                            text = stringResource(R.string.read_aloud_player_engine))
                        MediumPlainButton(onClick = { onIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Speed)) },
                            icon = Icons.Default.Speed, contentDescription = stringResource(R.string.read_aloud_speed))
                        MediumPlainButton(onClick = { onIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Timer)) },
                            icon = Icons.Default.Timer, contentDescription = stringResource(R.string.set_timer))
                    }
                }
            }
        },
    ) {
        Box(Modifier.fillMaxSize().then(if (hazeEnabled) Modifier.hazeSource(haze) else Modifier)) {
            PlayerBackground(name = appearance.bookName, author = appearance.author, path = appearance.coverPath,
                sourceOrigin = appearance.sourceOrigin, bgMode = appearance.bgMode)
            if (state.target.bookUrl.isBlank()) {
                AppText(stringResource(R.string.read_aloud_player_empty), Modifier.align(Alignment.Center).padding(24.dp),
                    textAlign = TextAlign.Center)
            } else HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                when (page) {
                    0 -> PlayerTocPage(state.chapters, state.target.chapterIndex, state.status != Status.PLAY,
                        onSelect = { onIntent(ReadAloudPlayerIntent.SelectChapter(state.target, it)) }, contentPadding = pagePadding)
                    1 -> CoverPage(state, appearance, pagePadding, onIntent)
                    else -> key(state.target.bookUrl, state.target.chapterIndex) {
                        ChapterTextPage(state, pagePadding, onIntent) { textScrolling = it }
                    }
                }
            }
        }
    }
    ReadAloudPlayerSheets(state, onIntent)
}

@Composable
private fun CoverPage(state: ReadAloudPlayerUiState, appearance: PlayerMorphAppearance,
    contentPadding: PaddingValues, onIntent: (ReadAloudPlayerIntent) -> Unit) {
    // A scrollable cover page also works in landscape / large font configurations.
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding,
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item(contentType = "cover") {
            PlayerMorphCover(appearance, Modifier.fillMaxWidth(0.52f).heightIn(max = 360.dp).aspectRatio(5f / 7f))
        }
        item(contentType = "preview") {
            AnimatedContent(targetState = state.paragraphs.getOrNull(state.paragraphIndex)?.text to
                state.paragraphs.getOrNull(state.paragraphIndex + 1)?.text, label = "readAloudPreview") { (current, next) ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppText(state.error ?: current ?: stringResource(
                        if (state.loading) R.string.read_aloud_player_preparing else R.string.read_aloud_player_no_text),
                        style = LegadoTheme.typography.bodyLarge, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    if (next != null) AppText(next, style = LegadoTheme.typography.bodyMedium,
                        color = LegadoTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        item(contentType = "labels") {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextCard(text = state.engines.firstOrNull { it.value == state.selectedEngine }?.name
                    ?: stringResource(R.string.system_tts),
                    onClick = { onIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Engine)) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val speed = ReadAloudSpeedLimit.clampSliderValue(state.speechRate, state.maxPlaybackSpeed)
                    TextCard(
                        text = if (state.followSystem) {
                            stringResource(R.string.flow_sys)
                        } else {
                            stringResource(R.string.read_aloud_player_rate, (speed + 5) / 10f)
                        },
                        onClick = { onIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Speed)) },
                    )
                    val timer = timerLabel(state)
                    if (timer != null) TextCard(text = timer,
                        onClick = { onIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Timer)) })
                }
            }
        }
    }
}

@Composable
internal fun timerLabel(state: ReadAloudPlayerUiState): String? = when {
    state.finishingChapter -> stringResource(R.string.read_aloud_timer_finishing)
    state.timerChapters > 0 -> stringResource(R.string.read_aloud_timer_chapters, state.timerChapters)
    state.timerMinutes > 0 -> stringResource(R.string.timer_m, state.timerMinutes)
    else -> null
}

@Composable
private fun ChapterTextPage(state: ReadAloudPlayerUiState, padding: PaddingValues,
    onIntent: (ReadAloudPlayerIntent) -> Unit, onUserScroll: (Boolean) -> Unit) {
    val list = rememberLazyListState()
    val dragged by list.interactionSource.collectIsDraggedAsState()
    val currentOnUserScroll by rememberUpdatedState(onUserScroll)
    var userScrolling by remember { mutableStateOf(false) }
    LaunchedEffect(dragged) {
        if (dragged) {
            userScrolling = true
            currentOnUserScroll(true)
        } else if (userScrolling) {
            snapshotFlow { list.isScrollInProgress }.first { !it }
            delay(650)
            userScrolling = false
            currentOnUserScroll(false)
        }
    }
    LaunchedEffect(state.paragraphIndex, state.paragraphs.size) {
        val index = state.paragraphIndex
        if (index !in state.paragraphs.indices || userScrolling || list.isScrollInProgress) return@LaunchedEffect
        snapshotFlow { list.layoutInfo.viewportSize.height }.first { it > 0 }
        val layout = list.layoutInfo
        val distance = (layout.viewportEndOffset - layout.viewportStartOffset) * 0.32f
        val visible = layout.visibleItemsInfo.firstOrNull { it.index == index }
        val scroll = if (visible != null) visible.offset - (layout.viewportStartOffset + distance) else {
            val approach = ((layout.viewportEndOffset - layout.viewportStartOffset) * 0.08f).coerceAtLeast(1f)
            list.scrollToItem(index, -(distance + approach).roundToInt())
            approach
        }
        if (abs(scroll) > 1f) list.animateScrollBy(scroll, tween(520, easing = FastOutSlowInEasing))
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), state = list,
        contentPadding = padding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.paragraphs.isEmpty()) item {
            AppText(state.error ?: stringResource(if (state.loading) R.string.read_aloud_player_preparing else R.string.read_aloud_player_no_text))
        }
        itemsIndexed(state.paragraphs, key = { _, paragraph -> paragraph.position }, contentType = { _, _ -> "paragraph" }) { index, paragraph ->
            val active = index == state.paragraphIndex
            AppText(paragraph.text, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(if (active) LegadoTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else Color.Transparent)
                .clickable { onIntent(ReadAloudPlayerIntent.SeekTo(state.target, paragraph.position)) }.padding(16.dp),
                style = LegadoTheme.typography.bodyLarge,
                color = if (active) LegadoTheme.colorScheme.onPrimaryContainer else LegadoTheme.colorScheme.onSurfaceVariant)
        }
    }
}
