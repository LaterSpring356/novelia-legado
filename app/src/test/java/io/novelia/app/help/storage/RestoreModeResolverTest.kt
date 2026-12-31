// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import io.novelia.app.domain.model.RestoreCategoryStatus
import io.novelia.app.domain.model.RestoreMode
import org.junit.Assert.assertEquals
import org.junit.Test

class RestoreModeResolverTest {

    @Test
    fun `global and per category modes resolve with expected precedence`() {
        assertEquals(
            RestoreMode.USE_BACKUP,
            RestoreModeResolver.resolve(RestoreMode.USE_BACKUP, "bookshelf", emptyMap()),
        )
        assertEquals(
            RestoreMode.KEEP_APPLICATION,
            RestoreModeResolver.resolve(
                RestoreMode.BY_CATEGORY,
                "bookshelf",
                mapOf("bookshelf" to RestoreMode.CLEAR_THEN_RESTORE),
            ),
        )
        assertEquals(
            RestoreMode.USE_BACKUP,
            RestoreModeResolver.resolve(
                RestoreMode.BY_CATEGORY,
                "bookshelf",
                mapOf("bookshelf" to RestoreMode.USE_BACKUP),
            ),
        )
        assertEquals(
            RestoreMode.CLEAR_THEN_RESTORE,
            RestoreModeResolver.resolve(
                RestoreMode.CLEAR_THEN_RESTORE,
                "bookshelf",
                mapOf("bookshelf" to RestoreMode.USE_BACKUP),
            ),
        )
    }

    @Test
    fun `default selection skips missing invalid ignored and empty except in clear mode`() {
        val categories = linkedMapOf(
            "bookshelf" to 5,
            "bookmark" to 0,
            "settings" to 2,
            "readConfig" to 1,
        )

        val merge = RestoreModeResolver.selectDefaultRestoreCategories(
            categories = categories,
            emptyCategories = setOf("bookmark"),
            missingCategories = setOf("readConfig"),
            invalidCategories = setOf("settings"),
            ignoredCategories = emptySet(),
            associatedResourceCategoryIds = emptySet(),
            resourceDependencies = emptyMap(),
            mode = RestoreMode.USE_BACKUP,
        )
        assertEquals(setOf("bookshelf"), merge)

        val clear = RestoreModeResolver.selectDefaultRestoreCategories(
            categories = categories,
            emptyCategories = setOf("bookmark"),
            missingCategories = setOf("readConfig"),
            invalidCategories = setOf("settings"),
            ignoredCategories = emptySet(),
            associatedResourceCategoryIds = emptySet(),
            resourceDependencies = emptyMap(),
            mode = RestoreMode.CLEAR_THEN_RESTORE,
        )
        assertEquals(setOf("bookshelf", "bookmark"), clear)
    }

    @Test
    fun `category status resolves failure ignored empty unchanged and restored`() {
        assertEquals(
            RestoreCategoryStatus.FAILED,
            resolveRestoreCategoryStatus(
                isSelected = true,
                isIgnored = false,
                hasFailure = true,
                manifestStatus = BACKUP_MANIFEST_STATUS_DATA,
                backupCount = 1,
                unchanged = false,
                afterCount = 1,
            ),
        )
        assertEquals(
            RestoreCategoryStatus.EMPTY,
            resolveRestoreCategoryStatus(
                isSelected = true,
                isIgnored = false,
                hasFailure = false,
                manifestStatus = BACKUP_MANIFEST_STATUS_EMPTY,
                backupCount = 0,
                unchanged = true,
                afterCount = 0,
            ),
        )
        assertEquals(
            RestoreCategoryStatus.UNCHANGED,
            resolveRestoreCategoryStatus(
                isSelected = true,
                isIgnored = false,
                hasFailure = false,
                manifestStatus = BACKUP_MANIFEST_STATUS_EMPTY,
                backupCount = 0,
                unchanged = true,
                afterCount = 4,
            ),
        )
        assertEquals(
            RestoreCategoryStatus.RESTORED,
            resolveRestoreCategoryStatus(
                isSelected = true,
                isIgnored = false,
                hasFailure = false,
                manifestStatus = BACKUP_MANIFEST_STATUS_DATA,
                backupCount = 1,
                unchanged = false,
                afterCount = 2,
            ),
        )
    }
}