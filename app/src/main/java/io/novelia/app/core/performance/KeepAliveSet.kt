// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.core.performance

internal fun <T> MutableSet<T>.touch(item: T) {
    remove(item)
    add(item)
}

internal fun <T> MutableSet<T>.trimRecencyTo(limit: Int, protected: Collection<T>) {
    val safeLimit = limit.coerceAtLeast(1)
    val protectedItems = protected.toSet()
    while (size > safeLimit) {
        val removable = firstOrNull { it !in protectedItems } ?: break
        remove(removable)
    }
}
