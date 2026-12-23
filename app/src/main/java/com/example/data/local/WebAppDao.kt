package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.HubPreferencesEntity
import com.example.data.model.WebAppEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WebAppDao {
    @Query("SELECT * FROM web_apps ORDER BY isPinned DESC, lastOpenedAt DESC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<WebAppEntity>>

    @Query("SELECT * FROM web_apps WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WebAppEntity?

    @Query("SELECT * FROM web_apps WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): WebAppEntity?

    @Query("SELECT COUNT(*) FROM web_apps")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(app: WebAppEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(apps: List<WebAppEntity>)

    @Update
    suspend fun update(app: WebAppEntity)

    @Delete
    suspend fun delete(app: WebAppEntity)

    @Query("DELETE FROM web_apps WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE web_apps SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("UPDATE web_apps SET desktopMode = :desktop WHERE id = :id")
    suspend fun setDesktopMode(id: Long, desktop: Boolean)

    @Query("UPDATE web_apps SET lastOpenedAt = :timestamp, openCount = openCount + 1 WHERE id = :id")
    suspend fun recordOpen(id: Long, timestamp: Long)

    @Query("SELECT * FROM hub_preferences WHERE id = 1 LIMIT 1")
    fun observePreferences(): Flow<HubPreferencesEntity?>

    @Query("SELECT * FROM hub_preferences WHERE id = 1 LIMIT 1")
    suspend fun getPreferences(): HubPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePreferences(prefs: HubPreferencesEntity)
}
