// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.widget.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.R
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MochiFontSelectionTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun loadedSystemFontIsPreviewedAndSelectedInMochi() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val selected = AtomicReference<String?>(null)
        val systemFonts = File("/system/fonts")
        assertTrue("test device must expose system font files", systemFonts.isDirectory)

        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = "mochi"),
                ),
            ) {
                FontSelectSheet(
                    show = true,
                    title = context.getString(R.string.font_setting),
                    folderState = FontFolderState.Loaded(Uri.fromFile(systemFonts)),
                    selectedFontPath = null,
                    onDismissRequest = {},
                    onSelectFont = { selected.set(it.name) },
                    onOpenFolderPicker = {},
                    emptyText = context.getString(R.string.theme_config_no_font_files),
                )
            }
        }

        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("AndroidClock.ttf").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithText("AndroidClock.ttf").onFirst().assertExists()
        capture("mochi-font-selection-nonempty.png")
        compose.onAllNodesWithText("AndroidClock.ttf").onFirst().performClick()
        compose.waitForIdle()
        assertEquals("AndroidClock.ttf", selected.get())
    }

    private fun capture(fileName: String) {
        val bitmap: Bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val directory = InstrumentationRegistry.getInstrumentation().targetContext
            .getExternalFilesDir("theme-engine-evidence")
            ?.apply { mkdirs() }
            ?: error("external evidence directory unavailable")
        FileOutputStream(File(directory, fileName)).use { output ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
    }
}
