package io.novelia.app.data.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.novelia.app.constant.BookType
import io.novelia.app.data.entities.BookGroup
import kotlinx.coroutines.flow.Flow

/**
 * 书籍分组 DAO。
 *
 * [show] 只服务**本地** book_groups 可见性：
 * - 用户组 / 系统虚拟组（全部、音视频、阅读态、未分组…）
 * - **不包含** [BookGroup.IdNoveliaAll] / 云合成 Tab（走 [io.novelia.app.ui.main.bookshelf.NoveliaShelfTabs]）
 * - **不包含** IdLocal / IdLocalNone（LOCAL Tab 已移除，本地书不走 shelf）
 */
@Dao
interface BookGroupDao {

    @Query("select * from book_groups where groupId = :id")
    fun getByID(id: Long): BookGroup?

    @Query("select * from book_groups where groupName = :groupName")
    fun getByName(groupName: String): BookGroup?

    @Query("SELECT * FROM book_groups ORDER BY `order`")
    fun flowAll(): Flow<List<BookGroup>>

    /**
     * 可见分组（Tab/文件夹根）。结构分块：
     * 1. CTE：公私有 groupId 位掩码和
     * 2. 用户公开/私有组（有书才显示）
     * 3. 常驻系统组：全部
     * 4. 媒体类型虚拟组：听书 / 漫画 / 文本
     * 5. 阅读态虚拟组
     * 6. 异常 / 未分组
     *
     * 私有可见谓词统一为：
     * `(`group` = 0 or (const.sumPrivateGroupId & `group`) = 0)`
     */
    @get:Query(
        """
    with const as (
        SELECT
            COALESCE(SUM(CASE WHEN groupId > 0 AND isPrivate = 0 THEN groupId ELSE 0 END), 0) sumPublicGroupId,
            COALESCE(SUM(CASE WHEN groupId > 0 AND isPrivate = 1 THEN groupId ELSE 0 END), 0) sumPrivateGroupId
        FROM book_groups
    )
    SELECT book_groups.* FROM book_groups join const
    where show > 0
    and (
        /* -- 2. 用户组（有归属书才显示） -- */
        (groupId >= 0  and exists (
            select 1 from books
            where `group` & book_groups.groupId > 0
            and (book_groups.isPrivate = 1 or `group` = 0 or (const.sumPrivateGroupId & `group`) = 0)
        ))

        /* -- 3. 常驻系统组 -- */
        or groupId = ${BookGroup.IdAll}

        /* -- 4. 媒体类型虚拟组 -- */
        or (groupId = ${BookGroup.IdAudio} and exists (
            select 1 from books
            where type & ${BookType.audio} > 0
            and (`group` = 0 or (const.sumPrivateGroupId & `group`) = 0)
        ))
        or (groupId = ${BookGroup.IdManga} and exists (
            select 1 FROM books
            where type & ${BookType.image} > 0
            and (`group` = 0 or (const.sumPrivateGroupId & `group`) = 0)
        ))
        or (groupId = ${BookGroup.IdText} and exists (
            select 1 FROM books
            where type & ${BookType.text} > 0
            and (`group` = 0 or (const.sumPrivateGroupId & `group`) = 0)
        ))

        /* -- 5. 阅读态虚拟组 -- */
        or (groupId = ${BookGroup.IdReading} and exists (
            SELECT 1 FROM books
            WHERE totalChapterNum > 0
            AND durChapterIndex > 0
            AND durChapterIndex < totalChapterNum - 1
            AND (`group` = 0 or (const.sumPrivateGroupId & `group`) = 0)
        ))
        or (groupId = ${BookGroup.IdUnread} and exists (
            SELECT 1 FROM books
            WHERE durChapterIndex = 0
            AND durChapterPos = 0
            AND (`group` = 0 or (const.sumPrivateGroupId & `group`) = 0)
        ))
        or (groupId = ${BookGroup.IdReadFinished} and exists (
            SELECT 1 FROM books
            WHERE totalChapterNum > 0
            AND durChapterIndex >= totalChapterNum - 1
            AND durChapterPos != 0
            AND (`group` = 0 or (const.sumPrivateGroupId & `group`) = 0)
        ))
        or (groupId = ${BookGroup.IdReadFinishedUpdate} and exists (
            SELECT 1 FROM books
            WHERE totalChapterNum > 0
            AND durChapterIndex >= totalChapterNum - 1
            AND canUpdate = 1
            AND (`group` = 0 or (const.sumPrivateGroupId & `group`) = 0)
        ))
        or (groupId = ${BookGroup.IdReadFinishedComplete} and exists (
            SELECT 1 FROM books
            WHERE totalChapterNum > 0
            AND durChapterIndex >= totalChapterNum - 1
            AND canUpdate = 0
            AND (`group` = 0 or (const.sumPrivateGroupId & `group`) = 0)
        ))

        /* -- 6. 异常 / 未分组 -- */
        or (groupId = ${BookGroup.IdError} and exists (
            select 1 from books
            where type & ${BookType.updateError} > 0
            and (`group` = 0 or (const.sumPrivateGroupId & `group`) = 0)
        ))
        or (groupId = ${BookGroup.IdNetNone}
            and exists (
                select 1 from books
                where type & ${BookType.audio} = 0
                and type & ${BookType.local} = 0
                and (const.sumPublicGroupId & `group`) = 0
                and (`group` = 0 or (const.sumPrivateGroupId & `group`) = 0)
            )
        )
    )
    ORDER BY `order`"""
    )
    val show: LiveData<List<BookGroup>>

    @Query("SELECT * FROM book_groups where groupId >= 0 ORDER BY `order`")
    fun flowSelect(): Flow<List<BookGroup>>

    @get:Query("SELECT sum(groupId) FROM book_groups where groupId >= 0")
    val idsSum: Long

    @get:Query("SELECT MAX(`order`) FROM book_groups where groupId >= 0")
    val maxOrder: Int

    @get:Query("SELECT * FROM book_groups ORDER BY `order`")
    val all: List<BookGroup>

    @get:Query("select count(*) < 64 from book_groups where groupId >= 0 or groupId == ${Long.MIN_VALUE}")
    val canAddGroup: Boolean

    @Query("update book_groups set show = 1 where groupId = :groupId")
    fun enableGroup(groupId: Long)

    @Query("select groupName from book_groups where groupId > 0 and (groupId & :id) > 0")
    fun getGroupNames(id: Long): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(vararg bookGroup: BookGroup)

    @Update
    fun update(vararg bookGroup: BookGroup)

    @Delete
    fun delete(vararg bookGroup: BookGroup)

    @Query("DELETE FROM book_groups")
    fun deleteAll()

    @Query("UPDATE book_groups SET cover = NULL WHERE groupId = :groupId")
    fun clearCover(groupId: Long)

    fun isInRules(id: Long): Boolean {
        if (id < 0) {
            return true
        }
        return id and (id - 1) == 0L
    }

    fun getUnusedId(): Long {
        var id = 1L
        val idsSum = idsSum
        while (id and idsSum != 0L) {
            id = id.shl(1)
        }
        return id
    }
}
