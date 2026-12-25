package com.cobweb.browser.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SpaceDao {
    @Query("SELECT * FROM spaces ORDER BY sortOrder ASC")
    fun observeAll(): Flow<List<SpaceEntity>>

    @Query("SELECT * FROM spaces ORDER BY sortOrder ASC")
    suspend fun getAll(): List<SpaceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(space: SpaceEntity)

    @Delete
    suspend fun delete(space: SpaceEntity)
}

@Dao
interface TabDao {
    @Query("SELECT * FROM tabs ORDER BY sortOrder ASC, lastAccessedAt DESC")
    fun observeAll(): Flow<List<TabEntity>>

    @Query("SELECT * FROM tabs WHERE spaceId = :spaceId ORDER BY sortOrder ASC, lastAccessedAt DESC")
    fun observeBySpace(spaceId: String): Flow<List<TabEntity>>

    @Query("SELECT * FROM tabs WHERE id = :id")
    suspend fun get(id: String): TabEntity?

    @Query("SELECT * FROM tabs ORDER BY sortOrder ASC, lastAccessedAt DESC")
    suspend fun getAll(): List<TabEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tab: TabEntity)

    @Update
    suspend fun update(tab: TabEntity)

    @Delete
    suspend fun delete(tab: TabEntity)

    @Query("DELETE FROM tabs WHERE spaceId = :spaceId")
    suspend fun deleteBySpace(spaceId: String)

    @Query("DELETE FROM tabs WHERE isPrivate = 1")
    suspend fun deletePrivate()

    @Query("SELECT * FROM tabs WHERE isPrivate = 1")
    suspend fun getPrivate(): List<TabEntity>
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 500): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE url LIKE '%' || :query || '%' OR title LIKE '%' || :query || '%' ORDER BY visitedAt DESC LIMIT :limit")
    suspend fun search(query: String, limit: Int = 200): List<HistoryEntity>

    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT :limit")
    suspend fun autocomplete(limit: Int = 12): List<HistoryEntity>

    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT :limit")
    suspend fun getAll(limit: Int = 5000): List<HistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HistoryEntity): Long

    @Delete
    suspend fun delete(entry: HistoryEntity)

    @Query("DELETE FROM history")
    suspend fun clearAll()

    @Query("DELETE FROM history WHERE visitedAt < :before")
    suspend fun clearBefore(before: Long)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    suspend fun getAll(): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE url LIKE '%' || :query || '%' OR title LIKE '%' || :query || '%' ORDER BY createdAt DESC")
    suspend fun search(query: String): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: BookmarkEntity)

    @Delete
    suspend fun delete(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks")
    suspend fun clearAll()
}

@Dao
interface SiteSettingsDao {
    @Query("SELECT * FROM site_settings WHERE host = :host")
    suspend fun get(host: String): SiteSettingsEntity?

    @Query("SELECT * FROM site_settings ORDER BY host ASC")
    suspend fun getAll(): List<SiteSettingsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: SiteSettingsEntity)

    @Query("DELETE FROM site_settings WHERE host = :host")
    suspend fun delete(host: String)
}

@Dao
interface HiddenElementDao {
    @Query("SELECT * FROM hidden_elements WHERE host = :host ORDER BY createdAt ASC")
    fun observeByHost(host: String): Flow<List<HiddenElementEntity>>

    @Query("SELECT * FROM hidden_elements WHERE host = :host ORDER BY createdAt ASC")
    suspend fun getByHost(host: String): List<HiddenElementEntity>

    @Query("SELECT * FROM hidden_elements ORDER BY createdAt ASC")
    suspend fun getAll(): List<HiddenElementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(element: HiddenElementEntity): Long

    @Delete
    suspend fun delete(element: HiddenElementEntity)

    @Query("DELETE FROM hidden_elements WHERE host = :host")
    suspend fun clearHost(host: String)

    @Query("DELETE FROM hidden_elements")
    suspend fun clearAll()
}

@Dao
interface ArchivedTabDao {
    @Query("SELECT * FROM archived_tabs ORDER BY archivedAt DESC")
    fun observeAll(): Flow<List<ArchivedTabEntity>>

    @Query("SELECT * FROM archived_tabs ORDER BY archivedAt DESC")
    suspend fun getAll(): List<ArchivedTabEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tab: ArchivedTabEntity)

    @Delete
    suspend fun delete(tab: ArchivedTabEntity)

    @Query("DELETE FROM archived_tabs WHERE archivedAt < :before")
    suspend fun clearBefore(before: Long)

    @Query("DELETE FROM archived_tabs")
    suspend fun clearAll()
}

@Dao
interface OfflinePageDao {
    @Query("SELECT * FROM offline_pages ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<OfflinePageEntity>>

    @Query("SELECT * FROM offline_pages ORDER BY savedAt DESC")
    suspend fun getAll(): List<OfflinePageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(page: OfflinePageEntity)

    @Delete
    suspend fun delete(page: OfflinePageEntity)

    @Query("DELETE FROM offline_pages")
    suspend fun clearAll()
}
