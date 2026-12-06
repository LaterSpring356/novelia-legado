// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.widget.components.image.cover

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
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
@Config(application = Application::class, sdk = [35], qualifiers = "w398dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class TypographicBookCoverTest {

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
    fun `no cover fallback exposes wenku title badge and author`() {
        show {
            TypographicBookCover(
                title = "恶逆千金的朦胧记忆救赎论",
                author = "Lynx097",
                badge = "文 库",
                modifier = Modifier.size(116.dp, 162.dp),
            )
        }
        compose.onNodeWithText("文 库").assertExists()
        compose.onNodeWithText("恶逆千金的朦胧记忆救赎论").assertExists()
        compose.onNodeWithText("Lynx097").assertExists()
    }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            AppTheme(configuration = AppUiConfiguration(), darkTheme = true) {
                content()
            }
        }
    }
}
