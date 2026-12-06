package io.novelia.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 上游 e42d75499b 行为移植配套：utteranceId 必须编码播放会话号，
 * 旧会话（暂停/停止/换章后迟到）的回调才能被 isCurrentUtterance 拒收。
 */
class TTSReadAloudUtteranceIdTest {

    @Test
    fun utteranceIdBindsPlaybackSessionAndParagraphIndex() {
        assertEquals("Legado3:7", ttsUtteranceId("Legado", 3, 7))
        assertEquals(7, ttsCueIndex("Legado", 3, "Legado3:7"))
    }

    @Test
    fun utteranceIdChangesWithSessionSoStaleCallbacksAreRejected() {
        // 同一段落下标, 会话号递增后 id 不同:
        // 旧会话(暂停/停止/换章后迟到)的 onDone 不会命中新队列
        val current = ttsUtteranceId("Legado", 5, 0)
        assertNotEquals(current, ttsUtteranceId("Legado", 6, 0))
        // 不同段落下标在同会话内仍然可区分
        assertNotEquals(current, ttsUtteranceId("Legado", 5, 1))
    }

    @Test
    fun cueParserRejectsOtherSessionsAndMalformedIds() {
        assertNull(ttsCueIndex("Legado", 6, ttsUtteranceId("Legado", 5, 0)))
        assertNull(ttsCueIndex("Legado", 5, "Legado5:not-a-number"))
        assertNull(ttsCueIndex("Legado", 5, "Other5:0"))
    }
}
