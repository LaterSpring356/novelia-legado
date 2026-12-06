// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.search

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier

import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.tagdict.TagDictEntry
import io.novelia.app.ui.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rCN-w320dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class TagSuggestionDropdownLayoutTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
        stopKoin()
        startKoin {
            modules(module {
                single<AppUiConfigurationGateway> {
                    val configuration = AppUiConfiguration()
                    object : AppUiConfigurationGateway {
                        override val currentConfiguration = configuration
                        override val configuration = MutableStateFlow(configuration)

                        override fun synchronizeSystemDarkTheme(isDarkTheme: Boolean) = Unit
                    }
                }
            })
        }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun longSourceKeepsTranslationReadableInsteadOfVerticalColumn() {
        val entry = TagDictEntry(
            src = "秘密のエクスポーズバレないように露出するマナカさん",
            dst = "为了不被发现而秘密暴露的Manaka酱",
            category = "特定作品与跨媒体",
        )

        compose.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                Box(Modifier.width(320.dp)) {
                    TagSuggestionDropdown(
                        suggestions = persistentListOf(entry),
                        dictCount = 1,
                        onSelect = {},
                        onImportClick = {},
                    )
                }
            }
        }

        compose.onNodeWithTag(TAG_DICT_SOURCE_TAG, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(TAG_DICT_TRANSLATION_TAG, useUnmergedTree = true)
            .assertExists()
            .assertWidthIsAtLeast(200.dp)
    }

    @Test
    fun shortEntryStillUsesFullWidthLayout() {
        val entry = TagDictEntry(src = "百合", dst = "百合同人", category = "类型")

        compose.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                Box(Modifier.width(320.dp)) {
                    TagSuggestionDropdown(
                        suggestions = persistentListOf(entry),
                        dictCount = 1,
                        onSelect = {},
                        onImportClick = {},
                    )
                }
            }
        }

        compose.onNodeWithTag(TAG_DICT_TRANSLATION_TAG, useUnmergedTree = true)
            .assertExists()
            .assertWidthIsAtLeast(200.dp)
    }
}