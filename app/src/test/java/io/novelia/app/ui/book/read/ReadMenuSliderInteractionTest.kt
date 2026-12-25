// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read

import android.app.Application
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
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

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "en-rUS-w400dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class ReadMenuSliderInteractionTest {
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
    fun glassDragUsesUpdatedChangeAndFinishedCallbacksWithoutChangingGeometry() {
        val generation = mutableStateOf(0)
        val value = mutableStateOf(50f)
        val changes = mutableListOf<Int>()
        val finishes = mutableListOf<Int>()
        show {
            val callbackGeneration = generation.value
            fun change(next: Float) {
                changes += callbackGeneration
                value.value = next
            }

            fun finished() {
                finishes += callbackGeneration
            }

            ReadMenuSlider(
                value = value.value,
                onValueChange = ::change,
                onValueChangeFinished = ::finished,
                valueRange = 0f..100f,
                modifier = Modifier.width(240.dp),
                backdrop = rememberLayerBackdrop(),
                glassThumbEnabled = true,
                accessibilityLabel = "Slider",
            )
        }
        compose.runOnIdle { generation.value = 1 }
        val slider = compose.onNodeWithContentDescription("Slider")
        startDrag(slider)
        slider.performTouchInput { up() }
        compose.runOnIdle {
            assertTrue(changes.isNotEmpty())
            assertTrue(changes.all { it == 1 })
            assertEquals(listOf(1), finishes)
            assertTrue(value.value > 50f)
        }
    }

    @Test
    fun disablingGlassSliderDuringDragDoesNotCommitFromGestureCancellation() {
        val enabled = mutableStateOf(true)
        val value = mutableStateOf(50f)
        val changes = mutableListOf<Float>()
        val commits = mutableListOf<Float>()
        var cancellations = 0
        show {
            ReadMenuSlider(
                value = value.value,
                onValueChange = { changes += it; value.value = it },
                onValueCommit = { commits += it },
                onDragCancel = { cancellations++ },
                enabled = enabled.value,
                valueRange = 0f..100f,
                modifier = Modifier.width(240.dp),
                backdrop = rememberLayerBackdrop(),
                glassThumbEnabled = true,
                accessibilityLabel = "Slider",
            )
        }
        val slider = compose.onNodeWithContentDescription("Slider")
        startDrag(slider)
        compose.runOnIdle { enabled.value = false }
        slider.assertIsNotEnabled()
        compose.runOnIdle { assertEquals(1, cancellations) }
        val previewCount = changes.size
        slider.performTouchInput { up() }
        slider.performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
            assertEquals(false, setProgress(90f))
        }
        compose.runOnIdle {
            assertEquals(previewCount, changes.size)
            assertEquals(1, cancellations)
            assertTrue("Disabling must not commit a cancelled drag", commits.isEmpty())
        }
    }

    @Test
    fun changingGlassRangeDuringDragCancelsWithoutPreviewingOrCommittingTheOldValue() {
        val maximum = mutableStateOf(100f)
        val value = mutableStateOf(50f)
        val changes = mutableListOf<Float>()
        val commits = mutableListOf<Float>()
        val cancelledRanges = mutableListOf<Float>()
        show {
            val rangeEnd = maximum.value
            ReadMenuSlider(
                value = value.value,
                onValueChange = { changes += it; value.value = it },
                onValueCommit = { commits += it },
                onDragCancel = { cancelledRanges += rangeEnd },
                valueRange = 0f..rangeEnd,
                modifier = Modifier.width(240.dp),
                backdrop = rememberLayerBackdrop(),
                glassThumbEnabled = true,
                accessibilityLabel = "Slider",
            )
        }
        val slider = compose.onNodeWithContentDescription("Slider")
        startDrag(slider)
        var previewCount = 0
        compose.runOnIdle {
            assertEquals(70f, value.value, 1f)
            assertTrue(commits.isEmpty())
            previewCount = changes.size
            maximum.value = 200f
            value.value = 100f
        }
        compose.runOnIdle {
            assertEquals(listOf(200f), cancelledRanges)
            assertEquals("Cancelling the old thumb must not preview its value", previewCount, changes.size)
            assertEquals(100f, value.value, 1f)
            assertTrue("Replacing the animation must not commit the old chapter's value", commits.isEmpty())
        }
        slider.performTouchInput { up() }
        compose.runOnIdle {
            assertEquals(previewCount, changes.size)
            assertTrue(commits.isEmpty())
        }

        startDrag(slider)
        slider.performTouchInput { up() }
        compose.runOnIdle {
            assertEquals(listOf(200f), cancelledRanges)
            assertEquals(1, commits.size)
            assertEquals(140f, commits.single(), 1f)
            assertEquals(140f, value.value, 1f)
        }
    }

    @Test
    fun glassThumbDragUsesNewWidthAfterAnEarlierDrag() {
        val width = mutableStateOf(240.dp)
        val value = mutableStateOf(50f)
        val commits = mutableListOf<Float>()
        show {
            ReadMenuSlider(
                value = value.value,
                onValueChange = { value.value = it },
                onValueCommit = { commits += it },
                valueRange = 0f..100f,
                modifier = Modifier.width(width.value),
                backdrop = rememberLayerBackdrop(),
                glassThumbEnabled = true,
                accessibilityLabel = "Slider",
            )
        }
        val slider = compose.onNodeWithContentDescription("Slider")
        startDrag(slider)
        slider.performTouchInput { up() }
        compose.runOnIdle {
            assertEquals(70f, commits.single(), 1f)
            commits.clear()
            width.value = 360.dp
            value.value = 50f
        }

        startDrag(slider)
        slider.performTouchInput { up() }
        compose.runOnIdle {
            assertEquals(1, commits.size)
            assertEquals("Drag mapping must use the resized track width", 70f, commits.single(), 1f)
            assertEquals(70f, value.value, 1f)
        }
    }

    private fun startDrag(slider: SemanticsNodeInteraction) {
        slider.performTouchInput { down(center) }
        slider.performTouchInput { moveBy(Offset(width * 0.2f, 0f)) }
        compose.waitForIdle()
    }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                AppTheme(configuration = AppUiConfiguration()) {
                    content()
                }
            }
        }
    }
}