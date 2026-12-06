package io.novelia.app.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchQueryCompilerTest {

    private val dict = mapOf(
        "ロリ" to "萝莉",
        "百合" to "百合",
        "NTR" to "NTR",
        "異世界転生" to "异世界转生",
    )

    @Test
    fun quote_leaves_plain_text() {
        assertEquals("", SearchQueryCompiler.quoteKeywordIfNeeded("  "))
        assertEquals("刀剑", SearchQueryCompiler.quoteKeywordIfNeeded("  刀剑  "))
    }

    @Test
    fun quote_wraps_special_characters() {
        assertEquals("\"-NTR\"", SearchQueryCompiler.quoteKeywordIfNeeded("-NTR"))
        assertEquals("\"A|B\"", SearchQueryCompiler.quoteKeywordIfNeeded("A|B"))
        assertEquals("\"foo$\"", SearchQueryCompiler.quoteKeywordIfNeeded("foo$"))
        assertEquals("\"foo(bar)\"", SearchQueryCompiler.quoteKeywordIfNeeded("foo(bar)"))
        assertEquals("\"say hi\"", SearchQueryCompiler.quoteKeywordIfNeeded("say \"hi\""))
    }

    @Test
    fun simple_empty_query_is_blank() {
        assertEquals("", SearchQueryCompiler.toApiQuery(SearchCommittedQuery()))
    }

    @Test
    fun simple_keyword_only() {
        val query = SearchCommittedQuery(keyword = "  刀剑  ")
        assertEquals("刀剑", SearchQueryCompiler.toApiQuery(query))
    }

    @Test
    fun simple_tags_only() {
        val query = SearchCommittedQuery(
            tags = listOf(
                SearchTag("ロリ", "萝莉"),
                SearchTag("NTR", polarity = SearchTagPolarity.Exclude),
            ),
        )
        assertEquals("ロリ$ -NTR$", SearchQueryCompiler.toApiQuery(query))
    }

    @Test
    fun simple_keyword_and_tags() {
        val query = SearchCommittedQuery(
            keyword = "小说",
            tags = listOf(
                SearchTag("百合", "百合"),
                SearchTag("NTR", polarity = SearchTagPolarity.Exclude),
            ),
        )
        assertEquals("小说 百合$ -NTR$", SearchQueryCompiler.toApiQuery(query))
    }

    @Test
    fun simple_quotes_special_keyword() {
        val query = SearchCommittedQuery(
            keyword = "foo-bar",
            tags = listOf(SearchTag("百合", "百合")),
        )
        assertEquals("\"foo-bar\" 百合$", SearchQueryCompiler.toApiQuery(query))
    }

    @Test
    fun advanced_parenthesizes_or_chains_for_api() {
        val query = SearchCommittedQuery(
            mode = SearchEditMode.Advanced,
            advancedRaw = "  百合$|ロリ$ -NTR$  ",
        )
        assertEquals("(百合$|ロリ$) -NTR$", SearchQueryCompiler.toApiQuery(query))
    }

    @Test
    fun simple_to_advanced_matches_api_query() {
        val query = SearchCommittedQuery(
            keyword = "小说",
            tags = listOf(
                SearchTag("異世界転生", "异世界转生"),
                SearchTag("NTR", polarity = SearchTagPolarity.Exclude),
            ),
        )
        assertEquals(
            SearchQueryCompiler.toApiQuery(query),
            SearchQueryCompiler.simpleToAdvancedRaw(query),
        )
    }

    @Test
    fun parse_plain_keyword() {
        val parsed = SearchQueryCompiler.tryParseSimple("刀剑", ::lookup)!!
        assertEquals("刀剑", parsed.keyword)
        assertEquals(emptyList<SearchTag>(), parsed.tags)
        assertEquals(SearchEditMode.Simple, parsed.mode)
    }

    @Test
    fun parse_tags_and_keyword() {
        val parsed = SearchQueryCompiler.tryParseSimple("小说 百合$ -NTR$", ::lookup)!!
        assertEquals("小说", parsed.keyword)
        assertEquals(
            listOf(
                SearchTag("百合", "百合"),
                SearchTag("NTR", "NTR", SearchTagPolarity.Exclude),
            ),
            parsed.tags,
        )
    }

    @Test
    fun parse_quoted_keyword_round_trips() {
        val query = SearchCommittedQuery(
            keyword = "foo-bar",
            tags = listOf(SearchTag("百合", "百合")),
        )
        val raw = SearchQueryCompiler.simpleToAdvancedRaw(query)
        val parsed = SearchQueryCompiler.tryParseSimple(raw, ::lookup)!!
        assertEquals("foo-bar", parsed.keyword)
        assertEquals(listOf(SearchTag("百合", "百合")), parsed.tags)
    }

    @Test
    fun parse_rejects_or_and_groups() {
        assertNull(SearchQueryCompiler.tryParseSimple("百合$|NTR$", ::lookup))
        assertNull(SearchQueryCompiler.tryParseSimple("(百合$)", ::lookup))
    }

    @Test
    fun parse_rejects_unknown_tag_token() {
        assertNull(SearchQueryCompiler.tryParseSimple("unknown$", ::lookup))
        assertNull(SearchQueryCompiler.tryParseSimple("-NTR", ::lookup))
        assertNull(SearchQueryCompiler.tryParseSimple("\"unclosed", ::lookup))
    }

    @Test
    fun empty_query_fingerprint_is_stable() {
        assertEquals(
            SearchCommittedQuery().queryFingerprint,
            SearchCommittedQuery(keyword = "", tags = emptyList()).queryFingerprint,
        )
    }

    private fun lookup(src: String): String? = dict[src]
}
