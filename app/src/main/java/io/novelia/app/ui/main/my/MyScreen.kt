package io.novelia.app.ui.main.my

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.novelia.app.R
import io.novelia.app.ui.file.FileManageActivity
import io.novelia.app.ui.main.pager.LocalMainPageIndex
import io.novelia.app.ui.main.pager.LocalMainPagerTopBarHost
import io.novelia.app.ui.main.pager.MainPagerPageChromeEffect
import io.novelia.app.ui.theme.adaptiveContentPadding
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.SplicedColumnGroup
import io.novelia.app.ui.widget.components.settingItem.ClickableSettingItem
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.utils.toastOnUi
import org.koin.androidx.compose.koinViewModel


@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MyScreen(
    viewModel: MyViewModel = koinViewModel(),
    onOpenSettings: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToNoveliaLogin: () -> Unit = {},
    onNavigateToForumProfile: () -> Unit = {},
    onNavigateToStrikes: () -> Unit = {},
    onNavigateToBlacklist: () -> Unit = {},
    onNavigateToAllBookmarks: () -> Unit = {},
    onNavigateToDictRules: () -> Unit = {},
    onNavigateToReplaceRules: () -> Unit = {},
    onNavigateToTxtTocRules: () -> Unit = {},
    onNavigate: (PrefClickEvent) -> Unit
) {

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    val pagerTopBarHost = LocalMainPagerTopBarHost.current
    val mainPageIndex = LocalMainPageIndex.current
    if (pagerTopBarHost != null) {
        MainPagerPageChromeEffect(
            host = pagerTopBarHost,
            pageIndex = mainPageIndex,
            subtitle = null,
            actions = {},
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.refreshNoveliaAccount()
        }
    }

    AppScaffold(
        modifier = if (pagerTopBarHost != null) {
            Modifier
        } else {
            Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
        },
        contentWindowInsets = if (pagerTopBarHost != null) {
            WindowInsets(0)
        } else {
            WindowInsets.systemBars
                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
        },
        topBar = {
            if (pagerTopBarHost == null) {
                GlassMediumFlexibleTopAppBar(
                    title = stringResource(R.string.my),
                    scrollBehavior = scrollBehavior
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize(),
            contentPadding = adaptiveContentPadding(
                top = padding.calculateTopPadding(),
                bottom = 120.dp,
            ),
        ) {
            item(key = "my-account") {
                SplicedColumnGroup(
                    title = stringResource(R.string.my_account_segment),
                ) {
                    if (uiState.isNoveliaSignedIn) {
                        ClickableSettingItem(
                            title = uiState.noveliaUsername?.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.my_account_signed_in),
                            imageVector = Icons.Default.AccountCircle,
                            onClick = onNavigateToNoveliaLogin,
                        )
                        ClickableSettingItem(
                            title = stringResource(R.string.forum_my_profile),
                            imageVector = Icons.Default.Person,
                            onClick = onNavigateToForumProfile,
                        )
                        ClickableSettingItem(
                            title = stringResource(
                                if (uiState.hasUnreadStrikes) R.string.forum_strikes_unread_title
                                else R.string.forum_strikes_title,
                            ),
                            imageVector = Icons.Default.ReportProblem,
                            onClick = onNavigateToStrikes,
                        )
                        ClickableSettingItem(
                            title = stringResource(R.string.forum_blacklist_title),
                            imageVector = Icons.Default.Block,
                            onClick = onNavigateToBlacklist,
                        )
                        ClickableSettingItem(
                            title = stringResource(R.string.my_account_logout),
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            onClick = {
                                viewModel.onEvent(PrefClickEvent.LogoutNovelia)
                                context.toastOnUi(context.getString(R.string.my_account_logout_toast))
                            },
                        )
                    } else {
                        ClickableSettingItem(
                            title = stringResource(R.string.my_account_login_register),
                            imageVector = Icons.Default.AccountCircle,
                            onClick = onNavigateToNoveliaLogin,
                        )
                    }
                }
            }

            item(key = "reading-shortcuts") {
                SplicedColumnGroup(
                    title = stringResource(R.string.novelia_reading_shortcuts),
                ) {
                    ClickableSettingItem(
                        title = stringResource(R.string.read_record),
                        imageVector = Icons.Default.History,
                        onClick = { onNavigate(PrefClickEvent.OpenReadRecord) },
                    )
                    ClickableSettingItem(
                        title = stringResource(R.string.cache_management),
                        imageVector = Icons.Default.Download,
                        onClick = { onNavigate(PrefClickEvent.OpenBookCacheManage) },
                    )
                }
            }

            item(key = "rules") {
                SplicedColumnGroup(
                    title = stringResource(R.string.rule_segment),
                ) {
                    ClickableSettingItem(
                        title = stringResource(R.string.replace_purify),
                        imageVector = Icons.Default.FindReplace,
                        onClick = onNavigateToReplaceRules
                    )
                    ClickableSettingItem(
                        title = stringResource(R.string.txt_toc_rule),
                        imageVector = Icons.AutoMirrored.Filled.Rule,
                        onClick = onNavigateToTxtTocRules
                    )
                    ClickableSettingItem(
                        title = stringResource(R.string.dict_rule),
                        imageVector = Icons.AutoMirrored.Filled.LibraryBooks,
                        onClick = onNavigateToDictRules
                    )
                    ClickableSettingItem(
                        title = stringResource(R.string.highlight_tag_config),
                        imageVector = Icons.Default.Sell,
                        onClick = { onNavigate(PrefClickEvent.OpenHighlightTagRule) }
                    )
                    ClickableSettingItem(
                        title = stringResource(R.string.tag_dict_setting),
                        imageVector = Icons.Default.Translate,
                        onClick = { onNavigate(PrefClickEvent.OpenTagDict) }
                    )
                }
            }

            item(key = "other") {
                SplicedColumnGroup(
                    title = stringResource(R.string.other)
                ) {
                    ClickableSettingItem(
                        title = stringResource(R.string.ai_chat),
                        imageVector = Icons.Default.AutoAwesome,
                        onClick = onNavigateToChat
                    )
                    ClickableSettingItem(
                        title = stringResource(R.string.setting),
                        imageVector = Icons.Default.Settings,
                        onClick = {
                            onOpenSettings()
                        }
                    )
                    ClickableSettingItem(
                        title = stringResource(R.string.bookmark),
                        imageVector = Icons.Default.Bookmark,
                        onClick = onNavigateToAllBookmarks
                    )
                    ClickableSettingItem(
                        title = stringResource(R.string.file_manage),
                        imageVector = Icons.Default.Folder,
                        onClick = {
                            onNavigate(PrefClickEvent.StartActivity(FileManageActivity::class.java))
                        }
                    )
                    ClickableSettingItem(
                        title = stringResource(R.string.about),
                        imageVector = Icons.Default.Info,
                        onClick = {
                            onNavigate(PrefClickEvent.OpenAbout)
                        }
                    )
                    ClickableSettingItem(
                        title = stringResource(R.string.exit),
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        onClick = {
                            onNavigate(PrefClickEvent.ExitApp)
                        }
                    )
                }
            }
        }
    }
}


