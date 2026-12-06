package io.novelia.app.ui.config.downloadCacheConfig

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.model.CacheBook
import io.novelia.app.ui.theme.adaptiveContentPadding
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.SplicedColumnGroup
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.settingItem.ClickableSettingItem
import io.novelia.app.ui.widget.components.settingItem.InputSettingItem
import io.novelia.app.ui.widget.components.settingItem.SliderSettingItem
import io.novelia.app.ui.widget.components.settingItem.SwitchSettingItem
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadCacheConfigScreen(
    onBackClick: () -> Unit,
    onNavigateToCacheMaintenance: () -> Unit,
    viewModel: DownloadCacheConfigViewModel = koinViewModel()
) {
    val context = LocalContext.current
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()

    var showClearBookCacheDialog by remember { mutableStateOf(false) }
    var showClearSourceCacheDialog by remember { mutableStateOf(false) }
    var showUnfavoritedWenkuDialog by remember { mutableStateOf(false) }
    var showClearCoverCacheDialog by remember { mutableStateOf(false) }
    var showShrinkDbDialog by remember { mutableStateOf(false) }

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.download_cache_config),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    TopBarNavigationButton(onClick = onBackClick)
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = adaptiveContentPadding(
                top = paddingValues.calculateTopPadding(),
                bottom = 120.dp
            )
        ) {
            item {
                SplicedColumnGroup(title = stringResource(R.string.http_cache)) {
                    ClickableSettingItem(
                        title = stringResource(R.string.image_http_cache),
                        description = stringResource(
                            R.string.cache_size_mb,
                            viewModel.coverCacheSize
                        ),
                        onClick = { showClearCoverCacheDialog = true }
                    )
                }

                SplicedColumnGroup(title = stringResource(R.string.download_setting)) {
                    SliderSettingItem(
                        title = stringResource(R.string.threads_num_title),
                        description = stringResource(R.string.threads_num_summary),
                        value = DownloadCacheConfig.threadCount.toFloat(),
                        defaultValue = DownloadCacheConfig.DEFAULT_THREAD_COUNT.toFloat(),
                        valueRange = 1f..256f,
                        onValueChange = { DownloadCacheConfig.threadCount = it.toInt() }
                    )

                    SliderSettingItem(
                        title = stringResource(R.string.cache_book_threads_num_title),
                        description = stringResource(R.string.cache_book_threads_num_summary) +
                            "\n" + stringResource(R.string.restart_to_apply),
                        value = DownloadCacheConfig.cacheBookThreadCount
                            .coerceIn(1, CacheBook.maxDownloadConcurrency)
                            .toFloat(),
                        defaultValue = DownloadCacheConfig.DEFAULT_CACHE_BOOK_THREAD_COUNT.toFloat(),
                        valueRange = 1f..CacheBook.maxDownloadConcurrency.toFloat(),
                        onValueChange = {
                            DownloadCacheConfig.cacheBookThreadCount =
                                it.toInt().coerceIn(1, CacheBook.maxDownloadConcurrency)
                        }
                    )

                    SliderSettingItem(
                        title = stringResource(R.string.pre_download),
                        description = stringResource(
                            R.string.pre_download_s,
                            DownloadCacheConfig.preDownloadNum
                        ),
                        value = DownloadCacheConfig.preDownloadNum.toFloat(),
                        defaultValue = DownloadCacheConfig.DEFAULT_PRE_DOWNLOAD_NUM.toFloat(),
                        valueRange = 0f..100f,
                        onValueChange = { DownloadCacheConfig.preDownloadNum = it.toInt() }
                    )
                }

                SplicedColumnGroup(title = stringResource(R.string.image_cache)) {
                    SliderSettingItem(
                        title = stringResource(R.string.bitmap_cache_size),
                        description = stringResource(
                            R.string.bitmap_cache_size_summary,
                            DownloadCacheConfig.bitmapCacheSize
                        ),
                        value = DownloadCacheConfig.bitmapCacheSize.toFloat(),
                        defaultValue = DownloadCacheConfig.DEFAULT_BITMAP_CACHE_SIZE.toFloat(),
                        valueRange = 1f..2047f,
                        onValueChange = {
                            viewModel.updateBitmapCacheSize(it.toInt())
                        }
                    )

                    SliderSettingItem(
                        title = stringResource(R.string.image_retain_number),
                        description = stringResource(
                            R.string.image_retain_number_summary,
                            DownloadCacheConfig.imageRetainNum
                        ),
                        value = DownloadCacheConfig.imageRetainNum.toFloat(),
                        defaultValue = DownloadCacheConfig.DEFAULT_IMAGE_RETAIN_NUM.toFloat(),
                        valueRange = 0f..100f,
                        onValueChange = { DownloadCacheConfig.imageRetainNum = it.toInt() }
                    )
                }

                SplicedColumnGroup(title = stringResource(R.string.network)) {
                    InputSettingItem(
                        title = stringResource(R.string.user_agent),
                        value = DownloadCacheConfig.userAgent,
                        onConfirm = { viewModel.saveUserAgent(it) }
                    )

                    SwitchSettingItem(
                        title = "Cronet",
                        description = stringResource(R.string.pref_cronet_summary) +
                            "\n" + stringResource(R.string.restart_to_apply),
                        checked = DownloadCacheConfig.cronetEnable,
                        onCheckedChange = { DownloadCacheConfig.cronetEnable = it }
                    )
                }

                SplicedColumnGroup(title = stringResource(R.string.other_setting)) {
                    ClickableSettingItem(
                        title = stringResource(R.string.cache_maintenance_title),
                        description = stringResource(R.string.cache_maintenance_summary),
                        onClick = onNavigateToCacheMaintenance
                    )

                    ClickableSettingItem(
                        title = stringResource(R.string.clear_cache),
                        description = stringResource(R.string.clear_cache_summary),
                        onClick = { showClearBookCacheDialog = true }
                    )

                    ClickableSettingItem(
                        title = stringResource(R.string.clear_source_cache),
                        description = stringResource(R.string.clear_source_cache_summary),
                        onClick = { showClearSourceCacheDialog = true }
                    )

                    ClickableSettingItem(
                        title = stringResource(R.string.clear_unfavorited_wenku),
                        description = stringResource(R.string.clear_unfavorited_wenku_summary),
                        onClick = { showUnfavoritedWenkuDialog = true }
                    )

                    ClickableSettingItem(
                        title = stringResource(R.string.shrink_database),
                        description = stringResource(R.string.shrink_database_summary),
                        onClick = { showShrinkDbDialog = true }
                    )
                }
            }
        }

        AppAlertDialog(
            show = showClearBookCacheDialog,
            onDismissRequest = { showClearBookCacheDialog = false },
            title = stringResource(R.string.clear_cache),
            text = stringResource(R.string.clear_cache_summary),
            onConfirm = {
                viewModel.clearBookCache(context)
                showClearBookCacheDialog = false
            },
            onDismiss = { showClearBookCacheDialog = false }
        )

        AppAlertDialog(
            show = showClearSourceCacheDialog,
            onDismissRequest = { showClearSourceCacheDialog = false },
            title = stringResource(R.string.clear_source_cache),
            text = stringResource(R.string.clear_source_cache_confirm),
            onConfirm = {
                viewModel.clearSourceCache(context)
                showClearSourceCacheDialog = false
            },
            onDismiss = { showClearSourceCacheDialog = false }
        )

        AppAlertDialog(
            show = showClearCoverCacheDialog,
            onDismissRequest = { showClearCoverCacheDialog = false },
            title = stringResource(R.string.image_http_cache),
            text = stringResource(R.string.sure_del),
            onConfirm = {
                viewModel.clearCoverCache(context)
                showClearCoverCacheDialog = false
            },
            onDismiss = { showClearCoverCacheDialog = false }
        )

        AppAlertDialog(
            show = showUnfavoritedWenkuDialog,
            onDismissRequest = { showUnfavoritedWenkuDialog = false },
            title = stringResource(R.string.clear_unfavorited_wenku),
            text = stringResource(R.string.clear_unfavorited_wenku_summary),
            onConfirm = {
                viewModel.clearUnfavoritedWenku(context)
                showUnfavoritedWenkuDialog = false
            },
            onDismiss = { showUnfavoritedWenkuDialog = false }
        )

        AppAlertDialog(
            show = showShrinkDbDialog,
            onDismissRequest = { showShrinkDbDialog = false },
            title = stringResource(R.string.shrink_database),
            text = stringResource(R.string.sure),
            onConfirm = {
                viewModel.shrinkDatabase()
                showShrinkDbDialog = false
            },
            onDismiss = { showShrinkDbDialog = false }
        )
    }
}

