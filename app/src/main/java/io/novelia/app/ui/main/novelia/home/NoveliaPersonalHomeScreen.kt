package io.novelia.app.ui.main.novelia.home

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.data.entities.Book
import io.novelia.app.domain.model.HomeReadingBook
import io.novelia.app.ui.main.home.RecentBookCard
import io.novelia.app.ui.main.home.StatisticCard
import io.novelia.app.ui.main.novelia.bookcard.NoveliaBookCardMapper
import io.novelia.app.ui.main.novelia.bookcard.WebBookCard
import io.novelia.app.ui.main.novelia.bookcard.WenkuBookCard
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.progressIndicator.AppCircularProgressIndicator
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class,
)
@Composable
fun NoveliaPersonalHomeScreen(
    isActive: Boolean = true,
    onOpenBook: (Book) -> Unit = {},
    onOpenBookInfo: (
        name: String,
        author: String,
        bookUrl: String,
        origin: String?,
        coverPath: String?,
        sharedCoverKey: String?,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onNavigateToReadRecord: () -> Unit = {},
    onNavigateToReadRecordOverview: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: NoveliaHomeViewModel = koinViewModel(),
) {
    val state = viewModel.uiState.collectAsStateWithLifecycle().value
    val context = LocalContext.current
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()

    LaunchedEffect(viewModel) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is NoveliaHomeEffect.ShowToast -> context.toastOnUi(effect.message)
                is NoveliaHomeEffect.OpenBook -> onOpenBook(effect.book)
                is NoveliaHomeEffect.OpenBookInfo -> onOpenBookInfo(
                    effect.name,
                    effect.author,
                    effect.bookUrl,
                    effect.origin,
                    effect.coverPath,
                    "home_added_${effect.bookUrl}",
                )
                NoveliaHomeEffect.OpenReadRecord -> onNavigateToReadRecord()
                NoveliaHomeEffect.OpenReadRecordOverview -> onNavigateToReadRecordOverview()
            }
        }
    }

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.systemBars
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.home),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    top = contentPadding.calculateTopPadding() + 8.dp,
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 120.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ContinueSection(
                state = state,
                onOpenBook = { url -> viewModel.onIntent(NoveliaHomeIntent.OpenBook(url)) },
                onRetry = { viewModel.onIntent(NoveliaHomeIntent.Refresh) },
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
            )
            StatisticsSection(
                state = state,
                onOpenReadRecord = { viewModel.onIntent(NoveliaHomeIntent.OpenReadRecord) },
                onOpenOverview = { viewModel.onIntent(NoveliaHomeIntent.OpenReadRecordOverview) },
                onRetry = { viewModel.onIntent(NoveliaHomeIntent.Refresh) },
            )
            AddedSection(
                state = state,
                onOpenInfo = { url -> viewModel.onIntent(NoveliaHomeIntent.OpenBookInfo(url)) },
                onRetry = { viewModel.onIntent(NoveliaHomeIntent.Refresh) },
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun ContinueSection(
    state: NoveliaHomeUiState,
    onOpenBook: (String) -> Unit,
    onRetry: () -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    when {
        state.continueLoading -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle(stringResource(R.string.ui_home_continue_reading))
                SectionLoading()
            }
        }
        state.continueError != null -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle(stringResource(R.string.ui_home_continue_reading))
                SectionError(message = state.continueError, onRetry = onRetry)
            }
        }
        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle(stringResource(R.string.ui_home_continue_reading))
                    RecentBookCard(
                        book = state.continueHero?.toRecentUi(),
                        onClick = { state.continueHero?.bookUrl?.let(onOpenBook) },
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        showHeader = false,
                        sharedCoverKeyPrefix = "home_continue_",
                    )
                }
                HomeKindSection(
                    title = stringResource(R.string.home_continue_network),
                    books = state.continueWeb,
                ) { book ->
                    WebBookCard(
                        item = NoveliaBookCardMapper.webFromShelfItem(book.toShelfItem()),
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        sharedCardKey = book.bookUrl?.let { "home_continue_$it" },
                        onClick = { book.bookUrl?.let(onOpenBook) },
                    )
                }
                HomeKindSection(
                    title = stringResource(R.string.home_continue_wenku),
                    books = state.continueWenku,
                ) { book ->
                    WenkuBookCard(
                        item = NoveliaBookCardMapper.wenkuFromShelfItem(book.toShelfItem()),
                        isGrid = false,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        sharedCoverKey = book.bookUrl?.let { "home_continue_$it" },
                        onClick = { book.bookUrl?.let(onOpenBook) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StatisticsSection(
    state: NoveliaHomeUiState,
    onOpenReadRecord: () -> Unit,
    onOpenOverview: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.ui_home_reading_stats))
        when {
            state.statisticsLoading -> SectionLoading()
            state.statisticsError != null -> {
                SectionError(message = state.statisticsError, onRetry = onRetry)
            }
            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatisticCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Leaderboard,
                        title = stringResource(R.string.home_total_read_books),
                        value = state.totalReadBooks.toString(),
                        unit = stringResource(R.string.unit_books),
                        onClick = onOpenReadRecord,
                    )
                    StatisticCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.AccessTime,
                        title = stringResource(R.string.home_total_reading_time),
                        value = String.format("%.1f", state.totalReadTimeMillis / 3_600_000.0),
                        unit = stringResource(R.string.unit_hours),
                        onClick = onOpenOverview,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun AddedSection(
    state: NoveliaHomeUiState,
    onOpenInfo: (String) -> Unit,
    onRetry: () -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    when {
        state.addedLoading -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle(stringResource(R.string.ui_home_recently_added))
                SectionLoading()
            }
        }
        state.addedError != null -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle(stringResource(R.string.ui_home_recently_added))
                SectionError(message = state.addedError, onRetry = onRetry)
            }
        }
        state.addedWeb.isEmpty() && state.addedWenku.isEmpty() -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle(stringResource(R.string.ui_home_recently_added))
                    SectionError(message = stringResource(R.string.home_bookshelf_empty))
            }
        }
        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                HomeKindSection(
                    title = stringResource(R.string.home_recent_network),
                    books = state.addedWeb,
                ) { book ->
                    WebBookCard(
                        item = NoveliaBookCardMapper.webFromShelfItem(book.toShelfItem()),
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        sharedCardKey = book.bookUrl?.let { "home_added_$it" },
                        onClick = { book.bookUrl?.let(onOpenInfo) },
                    )
                }
                HomeKindSection(
                    title = stringResource(R.string.home_recent_wenku),
                    books = state.addedWenku,
                ) { book ->
                    WenkuBookCard(
                        item = NoveliaBookCardMapper.wenkuFromShelfItem(book.toShelfItem()),
                        isGrid = false,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        sharedCoverKey = book.bookUrl?.let { "home_added_$it" },
                        onClick = { book.bookUrl?.let(onOpenInfo) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeKindSection(
    title: String,
    books: List<HomeReadingBook>,
    itemContent: @Composable (HomeReadingBook) -> Unit,
) {
    if (books.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(title)
        books.forEach { itemContent(it) }
    }
}

@Composable
private fun SectionTitle(title: String) {
    AppText(
        text = title,
        style = LegadoTheme.typography.titleSmallEmphasized,
    )
}

@Composable
private fun SectionLoading() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppCircularProgressIndicator(modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SectionError(
    message: String,
    onRetry: (() -> Unit)? = null,
) {
    EmptyMessage(
        message = message,
        faceTextSize = 24.sp,
        buttonText = onRetry?.let { stringResource(R.string.reload) },
        buttonImageVector = Icons.Default.Refresh,
        onButtonClick = onRetry,
    )
}
