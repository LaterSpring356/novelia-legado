package io.novelia.app.service

import android.app.Application
import android.os.Bundle
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import io.novelia.app.model.ReadAloud
import io.novelia.app.ui.config.readConfig.ReadConfig
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class TTSReadAloudSpeechWindowServiceTest {

    private lateinit var service: TTSReadAloudService
    private lateinit var listener: UtteranceProgressListener
    private lateinit var engine: TestEngine

    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
        ReadConfig.ttsFollowSys = true
        setBasePause(false)
        service = Robolectric.buildService(TTSReadAloudService::class.java).get()
        listener = serviceField("ttsUtteranceListener").get(service) as UtteranceProgressListener
        engine = TestEngine(listener)
        serviceField("textToSpeech").set(service, engine)
        serviceField("ttsInitFinish").setBoolean(service, true)
        setBaseRun(true)
        setPlaybackCurrent()
        serviceField("speakSession").setInt(service, 1)
        serviceField("activeEngine").set(service, "test.engine")
        serviceField("appliedSpeechRate").setFloat(service, 1f)
        service.nowSpeak = 0
        service.paragraphStartPos = 0
    }

    @After
    fun tearDown() {
        setBasePause(true)
        setBaseRun(false)
    }

    @Test
    fun prefetchesOnlyThreeCuesAndUsesAddAfterTheInitialFlush() {
        submitCurrentCue("A", "B", "C", "D")

        assertEquals(listOf("A", "B", "C"), engine.submissions.map { it.text })
        assertEquals(
            listOf(TextToSpeech.QUEUE_FLUSH, TextToSpeech.QUEUE_ADD, TextToSpeech.QUEUE_ADD),
            engine.submissions.map { it.queueMode },
        )
    }

    @Test
    fun cueThatFinishedAheadIsSkippedWithoutFlushingQueuedSpeech() {
        submitCurrentCue("A", "B", "C", "D")
        val first = engine.submissions[0]
        val ahead = engine.submissions[1]

        listener.onDone(ahead.id)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(0, service.nowSpeak)

        listener.onDone(first.id)
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(2, service.nowSpeak)
        assertEquals(1, engine.submissions.count { it.queueMode == TextToSpeech.QUEUE_FLUSH })
        assertTrue(
            engine.submissions.drop(1).all { it.queueMode == TextToSpeech.QUEUE_ADD }
        )
    }

    @Test
    fun staleSessionCallbackCannotAdvanceTheNewSpeechWindow() {
        submitCurrentCue("A", "B", "C")
        val first = engine.submissions[0]
        serviceField("speakSession").setInt(service, 2)

        listener.onDone(first.id)
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(0, service.nowSpeak)
    }

    private fun submitCurrentCue(vararg lines: String) {
        service.contentList = lines.toList()
        val method = TTSReadAloudService::class.java.getDeclaredMethod(
            "speakCurrentCue",
            TextToSpeech::class.java,
            Int::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType,
        )
        method.isAccessible = true
        method.invoke(service, engine, 1, false)
    }

    private fun serviceField(name: String) = TTSReadAloudService::class.java.getDeclaredField(name)
        .apply { isAccessible = true }

    private fun setBaseRun(value: Boolean) {
        BaseReadAloudService::class.java.getDeclaredField("isRun").apply {
            isAccessible = true
            setBoolean(null, value)
        }
    }

    private fun setPlaybackCurrent() {
        val generation = ReadAloud.bookSession.state.value.generation
        BaseReadAloudService::class.java.getDeclaredField("playbackGeneration").apply {
            isAccessible = true
            setLong(service, generation)
        }
    }

    private fun setBasePause(value: Boolean) {
        BaseReadAloudService::class.java.getDeclaredField("pause").apply {
            isAccessible = true
            setBoolean(null, value)
        }
    }

    private data class Submission(val text: String, val queueMode: Int, val id: String)

    private class TestEngine(listener: UtteranceProgressListener) :
        TextToSpeech(RuntimeEnvironment.getApplication(), null) {

        val submissions = CopyOnWriteArrayList<Submission>()

        override fun speak(text: CharSequence, queueMode: Int, params: Bundle?, utteranceId: String): Int {
            submissions.add(Submission(text.toString(), queueMode, utteranceId))
            return SUCCESS
        }
    }
}
