package io.novelia.app.domain.tagdict

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagFilterMatcherTest {

    @Test
    fun include_requires_all_selected_tags() {
        val tags = listOf("ファンタジー", "異世界", "転生")
        assertTrue(TagFilterMatcher.matches(tags, include = setOf("ファンタジー", "異世界"), exclude = emptySet()))
        assertFalse(TagFilterMatcher.matches(tags, include = setOf("ファンタジー", "日常"), exclude = emptySet()))
    }

    @Test
    fun exclude_rejects_any_matching_tag() {
        val tags = listOf("ファンタジー", "R18")
        assertFalse(TagFilterMatcher.matches(tags, include = emptySet(), exclude = setOf("R18")))
        assertTrue(TagFilterMatcher.matches(tags, include = emptySet(), exclude = setOf("日常")))
    }
}
