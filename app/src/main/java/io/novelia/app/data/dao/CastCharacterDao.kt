// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.novelia.app.data.entities.BookCastMemory
import io.novelia.app.data.entities.CastCharacter
import io.novelia.app.data.entities.ChapterRoleAssignment

@Dao
interface CastCharacterDao {

    @Query("SELECT * FROM cast_characters ORDER BY sortOrder, name COLLATE NOCASE")
    suspend fun getAllGlobal(): List<CastCharacter>

    @Query("SELECT * FROM cast_characters WHERE bookUrl = :bookUrl ORDER BY sortOrder, name COLLATE NOCASE")
    suspend fun getByBook(bookUrl: String): List<CastCharacter>

    @Query("SELECT * FROM cast_characters WHERE id = :id")
    suspend fun getById(id: String): CastCharacter?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(character: CastCharacter)

    @Query("DELETE FROM cast_characters WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM book_cast_memory WHERE bookUrl = :bookUrl ORDER BY characterName COLLATE NOCASE")
    suspend fun getMemoryByBook(bookUrl: String): List<BookCastMemory>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(memory: BookCastMemory)

    @Query("DELETE FROM book_cast_memory WHERE bookUrl = :bookUrl AND characterName = :characterName")
    suspend fun deleteMemory(bookUrl: String, characterName: String)

    @Query(
        "SELECT * FROM chapter_role_assignments WHERE bookUrl = :bookUrl AND chapterIndex = :chapterIndex ORDER BY paragraphIndex"
    )
    suspend fun getChapterAssignments(bookUrl: String, chapterIndex: Int): List<ChapterRoleAssignment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAssignments(assignments: List<ChapterRoleAssignment>)

    @Query("DELETE FROM chapter_role_assignments WHERE bookUrl = :bookUrl AND chapterIndex = :chapterIndex")
    suspend fun clearChapterAssignments(bookUrl: String, chapterIndex: Int)
}
