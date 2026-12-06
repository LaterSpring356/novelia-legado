package io.novelia.app.model.cache

class CacheDownloadQueue {

    private class IntRangeSet {
        private val ranges = mutableListOf<IntRange>()

        fun contains(value: Int): Boolean {
            return ranges.any { value in it }
        }

        fun add(value: Int) {
            addRange(value, value)
        }

        fun addRange(start: Int, end: Int) {
            if (end < start) return
            var newStart = start
            var newEnd = end
            var index = 0
            while (index < ranges.size) {
                val range = ranges[index]
                if (newEnd + 1 < range.first) break
                if (newStart > range.last + 1) {
                    index++
                    continue
                }
                newStart = minOf(newStart, range.first)
                newEnd = maxOf(newEnd, range.last)
                ranges.removeAt(index)
            }
            ranges.add(index, newStart..newEnd)
        }

        fun remove(value: Int) {
            val index = ranges.indexOfFirst { value in it }
            if (index < 0) return
            val range = ranges.removeAt(index)
            if (range.first < value) {
                ranges.add(index, range.first until value)
            }
            if (value < range.last) {
                ranges.add(index + if (range.first < value) 1 else 0, value + 1..range.last)
            }
        }

        fun removeRange(start: Int, end: Int) {
            if (end < start) return
            var index = 0
            while (index < ranges.size) {
                val range = ranges[index]
                if (range.last < start) {
                    index++
                    continue
                }
                if (range.first > end) break
                ranges.removeAt(index)
                if (range.first < start) {
                    ranges.add(index, range.first until start)
                    index++
                }
                if (end < range.last) {
                    ranges.add(index, end + 1..range.last)
                    break
                }
            }
        }

        fun clear() {
            ranges.clear()
        }

        fun countInRange(start: Int, end: Int, excluding: IntRangeSet? = null): Int {
            if (end < start) return 0
            var count = 0
            ranges.forEach { range ->
                val overlapStart = maxOf(start, range.first)
                val overlapEnd = minOf(end, range.last)
                if (overlapEnd >= overlapStart) {
                    count += overlapEnd - overlapStart + 1
                    if (excluding != null) {
                        count -= excluding.countInRange(overlapStart, overlapEnd)
                    }
                }
            }
            return count
        }
    }

    private data class RangeCursor(
        val start: Int,
        val end: Int,
        var next: Int = start,
    ) {
        fun contains(index: Int): Boolean = index in next..end
    }

    private val ranges = ArrayDeque<RangeCursor>()
    private val indices = linkedSetOf<Int>()
    private val emittedIndices = IntRangeSet()
    private val removedIndices = IntRangeSet()

    fun enqueue(request: CacheDownloadRequest) {
        enqueue(request.selection)
    }

    fun enqueue(selection: ChapterSelection) {
        when (selection) {
            is ChapterSelection.Range -> addRange(selection.start, selection.end)
            is ChapterSelection.Indices -> addIndices(selection.values)
            is ChapterSelection.Single -> addIndex(selection.index)
        }
    }

    fun next(bookUrl: String, runningIndices: Set<Int>): CacheDownloadCandidate? {
        while (indices.isNotEmpty()) {
            // 再次请求正在执行的章节必须等完成后复核，不能被调度器吞掉。
            val index = indices.firstOrNull { it !in runningIndices } ?: break
            indices.remove(index)
            if (emittedIndices.contains(index)) continue
            emittedIndices.add(index)
            return CacheDownloadCandidate(bookUrl, index)
        }

        while (ranges.isNotEmpty()) {
            val cursor = ranges.first()
            while (cursor.next <= cursor.end) {
                val index = cursor.next++
                if (removedIndices.contains(index) || emittedIndices.contains(index)) {
                    continue
                }
                if (index in runningIndices) {
                    indices.add(index)
                    continue
                }
                emittedIndices.add(index)
                return CacheDownloadCandidate(bookUrl, index)
            }
            ranges.removeFirst()
        }
        return null
    }

    fun hasLaunchableChapter(runningIndices: Set<Int>): Boolean {
        if (indices.any { it !in runningIndices && !emittedIndices.contains(it) }) return true
        for (interval in mergedPendingRanges()) {
            val available = pendingCountIn(interval)
            if (available <= 0) continue
            if (runningIndices.isEmpty()) return true
            // running 中的章节若仍在区间内，只是在等待完成后复核，不算可启动。
            var blocked = 0
            runningIndices.forEach { index ->
                if (index in interval &&
                    !emittedIndices.contains(index) &&
                    !removedIndices.contains(index)
                ) {
                    blocked++
                }
            }
            if (available > blocked) return true
        }
        return false
    }

    fun removeChapter(index: Int): Boolean {
        val removed = indices.remove(index) || isWaiting(index)
        removedIndices.add(index)
        return removed
    }

    fun clear() {
        ranges.clear()
        indices.clear()
        emittedIndices.clear()
        removedIndices.clear()
    }

    fun snapshot(): CacheDownloadQueueSnapshot {
        return CacheDownloadQueueSnapshot(waitingCount = waitingCount())
    }

    fun waitingCount(): Int {
        val indexSet = indices.filterNot { emittedIndices.contains(it) }.toHashSet()
        var count = indexSet.size
        for (interval in mergedPendingRanges()) {
            // 区间中已在 indexSet 里的位置已由 count 计入，这里扣掉避免重复。
            count += pendingCountIn(interval, indexSet)
        }
        return count
    }

    /**
     * 各 range 游标剩余区间的并集（相邻区间一并合并）。
     *
     * 计数与可启动判定按区间算，避免每次按章节数线性扫描；整书缓存时不会退化成 O(N²)。
     */
    private fun mergedPendingRanges(): List<IntRange> {
        if (ranges.isEmpty()) return emptyList()
        if (ranges.size == 1) {
            val cursor = ranges.first()
            return if (cursor.next <= cursor.end) listOf(cursor.next..cursor.end) else emptyList()
        }
        val sorted = ranges.asSequence()
            .filter { it.next <= it.end }
            .map { it.next..it.end }
            .sortedBy { it.first }
            .toList()
        if (sorted.isEmpty()) return emptyList()
        val merged = ArrayList<IntRange>(sorted.size)
        var start = sorted[0].first
        var end = sorted[0].last
        for (index in 1 until sorted.size) {
            val range = sorted[index]
            if (range.first <= end + 1) {
                if (range.last > end) end = range.last
            } else {
                merged.add(start..end)
                start = range.first
                end = range.last
            }
        }
        merged.add(start..end)
        return merged
    }

    /** 区间内既未下发、也未被移除的位置数（[excludedIndices] 非空时一并扣掉）。 */
    private fun pendingCountIn(interval: IntRange, excludedIndices: Set<Int>? = null): Int {
        var excluded = emittedIndices.countInRange(interval.first, interval.last)
        excluded += removedIndices.countInRange(
            interval.first,
            interval.last,
            excluding = emittedIndices,
        )
        if (!excludedIndices.isNullOrEmpty()) {
            excludedIndices.forEach { index ->
                if (index in interval &&
                    !emittedIndices.contains(index) &&
                    !removedIndices.contains(index)
                ) {
                    excluded++
                }
            }
        }
        return (interval.last - interval.first + 1) - excluded
    }

    fun isWaiting(index: Int): Boolean {
        if (emittedIndices.contains(index)) return false
        // 显式 indices 优先：即使 range 上挖了 remove 孔，仍视为等待。
        if (indices.contains(index)) return true
        if (removedIndices.contains(index)) return false
        return ranges.any { it.contains(index) }
    }

    private fun addRange(start: Int, end: Int) {
        if (end < start) return
        emittedIndices.removeRange(start, end)
        removedIndices.removeRange(start, end)
        ranges.add(RangeCursor(start, end))
    }

    private fun addIndices(values: Iterable<Int>) {
        values.forEach { addIndex(it) }
    }

    private fun addIndex(index: Int) {
        emittedIndices.remove(index)
        // 若该章仍落在 range 游标内，保留 removed 孔以免 waitingCount 双计；
        // 仅当不在 range 内时清除 removed（失败重试等已从 range 消费过的场景）。
        if (!isInRange(index)) {
            removedIndices.remove(index)
        } else {
            removedIndices.add(index)
        }
        indices.add(index)
    }

    private fun isInRange(index: Int): Boolean {
        return ranges.any { it.contains(index) }
    }
}

