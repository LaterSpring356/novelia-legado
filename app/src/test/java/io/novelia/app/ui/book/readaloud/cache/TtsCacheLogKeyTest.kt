package io.novelia.app.ui.book.readaloud.cache

import org.junit.Assert.assertEquals
import org.junit.Test

class TtsCacheLogKeyTest {

    @Test
    fun `same message logged twice in one millisecond still gets distinct keys`() {
        val logs = listOf(
            entry(1_790_963_401_997L, "TTS 预合成完成"),
            entry(1_790_963_401_997L, "TTS 预合成完成"),
        )

        val keys = ttsLogKeys(logs)

        assertEquals(2, keys.toSet().size)
        assertEquals(keys[0], "1790963401997:${"TTS 预合成完成".hashCode()}")
        assertEquals(keys[1], "${keys[0]}#2")
    }

    @Test
    fun `distinct entries keep the plain timestamp key`() {
        val logs = listOf(entry(1L, "a"), entry(2L, "a"), entry(2L, "b"))

        assertEquals(
            listOf("1:${"a".hashCode()}", "2:${"a".hashCode()}", "2:${"b".hashCode()}"),
            ttsLogKeys(logs),
        )
    }

    @Test
    fun `a newly logged line does not renumber existing lines`() {
        val old = listOf(entry(1_000L, "第一条"), entry(1_000L, "第一条"), entry(900L, "更早"))
        val oldKeys = ttsLogKeys(old)
        val withNew = ttsLogKeys(listOf(entry(2_000L, "TTS 引擎切换")) + old)

        assertEquals(oldKeys, withNew.drop(1))
        assertEquals(withNew.size, withNew.toSet().size)
    }

    private fun entry(timestamp: Long, message: String) = TtsLogEntryUi(
        timestamp = timestamp,
        message = message,
        hasError = false,
        fullContent = message,
    )
}
