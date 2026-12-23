package com.cobweb.browser.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SpaceEntity::class,
        TabEntity::class,
        HistoryEntity::class,
        BookmarkEntity::class,
        SiteSettingsEntity::class,
        HiddenElementEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CobwebDatabase : RoomDatabase() {
    abstract fun spaceDao(): SpaceDao
    abstract fun tabDao(): TabDao
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun siteSettingsDao(): SiteSettingsDao
    abstract fun hiddenElementDao(): HiddenElementDao

    companion object {
        fun create(context: Context): CobwebDatabase =
            Room.databaseBuilder(context.applicationContext, CobwebDatabase::class.java, "cobweb.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
