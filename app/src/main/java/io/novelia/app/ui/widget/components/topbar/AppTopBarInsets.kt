// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.widget.components.topbar

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import io.novelia.app.help.config.AppConfig

/**
 * Top app bars reserve a fixed status-bar area, matching upstream MD3.
 *
 * The visibility-sensitive system-bar inset can briefly report zero while the bar is being
 * restored after leaving a full-screen page. Use the ignoring-visibility inset when the app shell
 * wants the status bar visible so the first settled frame cannot place actions underneath it.
 */
@Composable
internal fun appTopBarWindowInsets(): WindowInsets {
    val statusBarInsets = if (AppConfig.showStatusBar) {
        WindowInsets.statusBarsIgnoringVisibility
    } else {
        WindowInsets(0)
    }
    return WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .union(statusBarInsets)
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
}
