// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.data.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 手动收纳的同系列多卷作品。系列名即稳定主键，书籍通过 books.seriesId 关联。 */
@Entity(tableName = "book_series")
data class BookSeries(
    @PrimaryKey
    var name: String = "",
    var cover: String? = null,
)
