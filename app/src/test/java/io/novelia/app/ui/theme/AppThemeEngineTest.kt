// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.theme

import android.app.Application
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.novelia.app.base.windowBackgroundColor
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.model.settings.ThemeSettings
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
import top.yukonga.miuix.kmp.theme.MiuixTheme

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class AppThemeEngineTest {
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
        ThemeConfig.appTheme = "0"
        ThemeConfig.isPureBlack = false
        ThemeConfig.useMiuixMonet = false
        stopKoin()
    }

    @Test
    fun transparentMaterialContentKeepsAnOpaqueWindow() {
        ThemeConfig.appTheme = "13"
        ThemeConfig.isPureBlack = true
        val dark = mutableStateOf(false)
        var windowColor = Color.Unspecified
        var contentColor = Color.Unspecified
        var lightWindowColor = Color.Unspecified
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    theme = ThemeSettings(appTheme = "13", isPureBlack = true),
                    isSystemDarkTheme = dark.value,
                )
            ) {
                val color = windowBackgroundColor()
                val background = LegadoTheme.colorScheme.background
                SideEffect {
                    windowColor = color
                    contentColor = background
                }
            }
        }
        compose.runOnIdle {
            assertEquals(Color.Transparent, contentColor)
            assertEquals(1f, windowColor.alpha, 0f)
            lightWindowColor = windowColor
            dark.value = true
        }
        compose.runOnIdle {
            assertEquals(Color.Transparent, contentColor)
            assertEquals(1f, windowColor.alpha, 0f)
            assertTrue(windowColor != lightWindowColor)
        }
    }

    @Test
    fun transparentThemeUsesMiuixSurfaceForTheWindow() {
        ThemeConfig.appTheme = "13"
        val configuration = mutableStateOf(
            AppUiConfiguration(
                appShell = AppShellSettings(composeEngine = "miuix"),
                theme = ThemeSettings(appTheme = "13"),
            )
        )
        var windowColor = Color.Unspecified
        var surface = Color.Unspecified
        compose.setContent {
            AppTheme(configuration = configuration.value) {
                val color = windowBackgroundColor()
                val miuixSurface = MiuixTheme.colorScheme.surface
                SideEffect {
                    windowColor = color
                    surface = miuixSurface
                }
            }
        }

        for (monet in listOf(false, true)) {
            for (dark in listOf(false, true)) {
                compose.runOnIdle {
                    configuration.value = configuration.value.copy(
                        isSystemDarkTheme = dark,
                        theme = ThemeSettings(appTheme = "13", useMiuixMonet = monet),
                    )
                }
                compose.runOnIdle {
                    assertEquals(1f, surface.alpha, 0f)
                    assertEquals("monet=$monet dark=$dark", surface, windowColor)
                }
            }
        }
    }
}
