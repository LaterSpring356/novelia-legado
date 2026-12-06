package io.novelia.app.domain.model

import androidx.compose.runtime.Stable

/** A book cache directory contains entries that no current chapter can reference. */
@Stable
data class OrphanedChapterGroup(
    val bookUrl: String,
    val bookName: String,
    val entryNames: List<String>,
    val bytes: Long,
    val containsImages: Boolean,
)

@Stable
data class DeletedChapterCache(
    val deletedEntries: Int,
    val freedBytes: Long,
    val skippedBooks: Int = 0,
)

@Stable
data class WordCountRecountTarget(
    val bookUrl: String,
    val bookName: String,
    val recountableChapters: Int,
    val unsolvedChapters: Int,
)

@Stable
data class RecountOutcome(
    val updatedChapters: Int,
    val updatedBooks: Int,
    val skippedChapters: Int,
)

/** A candidate orphan entry and the current TOC slot it would occupy after recovery. */
@Stable
data class OrphanRecoveryPreview(
    val bookUrl: String,
    val bookName: String,
    val items: List<OrphanRecoveryItem>,
    val privateLocked: Boolean = false,
)

@Stable
data class OrphanRecoveryItem(
    val entryName: String,
    val chapterIndex: Int?,
    val chapterTitle: String?,
    val conflict: Boolean,
    val identical: Boolean,
    val sourcePreview: String?,
)

@Stable
data class RecoveredChapterCache(
    val restoredEntries: Int,
    val skippedConflicts: Int,
    val failedEntries: Int,
)