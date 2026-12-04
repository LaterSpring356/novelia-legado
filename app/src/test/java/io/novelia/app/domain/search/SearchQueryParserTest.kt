package io.novelia.app.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryParserTest {

    @Test
    fun blank_query_is_empty() {
        assertTrue(SearchQueryParser.parse("").terms.isEmpty())
        assertTrue(SearchQueryParser.parse("   ").terms.isEmpty())
    }

    @Test
    fun single_word_is_include() {
        val query = SearchQueryParser.parse("ファンタジー$")
        assertEquals(listOf(QueryTerm.Include("ファンタジー$")), query.terms)
    }

    @Test
    fun spaces_join_includes_as_and() {
        val query = SearchQueryParser.parse("ファンタジー$ 異世界$")
        assertEquals(
            listOf(
                QueryTerm.Include("ファンタジー$"),
                QueryTerm.Include("異世界$"),
            ),
            query.terms,
        )
    }

    @Test
    fun pipe_marks_or_term() {
        val query = SearchQueryParser.parse("ファンタジー$ |転生$")
        assertEquals(
            listOf(
                QueryTerm.Include("ファンタジー$"),
                QueryTerm.Or("転生$"),
            ),
            query.terms,
        )
    }

    @Test
    fun attached_pipe_marks_or_term() {
        val query = SearchQueryParser.parse("ファンタジー$|転生$")
        assertEquals(
            listOf(
                QueryTerm.Include("ファンタジー$"),
                QueryTerm.Or("転生$"),
            ),
            query.terms,
        )
    }

    @Test
    fun leading_minus_marks_not_term() {
        val query = SearchQueryParser.parse("ファンタジー$ -R18")
        assertEquals(
            listOf(
                QueryTerm.Include("ファンタジー$"),
                QueryTerm.Not("R18"),
            ),
            query.terms,
        )
    }

    @Test
    fun quotes_mark_exact_term() {
        val query = SearchQueryParser.parse("\"hello world\"")
        assertEquals(listOf(QueryTerm.Exact("hello world")), query.terms)
    }

    @Test
    fun parentheses_mark_group() {
        val query = SearchQueryParser.parse("(ファンタジー$ |転生$)")
        assertEquals(
            listOf(
                QueryTerm.Group(
                    listOf(
                        QueryTerm.Include("ファンタジー$"),
                        QueryTerm.Or("転生$"),
                    ),
                ),
            ),
            query.terms,
        )
    }

    @Test
    fun api_query_parenthesizes_or_and_keeps_not() {
        val query = SearchQueryParser.parse("ファンタジー$ 異世界$ |転生$ -R18 転生")
        assertEquals("ファンタジー$ (異世界$|転生$) -R18 転生", query.toApiQuery())
    }

    @Test
    fun api_query_parenthesizes_attached_or_chain() {
        val query = SearchQueryParser.parse("百合$|ロリ$ -NTR$")
        assertEquals("(百合$|ロリ$) -NTR$", query.toApiQuery())
    }

    @Test
    fun api_query_keeps_grouped_or() {
        val query = SearchQueryParser.parse("(ファンタジー$ |転生$) -R18")
        assertEquals("(ファンタジー$|転生$) -R18", query.toApiQuery())
    }
}
