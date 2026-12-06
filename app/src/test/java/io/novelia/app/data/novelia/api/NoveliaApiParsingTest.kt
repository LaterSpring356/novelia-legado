package io.novelia.app.data.novelia.api

import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoveliaApiParsingTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `parses iso8601 timestamps with the fractional digits seen upstream`() {
        // 实测小数位 1/2/3/6 位都出现过；ISO_INSTANT 支持 0-9 位。
        assertEquals(1739734288672L, "2025-02-16T19:31:28.672Z".toEpochMillis())
        assertEquals(1788475840770L, "2026-09-03T22:50:40.77Z".toEpochMillis())
        assertEquals(1786222286252L, "2026-08-08T20:51:26.252Z".toEpochMillis())
        assertEquals(1791613331263L, "2026-10-10T06:22:11.263473Z".toEpochMillis())
        assertEquals(1791558653337L, "2026-10-09T15:10:53.337197Z".toEpochMillis())
    }

    @Test
    fun `bad timestamps fall back to null instead of throwing`() {
        // 一条坏时间不能毁掉整页。
        assertNull(null.toEpochMillis())
        assertNull("".toEpochMillis())
        assertNull("   ".toEpochMillis())
        assertNull("not-a-time".toEpochMillis())
        assertNull("2026-10-10".toEpochMillis())
        assertNull("2026-13-45T99:99:99Z".toEpochMillis())
    }

    @Test
    fun `decodes numeric ids and times from a live external comment payload`() {
        val raw = """
            {"total":22,"items":[
              {"id":204770,"subjectKey":"wenku-672cdd23dcc937185eb694cf","rootId":null,
               "content":"::: star 3.5","authorId":94563,"authorUsername":"mishell",
               "authorBlocked":false,"status":0,
               "createdAt":"2026-09-03T22:50:40.77Z","updatedAt":"2026-09-03T22:50:40.77Z",
               "replyCount":1,"replies":{"total":1,"items":[
                 {"id":296078,"subjectKey":"wenku-672cdd23dcc937185eb694cf","rootId":204770,
                  "content":"reply","authorId":94563,"authorUsername":"mishell","authorBlocked":false,
                  "status":2,"createdAt":"2026-09-03T23:02:30.611Z",
                  "updatedAt":"2026-09-03T23:02:30.611Z","replyCount":0,"replies":{"total":0,"items":[]}}
               ]}}
            ]}
        """.trimIndent()

        val dto = json.decodeFromString(ExternalCommentListDto.serializer(), raw)

        assertEquals(22, dto.total)
        val top = dto.items.single()
        assertEquals("204770", top.id)
        assertEquals("94563", top.authorId)
        assertNull(top.rootId)
        assertEquals("mishell", top.authorUsername)
        assertEquals(1788475840770L, top.createdAt.toEpochMillis())
        assertEquals(1, top.replyCount)

        val reply = top.replies!!.items.single()
        assertEquals("296078", reply.id)
        assertEquals("204770", reply.rootId)
        assertEquals(2, reply.status)
        // 空信封 {"total":0,"items":[]} 与缺失字段都要能解。
        val replyEnvelope = requireNotNull(reply.replies)
        assertTrue(replyEnvelope.items.isEmpty())
        assertEquals(0, replyEnvelope.total)
    }

    @Test
    fun `accepts ids encoded as json strings as well as numbers`() {
        val dto = json.decodeFromString(
            ExternalCommentDto.serializer(),
            """{"id":"380","rootId":"12","authorId":"7"}""",
        )
        assertEquals("380", dto.id)
        assertEquals("12", dto.rootId)
        assertEquals("7", dto.authorId)
    }

    @Test
    fun `parses attention status and defaults missing strikes safely`() {
        val unread = json.decodeFromString(
            AttentionStatusDto.serializer(),
            """{"strikes":{"hasUnread":true}}""",
        )
        val read = json.decodeFromString(
            AttentionStatusDto.serializer(),
            """{"strikes":{"hasUnread":false}}""",
        )
        val missing = json.decodeFromString(AttentionStatusDto.serializer(), "{}")

        assertTrue(unread.strikes?.hasUnread == true)
        assertEquals(false, read.strikes?.hasUnread)
        assertNull(missing.strikes)
    }

    @Test
    fun `otp dto includes token only when provided`() {
        assertEquals(
            """{"email":"a@example.com","type":"verify"}""",
            Json { explicitNulls = false }.encodeToString(
                OtpRequestDto.serializer(),
                OtpRequestDto("a@example.com", "verify"),
            ),
        )
        assertEquals(
            """{"email":"a@example.com","type":"verify","turnstileToken":"token"}""",
            Json.encodeToString(
                OtpRequestDto.serializer(),
                OtpRequestDto("a@example.com", "verify", "token"),
            ),
        )
    }
}
