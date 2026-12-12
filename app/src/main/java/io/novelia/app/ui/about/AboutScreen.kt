package io.novelia.app.ui.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.novelia.app.R
import io.novelia.app.constant.AppConst.appInfo
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.button.AppIconButton
import io.novelia.app.ui.widget.components.SettingItemWithDivider
import io.novelia.app.ui.widget.components.SplicedColumnGroup
import io.novelia.app.ui.widget.components.card.TextCard
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.log.CrashLogSheet
import io.novelia.app.ui.widget.components.settingItem.SettingItem
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutScreen(
    state: AboutUiState,
    onIntent: (AboutIntent) -> Unit,
    onOpenLicenses: () -> Unit = {},
    onBack: () -> Unit = {},
    versionName: String = appInfo.versionName,
) {
    if (ThemeResolver.isMiuixEngine(LegadoTheme.composeEngine)) {
        MiuixAboutScreen(
            state = state,
            onIntent = onIntent,
            onOpenLicenses = onOpenLicenses,
            onBack = onBack,
            versionName = versionName,
        )
    } else {
        MaterialAboutScreen(
            state = state,
            onIntent = onIntent,
            onOpenLicenses = onOpenLicenses,
            onBack = onBack,
            versionName = versionName,
        )
    }

    AboutOverlays(state = state, onIntent = onIntent)
}

@Composable
internal fun AboutAppIcon(
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(
            if (LegadoTheme.isDark) R.drawable.ic_launcher else R.drawable.ic_launcher_white,
        ),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}

@Composable
internal fun AboutHeaderActions(
    onIntent: (AboutIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sourceCodeDescription = stringResource(R.string.about_source_code)
    val releaseDescription = stringResource(R.string.about_release_page)
    val checkUpdateDescription = stringResource(R.string.check_update)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconButton(
            onClick = { onIntent(AboutIntent.OpenSourceCode) },
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(),
            miuixBackgroundColor = LegadoTheme.colorScheme.surfaceContainer,
            miuixCornerRadius = 16.dp,
            miuixMinHeight = 48.dp,
            miuixMinWidth = 48.dp,
        ) {
            AppIcon(
                painter = painterResource(R.drawable.ic_github),
                contentDescription = sourceCodeDescription,
                modifier = Modifier.size(22.dp),
            )
        }
        AppIconButton(
            onClick = { onIntent(AboutIntent.OpenRelease) },
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(),
            miuixBackgroundColor = LegadoTheme.colorScheme.surfaceContainer,
            miuixCornerRadius = 16.dp,
            miuixMinHeight = 48.dp,
            miuixMinWidth = 48.dp,
        ) {
            AppIcon(
                painter = painterResource(R.drawable.ic_web_outline),
                contentDescription = releaseDescription,
                modifier = Modifier.size(22.dp),
            )
        }
        AppIconButton(
            onClick = { onIntent(AboutIntent.CheckUpdate) },
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(),
            miuixBackgroundColor = LegadoTheme.colorScheme.surfaceContainer,
            miuixCornerRadius = 16.dp,
            miuixMinHeight = 48.dp,
            miuixMinWidth = 48.dp,
        ) {
            AppIcon(
                painter = painterResource(R.drawable.ic_import),
                contentDescription = checkUpdateDescription,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MaterialAboutScreen(
    state: AboutUiState,
    onIntent: (AboutIntent) -> Unit,
    onOpenLicenses: () -> Unit,
    onBack: () -> Unit,
    versionName: String,
) {
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    val licenseTitle = stringResource(R.string.about_license_title)
    val noticeTitle = stringResource(R.string.about_notice_title)
    val disclaimerTitle = stringResource(R.string.about_disclaimer_title)
    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.about),
                navigationIcon = {
                    TopBarNavigationButton(onClick = onBack)
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            AboutAppIcon(
                modifier = Modifier
                    .size(96.dp)
                    .align(Alignment.CenterHorizontally)
            )
            AppText(
                text = stringResource(R.string.app_name),
                style = LegadoTheme.typography.bodyLarge,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            )
            TextCard(
                text = versionName,
                cornerRadius = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth(Alignment.CenterHorizontally)
                    .padding(vertical = 4.dp)
            )
            AppText(
                text = stringResource(R.string.about_description),
                style = LegadoTheme.typography.bodyLarge,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            )
            AboutHeaderActions(onIntent = onIntent)

            SplicedColumnGroup(
                modifier = Modifier.padding(horizontal = 16.dp),
                title = ""
            ) {
                if (state.checkingUpdate || state.updateCheckFailed) {
                    SettingItemWithDivider {
                        SettingItem(
                            title = stringResource(R.string.check_update),
                            description = if (state.checkingUpdate) "正在检查更新…" else "检查失败，点击重试",
                            onClick = { onIntent(AboutIntent.CheckUpdate) }
                        )
                    }
                }
                state.latestRelease?.let { release ->
                    SettingItemWithDivider {
                        SettingItem(
                            title = if (state.updateAvailable) {
                                stringResource(R.string.about_new_version)
                            } else {
                                "最新版本（已是最新）"
                            },
                            description = release.tagName,
                            option = stringResource(if (release.prerelease) R.string.about_release_prerelease else R.string.about_release_stable),
                            onClick = { onIntent(AboutIntent.OpenRelease) }
                        )
                    }
                    if (release.notes.isNotBlank()) {
                        SettingItemWithDivider {
                            SettingItem(
                                title = stringResource(R.string.about_update_notes),
                                onClick = { onIntent(AboutIntent.ShowUpdateNotes) }
                            )
                        }
                    }
                }
                SettingItemWithDivider {
                    SettingItem(
                        title = stringResource(R.string.license),
                        onClick = { onIntent(AboutIntent.ShowMdFile(licenseTitle, "LICENSE.md")) }
                    )
                }
                SettingItemWithDivider {
                    SettingItem(
                        title = stringResource(R.string.about_notice_title),
                        onClick = { onIntent(AboutIntent.ShowMdFile(noticeTitle, "NOTICE.md")) }
                    )
                }
                SettingItemWithDivider {
                    SettingItem(
                        title = stringResource(R.string.about_third_party_licenses),
                        onClick = onOpenLicenses
                    )
                }
                SettingItemWithDivider {
                    SettingItem(
                        title = stringResource(R.string.about_source_code),
                        onClick = { onIntent(AboutIntent.OpenSourceCode) }
                    )
                }
                SettingItemWithDivider {
                    SettingItem(
                        title = stringResource(R.string.disclaimer),
                        onClick = { onIntent(AboutIntent.ShowMdFile(disclaimerTitle, "disclaimer.md")) }
                    )
                }
                SettingItemWithDivider {
                    SettingItem(
                        title = stringResource(R.string.crash_log),
                        onClick = { onIntent(AboutIntent.ShowCrashLogs) }
                    )
                }
                SettingItemWithDivider {
                    SettingItem(
                        title = stringResource(R.string.save_log),
                        onClick = { onIntent(AboutIntent.SaveLog) }
                    )
                }
                SettingItemWithDivider {
                    SettingItem(
                        title = stringResource(R.string.create_heap_dump),
                        onClick = { onIntent(AboutIntent.CreateHeapDump) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutOverlays(
    state: AboutUiState,
    onIntent: (AboutIntent) -> Unit,
) {
    val currentSheet = state.sheet
    var renderedSheet by remember { mutableStateOf<AboutSheet>(AboutSheet.None) }
    LaunchedEffect(currentSheet) {
        if (currentSheet is AboutSheet.None) {
            delay(300)
            renderedSheet = AboutSheet.None
        } else {
            renderedSheet = currentSheet
        }
    }

    when (val sheet = renderedSheet) {
        is AboutSheet.None -> Unit
        is AboutSheet.Markdown -> MarkdownSheet(
            show = currentSheet is AboutSheet.Markdown,
            title = sheet.title,
            content = sheet.content,
            onDismissRequest = { onIntent(AboutIntent.DismissSheet) },
        )

        is AboutSheet.CrashLogs -> CrashLogSheet(
            show = currentSheet is AboutSheet.CrashLogs,
            logFiles = state.crashLogFiles,
            onDismissRequest = { onIntent(AboutIntent.DismissSheet) },
            onReadFile = { onIntent(AboutIntent.ReadCrashFile(it)) },
            onClear = { onIntent(AboutIntent.ClearCrashLogs) },
        )
    }
}
