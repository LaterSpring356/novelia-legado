// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.about

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.novelia.app.BuildConfig
import io.novelia.app.R
import io.novelia.app.data.release.GitHubReleaseInfo
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.button.AppIconButton
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.text.MarkdownBlock

/**
 * 对齐上游 UpdateDialog（dialog_update.xml）结构的 Compose 底部更新面板：
 * 标题 + 右侧下载按钮 / 当前版本 + ABI 标签 / 主色分割线 / 新版本 + 通道标签 / 下载链接 / 可滚动更新日志。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUpdateDialog(
    release: GitHubReleaseInfo?,
    onDownload: (GitHubReleaseInfo) -> Unit,
    onOpenUrl: (String) -> Unit,
    onIgnoreVersion: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (release == null) return
    val primaryAbi = Build.SUPPORTED_ABIS?.firstOrNull().orEmpty().ifBlank { "unknown" }
    val channelLabel = stringResource(
        if (release.prerelease) R.string.about_release_prerelease else R.string.about_release_stable
    )
    val displayUrl = release.downloadUrl.ifBlank { release.htmlUrl }

    AppModalBottomSheet(
        show = true,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = stringResource(R.string.about_new_version),
                    style = LegadoTheme.typography.titleLarge,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                AppIconButton(
                    onClick = {
                        onDownload(release)
                        onDismiss()
                    },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(),
                ) {
                    AppIcon(
                        imageVector = Icons.Default.Download,
                        contentDescription = stringResource(R.string.about_update_action),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = BuildConfig.VERSION_NAME,
                    style = LegadoTheme.typography.bodyMedium,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    color = LegadoTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    AppText(
                        text = primaryAbi,
                        style = LegadoTheme.typography.bodySmall,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = LegadoTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .height(2.dp)
                    .background(LegadoTheme.colorScheme.primaryContainer),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = release.tagName,
                    style = LegadoTheme.typography.headlineSmall,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = LegadoTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    color = LegadoTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    AppText(
                        text = channelLabel,
                        style = LegadoTheme.typography.bodyMedium,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = LegadoTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            if (displayUrl.isNotBlank()) {
                AppText(
                    text = displayUrl,
                    style = LegadoTheme.typography.bodySmall,
                    color = LegadoTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenUrl(displayUrl) }
                        .padding(vertical = 8.dp),
                )
            }

            AppText(
                text = stringResource(R.string.about_update_notes),
                style = LegadoTheme.typography.titleSmall,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
            )

            SelectionContainer {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    MarkdownBlock(
                        content = release.body.ifBlank { stringResource(R.string.about_no_data) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = { onIgnoreVersion(release.tagName) }) {
                    AppText(
                        text = "忽略此版本",
                        style = LegadoTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}
