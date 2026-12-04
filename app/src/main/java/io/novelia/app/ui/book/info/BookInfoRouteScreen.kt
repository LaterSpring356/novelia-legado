package io.novelia.app.ui.book.info

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.novelia.app.ui.main.MainActivity
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.help.book.isAudio
import io.novelia.app.ui.book.info.comment.WebNovelCommentEffect
import io.novelia.app.ui.book.info.comment.WebNovelCommentIntent
import io.novelia.app.ui.book.info.comment.WebNovelCommentViewModel
import io.novelia.app.ui.config.otherConfig.OtherConfig
import io.novelia.app.ui.file.HandleFileContract
import io.novelia.app.ui.widget.components.privacy.PrivateReadGate
import io.novelia.app.utils.openFileUri
import io.novelia.app.utils.sendToClip
import io.novelia.app.utils.startActivity
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun BookInfoRouteScreen(
    bookUrl: String,
    name: String? = null,
    author: String? = null,
    origin: String? = null,
    coverPath: String? = null,
    viewModel: BookInfoViewModel,
    isTabletLayout: Boolean = false,
    onBack: () -> Unit,
    onFinish: (resultCode: Int?, afterTransition: Boolean) -> Unit,
    onOpenSearch: (key: String, section: io.novelia.app.ui.main.novelia.discover.DiscoverSection?) -> Unit,
    onOpenToc: (bookUrl: String) -> Unit,
    onOpenBookInfoEdit: (bookUrl: String) -> Unit,
    onOpenReader: (bookUrl: String, inBookshelf: Boolean, chapterChanged: Boolean) -> Unit = { _, _, _ -> },
    onNavigateToBookInfo: (name: String?, author: String?, bookUrl: String, origin: String?, coverPath: String?) -> Unit = { _, _, _, _, _ -> },
    onRequireLogin: (returnTarget: String) -> Unit = {},
    /** 私密书未设密码时引导去设置页（上游 7b1e90e02a） */
    onNavigateToPrivateSettings: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    sharedCoverKey: String? = null,
) {
    val context = LocalContext.current
    val activity = context as AppCompatActivity
    val lifecycleOwner = LocalLifecycleOwner.current

    val localBookTreeSelect = rememberLauncherForActivityResult(HandleFileContract()) {
        it.uri?.let { treeUri ->
            OtherConfig.defaultBookTreeUri = treeUri.toString()
        }
    }
    LaunchedEffect(bookUrl, name, author, origin, coverPath, viewModel) {
        viewModel.initData(
            bookUrl = bookUrl,
            name = name,
            author = author,
            origin = origin,
            coverPath = coverPath
        )
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshShelfState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(viewModel, activity) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is BookInfoEffect.Finish -> {
                    onFinish(effect.resultCode, effect.afterTransition)
                }

                is BookInfoEffect.OpenBookInfoEdit -> onOpenBookInfoEdit(effect.bookUrl)

                is BookInfoEffect.OpenReader -> {
                    if (effect.book.isAudio) {
                        activity.startActivity(
                            MainActivity.createAudioPlayIntent(
                                activity,
                                effect.book.bookUrl,
                                effect.inBookshelf,
                            )
                        )
                    } else {
                        onOpenReader(
                            effect.book.bookUrl,
                            effect.inBookshelf,
                            effect.chapterChanged,
                        )
                    }
                }

                is BookInfoEffect.OpenToc -> onOpenToc(effect.bookUrl)

                BookInfoEffect.OpenSelectBooksDir -> localBookTreeSelect.launch {
                    title = activity.getString(R.string.select_book_folder)
                }

                is BookInfoEffect.OpenFile -> activity.openFileUri(effect.uri, effect.mimeType)
                is BookInfoEffect.PerformAction -> {
                    performAction(activity, effect, viewModel, onOpenSearch)
                }

                is BookInfoEffect.NavigateToBookInfo -> {
                    onNavigateToBookInfo(effect.name, effect.author, effect.bookUrl, effect.origin, effect.coverPath)
                }

                is BookInfoEffect.RequireLogin -> {
                    context.toastOnUi(R.string.ui_msg_sign_in_required)
                    onRequireLogin(effect.returnTarget)
                }

                is BookInfoEffect.OpenSearch -> {
                    onOpenSearch(effect.key, effect.section)
                }
            }
        }
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val commentViewModel: WebNovelCommentViewModel = koinViewModel(key = bookUrl)
    val commentState by commentViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.book?.bookUrl, state.book?.origin, state.isTocLoading) {
        val book = state.book ?: return@LaunchedEffect
        if (!NoveliaBookMirror.isCloudOrigin(book.origin)) return@LaunchedEffect
        // Wait until book-info/toc finishes. Placeholder frames keep isTocLoading=true for Novelia.
        if (state.isTocLoading) return@LaunchedEffect
        val site = when (book.origin) {
            NoveliaBookMirror.ORIGIN_WEB -> {
                val (providerId, novelId) = NoveliaBookMirror.parseWebBookUrl(book.bookUrl)
                    ?: return@LaunchedEffect
                NoveliaBookMirror.webCommentSite(providerId, novelId)
            }
            NoveliaBookMirror.ORIGIN_WENKU -> {
                val novelId = NoveliaBookMirror.parseWenkuBookUrl(book.bookUrl)
                    ?: return@LaunchedEffect
                NoveliaBookMirror.wenkuCommentSite(novelId)
            }
            else -> return@LaunchedEffect
        }
        commentViewModel.onIntent(WebNovelCommentIntent.Load(site))
    }

    LaunchedEffect(commentViewModel) {
        commentViewModel.effects.collectLatest { effect ->
            when (effect) {
                is WebNovelCommentEffect.ShowToast -> context.toastOnUi(effect.message)
                is WebNovelCommentEffect.ShowToastRes -> context.toastOnUi(effect.messageRes)
                is WebNovelCommentEffect.RequireLogin -> {
                    context.toastOnUi(R.string.ui_msg_sign_in_required)
                    onRequireLogin(effect.returnTarget)
                }
            }
        }
    }

    // 私密闸门（上游 7b1e90e02a）：私密书未获准时详情内容根本不组合。
    // 锁定态为上游同款视觉——模糊封面背景 + 居中锁卡（正文数据仍不进 Composition）。
    PrivateReadGate(
        bookUrl = bookUrl,
        onExit = onBack,
        onOpenLocalPasswordSettings = onNavigateToPrivateSettings,
        lockedCoverPath = coverPath,
    ) {
        BookInfoScreen(
            state = state,
            onIntent = viewModel::onIntent,
            onBack = onBack,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            sharedCoverKey = sharedCoverKey,
            coverPathHint = coverPath,
            originHint = origin,
            // 云源书即挂评论区（按 origin 判定而非详情是否就绪）：文库书详情拉取
            // 失败时若挂在 isNoveliaCloudDetail 上，评论区会整段消失、无错误无重试
            commentState = state.book
                ?.takeIf { NoveliaBookMirror.isCloudOrigin(it.origin) }
                ?.let { commentState },
            onCommentIntent = commentViewModel::onIntent,
            isTabletLayout = isTabletLayout,
            onOpenCopy = { copy ->
                onNavigateToBookInfo(
                    copy.name,
                    copy.author,
                    copy.bookUrl,
                    copy.origin,
                    copy.displayCover,
                )
            },
        )
    }
}

private fun performAction(
    activity: AppCompatActivity,
    effect: BookInfoEffect.PerformAction,
    viewModel: BookInfoViewModel,
    onOpenSearch: (key: String, section: io.novelia.app.ui.main.novelia.discover.DiscoverSection?) -> Unit,
) {
    when (val action = effect.action) {
        is BookInfoAction.Search -> {
            onOpenSearch(action.keyword, action.section)
        }

        is BookInfoAction.ShareText -> {
            val intent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_TEXT, action.text)
                type = "text/plain"
            }
            activity.startActivity(Intent.createChooser(intent, action.chooserTitle))
        }

        is BookInfoAction.CopyText -> {
            activity.sendToClip(action.text)
        }

        BookInfoAction.ClearCache -> {
            viewModel.clearCache()
        }
    }
}
