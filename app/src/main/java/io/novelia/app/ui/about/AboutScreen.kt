package io.novelia.app.ui.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.novelia.app.R
import io.novelia.app.constant.AppConst.appInfo
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.SettingItemWithDivider
import io.novelia.app.ui.widget.components.SplicedColumnGroup
import io.novelia.app.ui.widget.components.card.TextCard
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
    cornerRadius: Dp = 24.dp,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(if (LegadoTheme.isDark) Color(0xFF24242D) else Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground_nv),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .scale(1.3f),
        )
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
    val updateStatus = when {
        state.checkingUpdate -> stringResource(R.string.checking_update)
        state.updateCheckFailed -> stringResource(R.string.about_update_failed)
        state.latestRelease == null -> stringResource(R.string.about_no_data)
        state.updateAvailable -> state.latestRelease.tagName
        else -> stringResource(R.string.about_up_to_date)
    }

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
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth(Alignment.CenterHorizontally)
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
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth(Alignment.CenterHorizontally)
                    .padding(bottom = 4.dp)
            )

            SplicedColumnGroup(
                modifier = Modifier.padding(horizontal = 16.dp),
                title = stringResource(R.string.about_updates),
            ) {
                SettingItemWithDivider {
                    SettingItem(
                        title = stringResource(R.string.check_update),
                        description = updateStatus,
                        onClick = { onIntent(AboutIntent.CheckUpdate) }
                    )
                }
                state.latestRelease?.let { release ->
                    SettingItemWithDivider {
                        SettingItem(
                            title = stringResource(R.string.about_new_version),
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
                        title = stringResource(R.string.about_release_page),
                        onClick = { onIntent(AboutIntent.OpenRelease) }
                    )
                }
                SettingItemWithDivider {
                    SettingItem(
                        title = stringResource(R.string.about_upstream_legado),
                        onClick = { onIntent(AboutIntent.OpenUpstreamLegado) }
                    )
                }
                SettingItemWithDivider {
                    SettingItem(
                        title = stringResource(R.string.about_upstream_md3),
                        onClick = { onIntent(AboutIntent.OpenUpstreamMd3) }
                    )
                }
            }

            SplicedColumnGroup(
                modifier = Modifier.padding(horizontal = 16.dp),
                title = ""
            ) {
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
