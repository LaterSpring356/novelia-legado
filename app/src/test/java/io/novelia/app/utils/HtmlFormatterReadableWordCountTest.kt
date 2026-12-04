package io.novelia.app.utils

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 回归 #2242(b)：部分书源正文携带 `<img src="data:...;base64,…">`、内联 `<svg>` 等
 * 富文本源码，直接按 content.length 计字会把 Base64 全算进目录字数。
 */
class HtmlFormatterReadableWordCountTest {

    @Test
    fun `plain chinese text counts non-space chars`() {
        assertEquals(4, HtmlFormatter.countReadableTextLength("你好世界"))
        assertEquals(4, HtmlFormatter.countReadableTextLength("你 好\n世 界"))
    }

    @Test
    fun `inline base64 image does not inflate count`() {
        val base64 = "A".repeat(5000)
        val content = "<p>第一章正文</p><img src=\"data:image/png;base64,$base64\">"
        assertEquals(5, HtmlFormatter.countReadableTextLength(content))
    }

    @Test
    fun `closed svg block content excluded`() {
        val content = "<svg viewBox=\"0 0 1 1\"><path d=\"M0 0 L1 1 Z\"/></svg>正文两字"
        assertEquals(4, HtmlFormatter.countReadableTextLength(content))
    }

    @Test
    fun `unclosed svg swallows trailing vector data`() {
        val content = "开头两字<svg><path d=\"M0 0 L1 1 L2 2 Z\"/>"
        assertEquals(4, HtmlFormatter.countReadableTextLength(content))
    }

    @Test
    fun `html entities decoded and counted as text`() {
        // &amp; 解码为 &（1 字符）+ "你好" = 3
        assertEquals(3, HtmlFormatter.countReadableTextLength("&amp;你好"))
    }

    @Test
    fun `markdown image syntax excluded`() {
        val content = "![封面图](https://example.com/a.png?token=abc)实际八字实际八字"
        assertEquals(8, HtmlFormatter.countReadableTextLength(content))
    }

    @Test
    fun `fullwidth spaces and nbsp not counted`() {
        assertEquals(2, HtmlFormatter.countReadableTextLength("　a\u00a0b "))
    }

    @Test
    fun `null and blank return zero`() {
        assertEquals(0, HtmlFormatter.countReadableTextLength(null))
        assertEquals(0, HtmlFormatter.countReadableTextLength(""))
    }
}
