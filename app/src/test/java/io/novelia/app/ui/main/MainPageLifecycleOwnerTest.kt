package io.novelia.app.ui.main

import android.app.Application
import androidx.lifecycle.Lifecycle
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MainPageLifecycleOwnerTest {

    @Test
    fun destroyFromInitializedDoesNotThrow() {
        val owner = MainPageLifecycleOwner()

        owner.destroy()

        assertEquals(Lifecycle.State.DESTROYED, owner.lifecycle.currentState)
    }
}
