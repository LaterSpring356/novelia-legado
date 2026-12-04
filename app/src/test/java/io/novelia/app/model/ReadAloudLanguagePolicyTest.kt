package io.novelia.app.model

import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadAloudLanguagePolicyTest {

    @Test
    fun `resolveTarget follow follows primary language of mode`() {
        assertEquals(TtsLang.Zh, ReadAloudLanguagePolicy.resolveTarget(NoveliaWebLanguageMode.ZhJp, TtsReadLanguage.Follow))
        assertEquals(TtsLang.Jp, ReadAloudLanguagePolicy.resolveTarget(NoveliaWebLanguageMode.JpZh, TtsReadLanguage.Follow))
    }

    @Test
    fun `resolveTarget explicit language wins over mode`() {
        assertEquals(TtsLang.Zh, ReadAloudLanguagePolicy.resolveTarget(NoveliaWebLanguageMode.JpZh, TtsReadLanguage.Zh))
        assertEquals(TtsLang.Jp, ReadAloudLanguagePolicy.resolveTarget(NoveliaWebLanguageMode.ZhJp, TtsReadLanguage.Jp))
    }

    @Test
    fun `resolveTarget non bilingual mode never filters`() {
        NoveliaWebLanguageMode.entries
            .filter { !it.isBilingual }
            .forEach { mode ->
                TtsReadLanguage.entries.forEach { pref ->
                    assertNull(ReadAloudLanguagePolicy.resolveTarget(mode, pref))
                    assertNull(ReadAloudLanguagePolicy.resolveTarget(null, pref))
                }
            }
    }

    @Test
    fun `shouldRead zh-jp mode keeps primary zh and secondary jp by preference`() {
        val mode = NoveliaWebLanguageMode.ZhJp
        // 跟随主字段：读中文主段，跳过日文辅段
        assertTrue(ReadAloudLanguagePolicy.shouldRead(false, mode, TtsReadLanguage.Follow))
        assertFalse(ReadAloudLanguagePolicy.shouldRead(true, mode, TtsReadLanguage.Follow))
        // 只读日文：只读辅段
        assertFalse(ReadAloudLanguagePolicy.shouldRead(false, mode, TtsReadLanguage.Jp))
        assertTrue(ReadAloudLanguagePolicy.shouldRead(true, mode, TtsReadLanguage.Jp))
    }

    @Test
    fun `shouldRead jp-zh mode keeps primary jp and secondary zh by preference`() {
        val mode = NoveliaWebLanguageMode.JpZh
        assertTrue(ReadAloudLanguagePolicy.shouldRead(false, mode, TtsReadLanguage.Follow))
        assertFalse(ReadAloudLanguagePolicy.shouldRead(true, mode, TtsReadLanguage.Follow))
        assertFalse(ReadAloudLanguagePolicy.shouldRead(false, mode, TtsReadLanguage.Zh))
        assertTrue(ReadAloudLanguagePolicy.shouldRead(true, mode, TtsReadLanguage.Zh))
    }

    @Test
    fun `shouldRead non bilingual content always reads`() {
        NoveliaWebLanguageMode.entries
            .filter { !it.isBilingual }
            .forEach { mode ->
                assertTrue(ReadAloudLanguagePolicy.shouldRead(false, mode, TtsReadLanguage.Jp))
                assertTrue(ReadAloudLanguagePolicy.shouldRead(true, mode, TtsReadLanguage.Jp))
            }
        assertTrue(ReadAloudLanguagePolicy.shouldRead(false, null, TtsReadLanguage.Jp))
    }

    @Test
    fun `fromWire unknown value falls back to follow`() {
        assertEquals(TtsReadLanguage.Follow, TtsReadLanguage.fromWire(null))
        assertEquals(TtsReadLanguage.Follow, TtsReadLanguage.fromWire("whatever"))
        assertEquals(TtsReadLanguage.Jp, TtsReadLanguage.fromWire("jp"))
    }
}
