package io.novelia.app.ui.widget.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import coil.ImageLoader
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.model.settings.ThemeSettings
import io.novelia.app.ui.theme.AppTheme
import io.novelia.app.ui.theme.LocalMochiBackdropRegistry
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.MochiSheetLayout
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBar
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import ui.feice.mochi.effect.glass.LocalMochiBackdrop

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w398dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MochiOverlaysAndBarsTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication().also { it.injectAsAppCtx() }
        stopKoin()
        startKoin {
            modules(module {
                single { ImageLoader(context) }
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

    private fun show(glass: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = "mochi"),
                    theme = ThemeSettings(topBarButtonStyle = if (glass) "liquid" else "tonal"),
                ),
                darkTheme = false,
            ) {
                Box(Modifier.fillMaxSize()) { content() }
            }
        }
    }

    @Test
    @Config(sdk = [26, 35])
    fun dialogKeepsValidationAndDoesNotAutoDismissAfterConfirm() {
        val enabled = mutableStateOf(false)
        val visible = mutableStateOf(true)
        var confirmed = 0
        var cancelled = 0
        var dismissed = 0
        var host: android.view.View? = null
        show {
            host = LocalView.current
            AppAlertDialog(
                show = visible.value,
                onDismissRequest = { dismissed++; visible.value = false },
                title = "Form",
                text = "Selectable message",
                confirmText = "Save",
                dismissText = "Cancel",
                confirmEnabled = enabled.value,
                onConfirm = { confirmed++ },
                onDismiss = { cancelled++ },
            )
        }
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(
                android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                host!!.importantForAccessibility,
            )
            enabled.value = true
        }
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Form").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle {
            assertEquals(1, confirmed)
            assertEquals(1, cancelled)
            assertEquals(0, dismissed)
        }
    }

    @Test
    fun mochiSheetPresentsItsBody() {
        show {
            AppModalBottomSheet(
                show = true,
                onDismissRequest = {},
                title = "Options",
            ) {
                Text("Half sheet body")
            }
        }
        compose.onNodeWithText("Half sheet body").assertExists()
    }

    @Test
    fun mochiSheetCompatibilityFallbackPresentsItsBody() {
        show {
            AppModalBottomSheet(
                show = true,
                onDismissRequest = {},
                title = "Compatibility",
                mochiLayout = MochiSheetLayout.Compatibility,
            ) {
                Text("Compatibility body")
            }
        }
        compose.onNodeWithText("Compatibility body").assertExists()
    }

    @Test
    fun scaffoldRegistersAndClearsTheMochiBackdropSource() {
        val disabled = mutableStateOf(false)
        var localSource = false
        var registeredSource = false
        show(glass = true) {
            val registry = LocalMochiBackdropRegistry.current
            AppScaffold(
                disableContentSampling = disabled.value,
                topBar = {
                    GlassTopAppBar(
                        title = "Mochi",
                        actions = {
                            TopBarActionButton({}, AppIcons.Search, "Search")
                        },
                    )
                },
            ) { _ ->
                val source = LocalMochiBackdrop.current
                SideEffect { localSource = source != null }
            }
            val source = registry?.current
            SideEffect { registeredSource = source != null }
        }
        compose.runOnIdle {
            assertTrue(localSource)
            assertTrue(registeredSource)
            disabled.value = true
        }
        compose.runOnIdle {
            assertFalse(localSource)
            assertFalse(registeredSource)
        }
    }

    @Test
    fun topBarKeepsTitleAndActionClick() {
        var clicks = 0
        show {
            GlassTopAppBar(
                title = "Mochi",
                actions = {
                    TopBarActionButton({ clicks++ }, AppIcons.Search, "Search")
                },
            )
        }
        compose.onNodeWithText("Mochi").assertExists()
        compose.onNodeWithContentDescription("Search").performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
    }
}
