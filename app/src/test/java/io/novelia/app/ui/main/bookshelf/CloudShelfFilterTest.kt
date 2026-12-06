package io.novelia.app.ui.main.bookshelf

import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.ui.book.search.NoveliaProviders
import io.novelia.app.utils.GSON
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudShelfFilterTest {

    private val webUrl = "https://n.novelia.cc/api/novel/kakuyomu/n123"

    @Test
    fun wenku_listOnlyStatus_doesNotBlockNonR18WhenFilteringLightNovel() {
        // 列表同步只写 type→VAR_STATUS，无 VAR_LEVEL；不得因 STATUS 误杀
        val variable = vars(
            NoveliaBookMirror.VAR_STATUS to "连载中",
        )
        assertTrue(CloudWenkuFilter(level = 1).matches(variable))
    }

    @Test
    fun wenku_withLevel_matchesAliasExactly() {
        val variable = vars(
            NoveliaBookMirror.VAR_LEVEL to "一般向",
            NoveliaBookMirror.VAR_STATUS to "连载中",
        )
        assertTrue(CloudWenkuFilter(level = 1).matches(variable)) // 轻小说
        assertFalse(CloudWenkuFilter(level = 2).matches(variable)) // 轻文学
    }

    @Test
    fun wenku_withoutLevel_usesAttentionsCoarseSplit() {
        val plain = vars(NoveliaBookMirror.VAR_ATTENTIONS to "残酷描写")
        val r18 = vars(NoveliaBookMirror.VAR_ATTENTIONS to "R18,残酷描写")
        assertTrue(CloudWenkuFilter(level = 1).matches(plain))
        assertFalse(CloudWenkuFilter(level = 1).matches(r18))
        assertTrue(CloudWenkuFilter(level = 5).matches(r18))
        assertFalse(CloudWenkuFilter(level = 5).matches(plain))
    }

    @Test
    fun web_emptyAndFullProviders_notActiveForSource() {
        assertFalse(CloudWebFilter().isActive)
        assertFalse(CloudWebFilter().providersFilterActive)
        val all = NoveliaProviders.ALL.map { it.first }.toSet()
        val full = CloudWebFilter(providers = all)
        assertFalse(full.providersFilterActive)
        assertFalse(full.isActive)
        assertTrue(full.matches(null, webUrl))
        assertTrue(full.matches(null, "https://example.com/not-novelia"))
    }

    @Test
    fun web_partialProviders_filtersByUrl() {
        val filter = CloudWebFilter(providers = setOf("kakuyomu"))
        assertTrue(filter.providersFilterActive)
        assertTrue(filter.matches(null, webUrl))
        assertFalse(
            filter.matches(null, "https://n.novelia.cc/api/novel/syosetu/n999"),
        )
    }

    private fun vars(vararg pairs: Pair<String, String>): String =
        GSON.toJson(pairs.toMap())
}