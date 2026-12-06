// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main.bookshelf

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import io.novelia.app.R
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.model.settings.ThemeSettings
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test

class BookshelfCloudFilterSheetTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun miuixHyperOs4SheetRendersWithAccessibleConfirmActionWhenBlurPreferenceIsOff() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = "miuix"),
                    theme = ThemeSettings(
                        enableBlur = false,
                        enableProgressiveBlur = false,
                        useHyperOs4Components = true,
                    ),
                ),
            ) {
                BookshelfCloudFilterSheet(
                    show = true,
                    kind = NoveliaContentKind.Web,
                    webFilter = CloudWebFilter(),
                    wenkuFilter = CloudWenkuFilter(),
                    canViewNsfw = false,
                    onDismissRequest = {},
                    onToggleProvider = {},
                    onInvertProviders = {},
                    onSetWebType = {},
                    onSetWebLevel = {},
                    onSetWenkuLevel = {},
                    onClear = {},
                )
            }
        }

        compose.onNodeWithText(context.getString(R.string.screen)).assertExists()
        compose.onNodeWithContentDescription(context.getString(R.string.dialog_confirm)).assertExists()
    }
}
