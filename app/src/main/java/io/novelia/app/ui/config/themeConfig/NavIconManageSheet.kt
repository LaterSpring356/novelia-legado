package io.novelia.app.ui.config.themeConfig

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.novelia.app.R
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.button.ToggleChip
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.text.AppText
import java.io.File

private fun navIconSlotPath(night: Boolean, dayPath: String, nightPath: String): String =
    if (night) nightPath else dayPath

private data class NavIconDestination(
    val key: String,
    @param:StringRes val labelRes: Int,
    val path: String,
    val onSetPath: (night: Boolean, path: String) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavIconManageSheet(
    show: Boolean,
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LegadoTheme.isDark
    var nightIcons by remember { mutableStateOf(isDark) }
    var activeDest by remember { mutableStateOf<String?>(null) }
    var activeNight by remember { mutableStateOf(false) }

    val destinations = listOf(
        NavIconDestination(
            "home",
            R.string.home,
            navIconSlotPath(nightIcons, ThemeConfig.navIconHome, ThemeConfig.navIconHomeNight),
        ) { night, path ->
            if (night) ThemeConfig.navIconHomeNight = path else ThemeConfig.navIconHome = path
        },
        NavIconDestination(
            "bookshelf",
            R.string.bookshelf,
            navIconSlotPath(
                nightIcons,
                ThemeConfig.navIconBookshelf,
                ThemeConfig.navIconBookshelfNight,
            ),
        ) { night, path ->
            if (night) ThemeConfig.navIconBookshelfNight = path else ThemeConfig.navIconBookshelf = path
        },
        NavIconDestination(
            "explore",
            R.string.discovery,
            navIconSlotPath(nightIcons, ThemeConfig.navIconExplore, ThemeConfig.navIconExploreNight),
        ) { night, path ->
            if (night) ThemeConfig.navIconExploreNight = path else ThemeConfig.navIconExplore = path
        },
        NavIconDestination(
            "rank",
            R.string.rank,
            navIconSlotPath(nightIcons, ThemeConfig.navIconRank, ThemeConfig.navIconRankNight),
        ) { night, path ->
            if (night) ThemeConfig.navIconRankNight = path else ThemeConfig.navIconRank = path
        },
        NavIconDestination(
            "forum",
            R.string.forum,
            navIconSlotPath(nightIcons, ThemeConfig.navIconForum, ThemeConfig.navIconForumNight),
        ) { night, path ->
            if (night) ThemeConfig.navIconForumNight = path else ThemeConfig.navIconForum = path
        },
        NavIconDestination(
            "my",
            R.string.my,
            navIconSlotPath(nightIcons, ThemeConfig.navIconMy, ThemeConfig.navIconMyNight),
        ) { night, path ->
            if (night) ThemeConfig.navIconMyNight = path else ThemeConfig.navIconMy = path
        },
    )

    val selectImage = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val dest = activeDest ?: return@rememberLauncherForActivityResult
        uri?.let {
            val inputStream = context.contentResolver.openInputStream(it)
            val iconDir = File(context.filesDir, "nav_icons")
            iconDir.mkdirs()
            val suffix = if (activeNight) "_night" else ""
            val destFile = File(iconDir, "$dest$suffix.png")
            inputStream?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            destinations.firstOrNull { it.key == dest }
                ?.onSetPath
                ?.invoke(activeNight, destFile.absolutePath)
        }
        activeDest = null
    }

    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.theme_config_nav_icons),
    ) {
        Column(modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToggleChip(
                    label = stringResource(R.string.day),
                    selected = !nightIcons,
                    onToggle = { nightIcons = false },
                )
                ToggleChip(
                    label = stringResource(R.string.night),
                    selected = nightIcons,
                    onToggle = { nightIcons = true },
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                destinations.forEach { dest ->
                    val label = stringResource(dest.labelRes)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        NormalCard(
                            onClick = {
                                activeDest = dest.key
                                activeNight = nightIcons
                                selectImage.launch("image/png")
                            },
                            cornerRadius = 12.dp,
                            containerColor = LegadoTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                        ) {
                            if (dest.path.isNotEmpty()) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    AsyncImage(
                                        model = dest.path,
                                        contentDescription = label,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                    SmallTonalButton(
                                        onClick = { dest.onSetPath(nightIcons, "") },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(24.dp),
                                        icon = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.close),
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppIcon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = stringResource(
                                            R.string.theme_config_add_nav_icon,
                                            label
                                        ),
                                        modifier = Modifier.size(32.dp),
                                        tint = LegadoTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        AppText(
                            text = label,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

