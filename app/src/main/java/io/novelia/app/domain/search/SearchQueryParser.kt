package io.novelia.app.domain.search

data class SearchQuery(
    val terms: List<QueryTerm>,
) {
    fun toApiQuery(): String = buildApiQuery(terms)

    fun notTexts(): List<String> = terms.flatMap { it.collectNotTexts() }
}

sealed interface QueryTerm {
    data class Include(val text: String) : QueryTerm
    data class Or(val text: String) : QueryTerm
    data class Not(val text: String) : QueryTerm
    data class Exact(val text: String) : QueryTerm
    data class Group(val terms: List<QueryTerm>) : QueryTerm
}

private fun QueryTerm.collectNotTexts(): List<String> = when (this) {
    is QueryTerm.Not -> listOf(text)
    is QueryTerm.Group -> terms.flatMap { it.collectNotTexts() }
    else -> emptyList()
}

/**
 * Serialize for Novelia `/novel` & `/wenku` `query`.
 *
 * Upstream returns an empty page for bare top-level OR like `百合$|ロリ$`;
 * OR chains must be parenthesized: `(百合$|ロリ$)`. Exclude terms (`-NTR$`) stay in the query.
 *
 * @param wrapOrChains when false (inside an existing group), emit `a|b` without an extra layer of `()`.
 */
private fun buildApiQuery(terms: List<QueryTerm>, wrapOrChains: Boolean = true): String {
    val parts = ArrayList<String>(terms.size)
    var index = 0
    while (index < terms.size) {
        when (val term = terms[index]) {
            is QueryTerm.Not -> {
                parts += "-${term.text}"
                index++
            }
            is QueryTerm.Group -> {
                val inner = buildApiQuery(term.terms, wrapOrChains = false)
                if (inner.isNotBlank()) parts += "($inner)"
                index++
            }
            is QueryTerm.Or -> {
                // Orphan leading OR — skip.
                index++
            }
            is QueryTerm.Include, is QueryTerm.Exact -> {
                val chain = StringBuilder(renderAtom(term))
                var next = index + 1
                while (next < terms.size && terms[next] is QueryTerm.Or) {
                    chain.append('|').append((terms[next] as QueryTerm.Or).text)
                    next++
                }
                parts += if (wrapOrChains && next > index + 1) {
                    "($chain)"
                } else {
                    chain.toString()
                }
                index = next
            }
        }
    }
    return parts.joinToString(" ")
}

private fun renderAtom(term: QueryTerm): String = when (term) {
    is QueryTerm.Include -> term.text
    is QueryTerm.Exact -> "\"${term.text}\""
    else -> ""
}

object SearchQueryParser {

    fun parse(raw: String): SearchQuery {
        val input = raw.trim()
        if (input.isEmpty()) return SearchQuery(emptyList())
        return SearchQuery(parseTerms(input))
    }

    private fun parseTerms(input: String): List<QueryTerm> {
        val terms = mutableListOf<QueryTerm>()
        var index = 0
        while (index < input.length) {
            while (index < input.length && input[index].isWhitespace()) {
                index++
            }
            if (index >= input.length) break

            val isOr = input[index] == '|'
            if (isOr) {
                if (terms.isEmpty()) {
                    index++
                    continue
                }
                index++
                while (index < input.length && input[index].isWhitespace()) {
                    index++
                }
                if (index >= input.length) break
            }

            val parsed = parseAtom(input, index) ?: break
            index = parsed.second
            val textOrGroup = parsed.first
            terms += when {
                textOrGroup is QueryTerm -> textOrGroup
                isOr -> QueryTerm.Or(textOrGroup as String)
                (textOrGroup as String).startsWith("-") && textOrGroup.length > 1 -> {
                    QueryTerm.Not(textOrGroup.drop(1))
                }
                else -> QueryTerm.Include(textOrGroup)
            }
        }
        return terms
    }

    private fun parseAtom(input: String, start: Int): Pair<Any, Int>? {
        if (start >= input.length) return null
        return when (input[start]) {
            '"' -> parseQuoted(input, start)
            '(' -> parseGroup(input, start)
            else -> parseBare(input, start)
        }
    }

    private fun parseQuoted(input: String, start: Int): Pair<QueryTerm.Exact, Int> {
        val end = input.indexOf('"', start + 1).takeIf { it >= 0 } ?: input.length
        val text = input.substring(start + 1, end)
        val next = if (end < input.length) end + 1 else end
        return QueryTerm.Exact(text) to next
    }

    private fun parseGroup(input: String, start: Int): Pair<QueryTerm.Group, Int> {
        var depth = 1
        var index = start + 1
        while (index < input.length && depth > 0) {
            when (input[index]) {
                '(' -> depth++
                ')' -> depth--
            }
            index++
        }
        val innerEnd = if (depth == 0) index - 1 else input.length
        val inner = input.substring(start + 1, innerEnd)
        return QueryTerm.Group(parseTerms(inner)) to index
    }

    private fun parseBare(input: String, start: Int): Pair<String, Int> {
        var index = start
        while (index < input.length && !input[index].isWhitespace() && input[index] != '|') {
            index++
        }
        return input.substring(start, index) to index
    }
}
