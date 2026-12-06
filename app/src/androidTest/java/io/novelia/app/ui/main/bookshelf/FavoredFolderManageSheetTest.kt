// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main.bookshelf

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaFavoredFolderStore
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test

class FavoredFolderManageSheetTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun createFolderActionProvidesAccessibleDescription() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        compose.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                FavoredFolderManageSheet(
                    show = true,
                    kind = NoveliaContentKind.Web,
                    onDismissRequest = {},
                    onCreate = { _, _ -> },
                    onRename = { _, _, _ -> },
                    onDelete = {},
                    folderStore = NoveliaFavoredFolderStore(),
                )
            }
        }

        compose.onNodeWithContentDescription(
            context.getString(R.string.bookshelf_create_folder)
        ).assertExists()
    }
}
