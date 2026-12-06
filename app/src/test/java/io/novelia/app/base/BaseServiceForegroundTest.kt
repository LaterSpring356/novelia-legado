package io.novelia.app.base

import android.app.Application
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BaseServiceForegroundTest {
    @Test
    fun firstCommandEstablishesForegroundOnlyOnce() {
        val service = RecordingService()

        service.onStartCommand(Intent(), 0, 1)
        service.onStartCommand(Intent(), 0, 2)

        assertEquals(1, service.notificationCount)
    }

    @Test
    fun destroyClearsForegroundMarker() {
        val service = RecordingService()
        val marker = BaseService::class.java.getDeclaredField("isForeground").apply {
            isAccessible = true
            setBoolean(service, true)
        }

        service.onDestroy()

        assertFalse(marker.getBoolean(service))
    }

    private class RecordingService : BaseService() {
        var notificationCount = 0

        override fun startForegroundNotification() {
            notificationCount++
        }
    }
}
