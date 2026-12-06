package io.novelia.app.domain.search

object SearchQueryCompiler {

    private val specialKeywordChars = charArrayOf('-', '|', '$', '"', '(', ')')

    fun quoteKeywordIfNeeded(keyword: String): String {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.none { it in specialKeywordChars }) return trimmed
        val stripped = trimmed.replace("\"", "")
        return "\"$stripped\""
    }

    fun toApiQuery(query: SearchCommittedQuery): String {
        val raw = when (query.mode) {
            SearchEditMode.Advanced -> query.advancedRaw.trim()
            SearchEditMode.Simple -> compileSimple(query.keyword, query.tags)
        }
        if (raw.isEmpty()) return ""
        // Normalize so bare OR chains become parenthesized for the upstream API.
        return SearchQueryParser.parse(raw).toApiQuery()
    }

    fun simpleToAdvancedRaw(query: SearchCommittedQuery): String {
        return compileSimple(query.keyword, query.tags)
    }

    fun tryParseSimple(
        raw: String,
        lookupSrc: (String) -> String?,
    ): SearchCommittedQuery? {
        val input = raw.trim()
        if (input.isEmpty()) return SearchCommittedQuery()
        if (input.any { it == '|' || it == '(' || it == ')' }) return null

        val tokens = tokenize(input) ?: return null
        val tags = mutableListOf<SearchTag>()
        val leftover = mutableListOf<String>()
        for (token in tokens) {
            when {
                token.startsWith("-") && token.endsWith("$") && token.length > 2 -> {
                    val src = token.substring(1, token.length - 1)
                    val dst = lookupSrc(src) ?: return null
                    tags += SearchTag(src = src, dst = dst, polarity = SearchTagPolarity.Exclude)
                }
                token.endsWith("$") && token.length > 1 && !token.startsWith("-") -> {
                    val src = token.dropLast(1)
                    val dst = lookupSrc(src) ?: return null
                    tags += SearchTag(src = src, dst = dst, polarity = SearchTagPolarity.Include)
                }
                token.contains('$') || token.startsWith("-") -> return null
                else -> leftover += unquote(token)
            }
        }
        return SearchCommittedQuery(
            mode = SearchEditMode.Simple,
            keyword = leftover.joinToString(" ").trim(),
            tags = tags,
        )
    }

    private fun compileSimple(keyword: String, tags: List<SearchTag>): String {
        val parts = ArrayList<String>(tags.size + 1)
        val quoted = quoteKeywordIfNeeded(keyword)
        if (quoted.isNotEmpty()) parts += quoted
        tags.forEach { tag ->
            val src = tag.src.trim()
            if (src.isEmpty()) return@forEach
            val body = if (src.endsWith("$")) src else "$src$"
            parts += if (tag.polarity == SearchTagPolarity.Exclude) "-$body" else body
        }
        return parts.joinToString(" ")
    }

    private fun tokenize(input: String): List<String>? {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        input.forEach { ch ->
            when {
                ch == '"' -> {
                    current.append(ch)
                    inQuotes = !inQuotes
                }
                ch.isWhitespace() && !inQuotes -> {
                    if (current.isNotEmpty()) {
                        tokens += current.toString()
                        current.clear()
                    }
                }
                else -> current.append(ch)
            }
        }
        if (inQuotes) return null
        if (current.isNotEmpty()) tokens += current.toString()
        return tokens
    }

    private fun unquote(token: String): String {
        return if (token.length >= 2 && token.startsWith('"') && token.endsWith('"')) {
            token.substring(1, token.length - 1)
        } else {
            token
        }
    }
}
