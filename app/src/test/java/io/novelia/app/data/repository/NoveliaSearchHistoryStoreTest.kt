package io.novelia.app.data.repository

import io.novelia.app.domain.search.SearchCommittedQuery
import io.novelia.app.domain.search.SearchTag
import io.novelia.app.domain.search.SearchTagPolarity
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class NoveliaSearchHistoryStoreTest {

    @Test
    fun `entity round trip keeps structured query`() {
        val query = SearchCommittedQuery(
            keyword = "刀剑",
            tags = listOf(
                SearchTag("百合", "百合"),
                SearchTag("NTR", "NTR", SearchTagPolarity.Exclude),
            ),
            tab = DiscoverSection.Wenku,
        )
        assertEquals(query, query.toEntity().toQuery())
    }

    @Test
    fun `tag only and keyword queries have different fingerprints`() {
        val keyword = SearchCommittedQuery(keyword = "刀剑")
        val tagged = SearchCommittedQuery(
            keyword = "刀剑",
            tags = listOf(SearchTag("百合", "百合")),
        )
        assertNotEquals(keyword.historyFingerprint, tagged.historyFingerprint)
    }
}
