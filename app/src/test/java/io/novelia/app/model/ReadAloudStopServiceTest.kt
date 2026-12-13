package io.novelia.app.model

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Looper
import io.novelia.app.constant.IntentAction
import io.novelia.app.data.entities.Book
import io.novelia.app.service.BaseReadAloudService
import io.novelia.app.service.TTSReadAloudService
import io.novelia.app.service.readaloud.ReadAloudBookSession
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

/**
 * 朗读停止的服务语义（上游 bfa55b6a24 + 配套测试取自 7497730282）。
 *
 * stop 必须用 stopService 而不是 startForegroundService 发 stop 动作：
 * 上次 start 尚在 pending 时，stop 可让服务在 startForeground() 之前被终结，
 * Android 12+ 触发 ForegroundServiceDidNotStartInTime 崩溃。
 *
 * 与上游测试的差异：本仓 ReadAloud 不依赖 ReadAloudSettingsGateway，无需 Koin 模块。
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReadAloudStopServiceTest {
    private var previousServiceClass: Class<*>? = null

    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
        val serviceClassField = ReadAloud::class.java.getDeclaredField("selectedAloudClass").apply {
            isAccessible = true
        }
        previousServiceClass = serviceClassField.get(ReadAloud) as Class<*>?
        ReadAloud.bookSession.adopt(
            ReadAloudBookSession.Snapshot(
                book = Book(bookUrl = "test://read-aloud", name = "Test"),
                chapterIndex = 0,
                position = 27,
            ),
        )
        serviceClassField.set(ReadAloud, TTSReadAloudService::class.java)
        setServiceFlag("isRun", true)
        setServiceFlag("stopRequested", false)
        ReadAloud::class.java.getDeclaredField("startRequested").apply {
            isAccessible = true
            setBoolean(null, false)
        }
    }

    @After
    fun tearDown() {
        ReadAloud::class.java.getDeclaredField("selectedAloudClass").apply {
            isAccessible = true
            set(ReadAloud, previousServiceClass)
        }
        setServiceFlag("isRun", false)
        setServiceFlag("stopRequested", false)
    }

    @Test
    fun stopFromExternalCapsuleDoesNotStartAnotherForegroundService() {
        val context = RecordingContext(RuntimeEnvironment.getApplication())

        ReadAloud.stop(context)

        assertEquals(
            TTSReadAloudService::class.java.name,
            context.stoppedService?.component?.className
        )
        assertEquals(0, context.foregroundStartCount)
        assertFalse(BaseReadAloudService.isRun)
        assertFalse(BaseReadAloudService.requestStop())
    }

    @Test
    fun runningControlsUseNormalServiceAndPreservePayloads() {
        val context = RecordingContext(RuntimeEnvironment.getApplication())

        sendControls(context)

        assertEquals(0, context.foregroundServices.size)
        assertEquals(
            listOf(IntentAction.pause, IntentAction.resume, IntentAction.prevParagraph,
                IntentAction.nextParagraph, IntentAction.upTtsSpeechRate, IntentAction.setTimer),
            context.startedServices.map { it.action }
        )
        assertTrue(context.startedServices.all {
            it.component?.className == TTSReadAloudService::class.java.name
        })
        assertEquals(15, context.startedServices.last().getIntExtra("minute", -1))
    }

    @Test
    fun controlsWhileStoppedDoNotStartService() {
        val context = RecordingContext(RuntimeEnvironment.getApplication())
        setServiceFlag("isRun", false)

        sendControls(context)
        ReadAloud.stop(context)

        assertTrue(context.startedServices.isEmpty())
        assertTrue(context.foregroundServices.isEmpty())
        assertEquals(null, context.stoppedService)
    }

    @Test
    fun coldPlayUsesForegroundStartAndPreservesPosition() {
        val context = RecordingContext(RuntimeEnvironment.getApplication())
        setServiceFlag("isRun", false)

        ReadAloud.play(context, play = false, pageIndex = 4, startPos = 27, fromReader = false)
        awaitMainUntil { context.foregroundServices.isNotEmpty() }

        assertTrue(context.startedServices.isEmpty())
        assertPlayIntent(context.foregroundServices.single())
    }

    @Test
    fun runningPlayUsesNormalStartAndPreservesPosition() {
        val context = RecordingContext(RuntimeEnvironment.getApplication())

        ReadAloud.play(context, play = false, pageIndex = 4, startPos = 27, fromReader = false)
        awaitMainUntil { context.startedServices.isNotEmpty() }

        assertTrue(context.foregroundServices.isEmpty())
        assertPlayIntent(context.startedServices.single())
    }

    @Test
    fun playStopPlayKeepsStopServiceAndRestartsInForeground() {
        val context = RecordingContext(RuntimeEnvironment.getApplication())

        ReadAloud.play(context, pageIndex = 0, fromReader = false)
        awaitMainUntil { context.startedServices.isNotEmpty() }
        ReadAloud.stop(context)
        ReadAloud.play(context, pageIndex = 1, fromReader = false)
        awaitMainUntil { context.foregroundServices.isNotEmpty() }

        assertEquals(1, context.startedServices.size)
        assertEquals(IntentAction.play, context.startedServices.single().action)
        assertEquals(TTSReadAloudService::class.java.name,
            context.stoppedService?.component?.className)
        assertEquals(1, context.foregroundServices.size)
        assertEquals(1, context.foregroundServices.single().getIntExtra("pageIndex", -1))
    }

    private fun sendControls(context: RecordingContext) {
        ReadAloud.pause(context)
        ReadAloud.resume(context)
        ReadAloud.prevParagraph(context)
        ReadAloud.nextParagraph(context)
        ReadAloud.upTtsSpeechRate(context)
        ReadAloud.setTimer(context, 15)
    }

    private fun awaitMainUntil(timeoutMs: Long = 2_000L, condition: () -> Boolean) {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000L
        while (System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(10L)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Timed out waiting for asynchronous read-aloud state", condition())
    }

    private fun assertPlayIntent(intent: Intent) {
        assertEquals(IntentAction.play, intent.action)
        assertEquals(TTSReadAloudService::class.java.name, intent.component?.className)
        assertFalse(intent.getBooleanExtra("play", true))
        assertEquals(4, intent.getIntExtra("pageIndex", -1))
        assertEquals(27, ReadAloud.bookSession.state.value.position)
    }

    private fun setServiceFlag(name: String, value: Boolean) {
        BaseReadAloudService::class.java.getDeclaredField(name).apply {
            isAccessible = true
            setBoolean(null, value)
        }
    }

    private class RecordingContext(base: Application) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this

        var stoppedService: Intent? = null
        val foregroundServices = mutableListOf<Intent>()
        val startedServices = mutableListOf<Intent>()
        val foregroundStartCount get() = foregroundServices.size

        override fun stopService(name: Intent): Boolean {
            stoppedService = name
            return true
        }

        override fun startForegroundService(service: Intent): ComponentName? {
            foregroundServices.add(service)
            return service.component
        }

        override fun startService(service: Intent): ComponentName? {
            startedServices.add(service)
            return service.component
        }
    }
}
