package io.novelia.app.domain.gateway

import io.novelia.app.domain.model.DeletedChapterCache
import io.novelia.app.domain.model.OrphanedChapterGroup
import io.novelia.app.domain.model.OrphanRecoveryPreview
import io.novelia.app.domain.model.RecoveredChapterCache
import io.novelia.app.domain.model.RecountOutcome
import io.novelia.app.domain.model.WordCountRecountTarget

interface BookCacheMaintenanceGateway {

    suspend fun scanOrphanedChapters(
        onProgress: (scanned: Int, total: Int) -> Unit = { _, _ -> Unit },
    ): List<OrphanedChapterGroup>

    /** Rechecks the current TOC before deleting; an empty TOC skips the whole book. */
    suspend fun deleteOrphanedChapters(
        bookUrl: String,
        entryNames: Set<String>,
    ): DeletedChapterCache

    suspend fun previewOrphanRecovery(
        bookUrl: String,
        entryNames: Set<String>,
    ): OrphanRecoveryPreview

    suspend fun recoverOrphanedChapters(
        bookUrl: String,
        entryNames: Set<String>,
    ): RecoveredChapterCache

    suspend fun scanRecountTargets(
        onProgress: (scanned: Int, total: Int) -> Unit = { _, _ -> Unit },
    ): List<WordCountRecountTarget>

    suspend fun recountWordCounts(
        bookUrls: Set<String>,
        onProgress: (scanned: Int, total: Int) -> Unit = { _, _ -> Unit },
    ): RecountOutcome
}
