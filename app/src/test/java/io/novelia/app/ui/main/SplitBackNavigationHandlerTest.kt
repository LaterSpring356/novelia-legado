// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class SplitBackNavigationHandlerTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun splitBackTracksProgressAndCompletesOnce() {
        val preview = SplitBackPreviewState()
        lateinit var input: DirectNavigationEventInput
        lateinit var dispatcher: NavigationEventDispatcher
        var completed = 0
        compose.setContent {
            val owner = rememberNavigationEventDispatcherOwner(parent = null)
            dispatcher = owner.navigationEventDispatcher
            val directInput = remember { DirectNavigationEventInput() }
            input = directInput
            DisposableEffect(owner, directInput) {
                owner.navigationEventDispatcher.addInput(directInput)
                onDispose { owner.navigationEventDispatcher.removeInput(directInput) }
            }
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
                SplitBackPreviewHandler(
                    enabled = true,
                    preview = preview,
                    onBack = { completed++ },
                )
            }
        }
        compose.waitForIdle()
        compose.runOnIdle { dispatcher.isEnabled = true }

        compose.runOnIdle {
            input.backStarted(NavigationEvent(swipeEdge = NavigationEvent.EDGE_LEFT))
            input.backProgressed(
                NavigationEvent(swipeEdge = NavigationEvent.EDGE_LEFT, progress = 0.4f),
            )
        }
        compose.waitForIdle()
        assertEquals(0.4f, preview.progressFraction, 0.001f)

        compose.runOnIdle { input.backCompleted() }
        compose.waitForIdle()
        assertTrue(completed == 1)
    }

    @Test
    fun splitBackCancelAnimatesBackToTheOriginalState() {
        val preview = SplitBackPreviewState()
        var cancelNow by mutableStateOf(false)
        compose.setContent {
            LaunchedEffect(cancelNow) {
                if (cancelNow) preview.cancel()
            }
        }
        compose.runOnIdle {
            runBlocking {
                preview.begin()
                preview.seekTo(0.6f)
            }
            cancelNow = true
        }
        assertEquals(0.6f, preview.progressFraction, 0.001f)

        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertEquals(0f, preview.progressFraction, 0.001f)
    }
}
