// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.domain.model

internal object LocalBookshelfSort {
    const val FILE_SIZE = 6

    fun resolveEffectiveSort(groupSort: Int, globalSort: Int): Int =
        if (groupSort >= 0) groupSort else globalSort
}