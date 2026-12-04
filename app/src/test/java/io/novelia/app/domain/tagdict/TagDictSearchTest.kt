package io.novelia.app.domain.tagdict

import io.novelia.app.data.tagdict.TagDictDao
import io.novelia.app.data.tagdict.TagDictEntity
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Test

class TagDictSearchTest {
    private val entries = listOf(
        TagDictEntity("異世界", "异世界", ""),
        TagDictEntity("ファンタジー", "奇幻", ""),
        TagDictEntity("幻想", "奇幻", ""),
    )
    private val repository = TagDictRepository(
        Proxy.newProxyInstance(TagDictDao::class.java.classLoader, arrayOf(TagDictDao::class.java)) { _, method, _ ->
            check(method.name == "getAllEnabled") { "Search must not modify the dictionary: ${method.name}" }
            entries
        } as TagDictDao,
    )

    @Test
    fun translatedLabelResolvesToOriginalWithoutChangingDictionary() {
        assertEquals("異世界", repository.sourceTagForSearch("异世界", listOf("異世界")))
        assertEquals(3, repository.count())
    }

    @Test
    fun ambiguousTranslationUsesTheActualBookTag() {
        assertEquals("幻想", repository.sourceTagForSearch("奇幻", listOf("幻想")))
    }

    @Test
    fun originalAndUnknownLabelsRemainUsableWithoutDictionarySuggestions() {
        assertEquals("異世界", repository.sourceTagForSearch("異世界$", listOf("異世界")))
        assertEquals("新标签", repository.sourceTagForSearch("新标签", emptyList()))
    }
}
