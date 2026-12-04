package io.novelia.app.ui.main.novelia.editor

import io.novelia.app.R

object MarkdownPaletteApply {
    fun apply(
        actionId: String,
        value: MarkdownEditorValue,
        stringResolver: ((Int) -> String)? = null,
    ): MarkdownEditorValue {
        val action = MarkdownPaletteCatalog.action(actionId) ?: return value
        return apply(action, value, stringResolver)
    }

    fun apply(
        action: PaletteAction,
        value: MarkdownEditorValue,
        stringResolver: ((Int) -> String)? = null,
    ): MarkdownEditorValue {
        val normalized = value.withSelection(value.selectionMin, value.selectionMax)
        return when (val spec = action.spec) {
            is PaletteSpec.ToggleWrap -> applyToggleWrap(normalized, spec, stringResolver)
            is PaletteSpec.LinePrefix -> applyLinePrefix(normalized, spec)
            is PaletteSpec.LinePrefixCycle -> applyLinePrefixCycle(normalized, spec)
            is PaletteSpec.BlockFence -> applyBlockFence(normalized, spec, stringResolver)
            is PaletteSpec.InsertSnippet -> applyInsertSnippet(normalized, action.id, spec, stringResolver)
        }
    }

    private fun applyToggleWrap(
        value: MarkdownEditorValue,
        spec: PaletteSpec.ToggleWrap,
        stringResolver: ((Int) -> String)?,
    ): MarkdownEditorValue {
        val text = value.text
        val start = value.selectionMin
        val end = value.selectionMax
        val before = spec.before
        val after = spec.after

        val canUnwrap = start >= before.length &&
            end + after.length <= text.length &&
            text.regionMatches(start - before.length, before, 0, before.length) &&
            text.regionMatches(end, after, 0, after.length) &&
            !isAmbiguousMarkerEdge(text, start, end, before, after)

        if (canUnwrap) {
            val newText = text.removeRange(end, end + after.length)
                .removeRange(start - before.length, start)
            val newStart = start - before.length
            val newEnd = end - before.length
            return MarkdownEditorValue(newText, newStart, newEnd)
        }

        if (start == end) {
            val inner = resolveString(spec.placeholderRes, spec.placeholder, stringResolver)
            val insertion = before + inner + after
            val newText = text.replaceRange(start, end, insertion)
            val selStart = start + before.length
            return MarkdownEditorValue(newText, selStart, selStart + inner.length)
        }

        val selected = text.substring(start, end)
        val insertion = before + selected + after
        val newText = text.replaceRange(start, end, insertion)
        val newStart = start + before.length
        val newEnd = newStart + selected.length
        return MarkdownEditorValue(newText, newStart, newEnd)
    }

    /**
     * Avoid treating the inner `*` of `**bold**` as italic markers.
     */
    private fun isAmbiguousMarkerEdge(
        text: String,
        start: Int,
        end: Int,
        before: String,
        after: String,
    ): Boolean {
        if (before != "*" || after != "*") return false
        val outerBefore = start - before.length
        val outerAfter = end + after.length
        if (outerBefore > 0 && text[outerBefore - 1] == '*') return true
        if (outerAfter < text.length && text[outerAfter] == '*') return true
        return false
    }

    private fun applyLinePrefix(
        value: MarkdownEditorValue,
        spec: PaletteSpec.LinePrefix,
    ): MarkdownEditorValue {
        if (value.text.isEmpty()) {
            val insertion = spec.prefix
            return MarkdownEditorValue(insertion, insertion.length, insertion.length)
        }
        val range = lineSpan(value)
        val block = value.text.substring(range.start, range.endExclusive)
        val lines = block.split('\n')
        val allPrefixed = lines.isNotEmpty() && lines.all { line ->
            line.isEmpty() || matchesLinePrefix(line, spec.prefix)
        }
        val newLines = lines.map { line ->
            when {
                line.isEmpty() -> line
                allPrefixed -> line.removePrefix(spec.prefix)
                matchesLinePrefix(line, spec.prefix) -> line
                isTaskListLine(line) && spec.prefix == "- " -> line
                else -> spec.prefix + line
            }
        }
        return replaceLineBlock(value, range, newLines.joinToString("\n"))
    }

    private fun isTaskListLine(line: String): Boolean =
        line.startsWith("- [ ] ") || line.startsWith("- [x] ") || line.startsWith("- [X] ")

    private fun matchesLinePrefix(line: String, prefix: String): Boolean {
        if (!line.startsWith(prefix)) return false
        // Do not treat task-list lines as unordered-list prefixed.
        if (prefix == "- " && isTaskListLine(line)) {
            return false
        }
        return true
    }

    private fun applyLinePrefixCycle(
        value: MarkdownEditorValue,
        spec: PaletteSpec.LinePrefixCycle,
    ): MarkdownEditorValue {
        if (spec.prefixes.isEmpty()) return value
        if (value.text.isEmpty()) {
            val first = spec.prefixes.firstOrNull { it.isNotEmpty() }.orEmpty()
            return MarkdownEditorValue(first, first.length, first.length)
        }
        val range = lineSpan(value)
        val block = value.text.substring(range.start, range.endExclusive)
        val lines = block.split('\n')
        if (lines.isEmpty()) return value

        val first = lines[0]
        val known = spec.prefixes.filter { it.isNotEmpty() }.sortedByDescending { it.length }
        val currentIndex = known.indexOfFirst { first.startsWith(it) }.let { idx ->
            if (idx < 0) -1 else spec.prefixes.indexOf(known[idx])
        }
        val nextPrefix = if (currentIndex < 0) {
            spec.prefixes.first { it.isNotEmpty() }
        } else {
            val nextIdx = (currentIndex + 1) % spec.prefixes.size
            spec.prefixes[nextIdx]
        }

        fun stripKnown(line: String): String {
            for (p in known) {
                if (line.startsWith(p)) return line.removePrefix(p)
            }
            return line
        }

        val newLines = lines.map { line ->
            if (line.isEmpty()) return@map line
            val stripped = stripKnown(line)
            if (nextPrefix.isEmpty()) stripped else nextPrefix + stripped
        }
        return replaceLineBlock(value, range, newLines.joinToString("\n"))
    }

    private fun applyBlockFence(
        value: MarkdownEditorValue,
        spec: PaletteSpec.BlockFence,
        stringResolver: ((Int) -> String)?,
    ): MarkdownEditorValue {
        val text = value.text
        val start = value.selectionMin
        val end = value.selectionMax
        val open = resolveString(spec.openLineRes, spec.openLine, stringResolver)
        val close = spec.closeLine
        val placeholder = resolveString(spec.placeholderRes, spec.placeholder, stringResolver)

        if (start == end) {
            val needsLead = start > 0 && text[start - 1] != '\n'
            val lead = if (needsLead) "\n" else ""
            val body = placeholder
            val insertion = "$lead$open\n$body\n$close"
            val newText = text.replaceRange(start, end, insertion)
            val bodyStart = start + lead.length + open.length + 1
            val bodyEnd = bodyStart + body.length
            return MarkdownEditorValue(newText, bodyStart, bodyEnd)
        }

        val selected = text.substring(start, end)
        val needsLead = start > 0 && text[start - 1] != '\n'
        val lead = if (needsLead) "\n" else ""
        val needsTrail = end < text.length && text[end] != '\n'
        val trail = if (needsTrail) "\n" else ""
        val insertion = "$lead$open\n$selected\n$close$trail"
        val newText = text.replaceRange(start, end, insertion)
        val bodyStart = start + lead.length + open.length + 1
        val bodyEnd = bodyStart + selected.length
        return MarkdownEditorValue(newText, bodyStart, bodyEnd)
    }

    private fun resolveString(
        resourceId: Int?,
        fallback: String,
        resolver: ((Int) -> String)?,
    ): String = if (resourceId != null && resolver != null) resolver(resourceId) else fallback

    private fun applyInsertSnippet(
        value: MarkdownEditorValue,
        actionId: String,
        spec: PaletteSpec.InsertSnippet,
        stringResolver: ((Int) -> String)?,
    ): MarkdownEditorValue {
        val text = value.text
        val start = value.selectionMin
        val end = value.selectionMax

        if (actionId == PaletteActionIds.Link) {
            val title = if (start != end) {
                text.substring(start, end)
            } else {
                resolveString(R.string.ui_markdown_link_title, "title", stringResolver)
            }
            val snippet = "[$title](url)"
            val newText = text.replaceRange(start, end, snippet)
            val urlStart = start + 1 + title.length + 2
            val urlEnd = urlStart + 3
            return MarkdownEditorValue(newText, urlStart, urlEnd)
        }

        val snippet = resolveString(spec.snippetRes, spec.snippet, stringResolver)
        var lead = ""
        var trail = ""
        if (spec.preferLeadingNewline) {
            if (actionId == PaletteActionIds.HorizontalRule || actionId == PaletteActionIds.Table) {
                if (start > 0) {
                    val prev = text[start - 1]
                    lead = when {
                        prev != '\n' -> "\n\n"
                        start >= 2 && text[start - 2] != '\n' -> "\n"
                        else -> ""
                    }
                }
            } else if (start > 0 && text[start - 1] != '\n') {
                lead = "\n"
            }
        }
        if (spec.preferTrailingNewline) {
            if (end < text.length && text[end] != '\n') {
                trail = if (actionId == PaletteActionIds.HorizontalRule || actionId == PaletteActionIds.Table) {
                    "\n\n"
                } else {
                    "\n"
                }
            } else if (end == text.length) {
                trail = "\n"
            }
        }

        val insertion = lead + snippet + trail
        val newText = text.replaceRange(start, end, insertion)
        val base = start + lead.length
        val selStart = base + spec.selectStartOffset.coerceIn(0, snippet.length)
        val selEnd = base + spec.selectEndOffset.coerceIn(0, snippet.length)
        return MarkdownEditorValue(newText, selStart, selEnd)
    }

    /** Half-open [start, endExclusive) covering lines under the selection. */
    private data class LineSpan(val start: Int, val endExclusive: Int)

    private fun lineSpan(value: MarkdownEditorValue): LineSpan {
        val text = value.text
        if (text.isEmpty()) return LineSpan(0, 0)
        val start = value.selectionMin
        var end = value.selectionMax
        if (end > start && end > 0 && text.getOrNull(end - 1) == '\n') {
            end -= 1
        }
        val lineStart = if (start == 0) {
            0
        } else {
            val idx = text.lastIndexOf('\n', start - 1)
            if (idx < 0) 0 else idx + 1
        }
        val lineEnd = text.indexOf('\n', end.coerceAtMost(text.length)).let { idx ->
            if (idx < 0) text.length else idx
        }
        return LineSpan(lineStart, lineEnd.coerceAtLeast(lineStart))
    }

    private fun replaceLineBlock(
        value: MarkdownEditorValue,
        range: LineSpan,
        newBlock: String,
    ): MarkdownEditorValue {
        val newText = value.text.replaceRange(range.start, range.endExclusive, newBlock)
        val newEnd = range.start + newBlock.length
        return MarkdownEditorValue(newText, range.start, newEnd)
    }
}
