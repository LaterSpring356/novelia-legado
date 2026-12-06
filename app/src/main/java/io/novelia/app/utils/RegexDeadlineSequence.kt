package io.novelia.app.utils

import io.novelia.app.exception.RegexTimeoutException

/** Cooperative regex budget: character access checks time and cancellation, not a hard kill. */
class RegexDeadlineSequence private constructor(
    private val source: CharSequence,
    private val start: Int,
    private val count: Int,
    private val deadlineNanos: Long,
    private val checkActive: () -> Unit,
) : CharSequence {
    constructor(source: CharSequence, timeoutMillis: Long, checkActive: () -> Unit = {}) : this(
        source, 0, source.length, System.nanoTime() + timeoutMillis * 1_000_000, checkActive,
    )

    private fun checkBudget() {
        checkActive()
        if (System.nanoTime() - deadlineNanos > 0) {
            throw RegexTimeoutException("正则匹配超时：表达式回溯过多，请简化表达式")
        }
    }

    override val length: Int
        get() {
            checkBudget()
            return count
        }

    override fun get(index: Int): Char {
        if (index !in 0 until count) throw IndexOutOfBoundsException(index.toString())
        checkBudget()
        return source[start + index]
    }

    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence {
        require(startIndex in 0..endIndex && endIndex <= length)
        return RegexDeadlineSequence(
            source, start + startIndex, endIndex - startIndex, deadlineNanos, checkActive,
        )
    }

    override fun toString(): String = source.subSequence(start, start + length).toString()
}
