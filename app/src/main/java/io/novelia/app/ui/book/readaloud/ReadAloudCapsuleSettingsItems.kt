package io.novelia.app.ui.book.readaloud

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.domain.gateway.ReadAloudCapsuleSettingsGateway
import io.novelia.app.feature.readaloud.overlay.ReadAloudOverlayPermissionRoute
import io.novelia.app.ui.widget.components.settingItem.TinyClickableSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinySwitchSettingItem
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** 胶囊显示、自动收缩、悬浮窗授权与位置复位。上游 db8e715d8a 的配置面板切面。 */
@Composable
fun ReadAloudCapsuleSettingsItems() {
    val gateway: ReadAloudCapsuleSettingsGateway = koinInject()
    val settings by gateway.settings.collectAsStateWithLifecycle(gateway.currentSettings)
    val scope = rememberCoroutineScope()

    TinySwitchSettingItem(
        title = stringResource(R.string.show_read_aloud_capsule),
        description = stringResource(R.string.show_read_aloud_capsule_summary),
        checked = settings.showReadAloudCapsule,
        onCheckedChange = { checked ->
            scope.launch { gateway.update { it.copy(showReadAloudCapsule = checked) } }
        },
    )
    if (!settings.showReadAloudCapsule) return

    ReadAloudOverlayPermissionRoute()
    TinySwitchSettingItem(
        title = stringResource(R.string.capsule_auto_collapse),
        description = stringResource(R.string.capsule_auto_collapse_summary),
        checked = settings.capsuleAutoCollapse,
        onCheckedChange = { checked ->
            scope.launch { gateway.update { it.copy(capsuleAutoCollapse = checked) } }
        },
    )
    TinyClickableSettingItem(
        title = stringResource(R.string.reset_read_aloud_capsule_position),
        description = stringResource(R.string.reset_read_aloud_capsule_position_summary),
        onClick = {
            scope.launch {
                gateway.update { it.copy(capsuleOffsetX = 0f, capsuleOffsetY = 0f) }
            }
        },
    )
}
