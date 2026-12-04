package io.novelia.app.data.tagdict

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import splitties.init.appCtx

@Database(
    version = 2,
    exportSchema = true,
    entities = [TagDictEntity::class, TagDictSourceEntity::class],
)
abstract class TagDictDatabase : RoomDatabase() {

    abstract val tagDictDao: TagDictDao

    companion object {
        const val DATABASE_NAME = "tag_dict.db"

        val db by lazy {
            Room.databaseBuilder(appCtx, TagDictDatabase::class.java, DATABASE_NAME)
                .fallbackToDestructiveMigration(true)
                .build()
        }
    }
}
