package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchHistoryDao {

    /** Short enough that genres and the Top 10 stay within reach below it. */
    @Query("SELECT * FROM search_history ORDER BY openedAt DESC LIMIT :limit")
    fun getRecent(limit: Int = 8): Flow<List<SearchHistoryEntity>>

    @Query("SELECT COUNT(*) FROM search_history")
    suspend fun count(): Int

    /** Opening the same title or person again moves it to the top. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(item: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE `key` NOT IN (SELECT `key` FROM search_history ORDER BY openedAt DESC LIMIT :keep)")
    suspend fun trimTo(keep: Int = 20)

    @Query("DELETE FROM search_history WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}
