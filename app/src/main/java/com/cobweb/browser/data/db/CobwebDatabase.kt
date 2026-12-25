package com.cobweb.browser.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SpaceEntity::class,
        TabEntity::class,
        HistoryEntity::class,
        BookmarkEntity::class,
        SiteSettingsEntity::class,
        HiddenElementEntity::class,
        ArchivedTabEntity::class,
        OfflinePageEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class CobwebDatabase : RoomDatabase() {
    abstract fun spaceDao(): SpaceDao
    abstract fun tabDao(): TabDao
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun siteSettingsDao(): SiteSettingsDao
    abstract fun hiddenElementDao(): HiddenElementDao
    abstract fun archivedTabDao(): ArchivedTabDao
    abstract fun offlinePageDao(): OfflinePageDao

    companion object {
        /** Explicit, non-destructive schema upgrade from v1.0.0. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tabs` ADD COLUMN `folder` TEXT")
                db.execSQL("ALTER TABLE `hidden_elements` ADD COLUMN `enabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `archived_tabs` (" +
                        "`id` TEXT NOT NULL, `spaceId` TEXT NOT NULL, `url` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, `thumbnailPath` TEXT, `archivedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_archived_tabs_archivedAt` ON `archived_tabs` (`archivedAt`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `offline_pages` (" +
                        "`id` TEXT NOT NULL, `url` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                        "`savedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }

        fun create(context: Context): CobwebDatabase =
            Room.databaseBuilder(context.applicationContext, CobwebDatabase::class.java, "cobweb.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
