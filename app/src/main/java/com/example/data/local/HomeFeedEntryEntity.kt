package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * A title's place in Home's "In cinemas" or "Upcoming" list, as TMDB last listed it. Kept apart from
 * the title itself (which may be in the library for good), so it can be dropped when the title leaves.
 */
@Entity(tableName = "home_feed_entries", primaryKeys = ["section", "mediaId"])
data class HomeFeedEntryEntity(
    /** HomeCatalogSection.feedTag. */
    val section: String,
    val mediaId: String,
    /** The country and languages it was listed for. */
    val scope: String,
    /** Release date, or a returning series' next episode: "yyyy-MM-dd", blank when unknown. */
    val date: String,
    val popularity: Double,
    val rating: Double,
    val votes: Int,
    val seenAt: Long
)

@Dao
interface HomeFeedDao {
    @Query("SELECT * FROM home_feed_entries")
    fun observeAll(): Flow<List<HomeFeedEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<HomeFeedEntryEntity>)

    @Query("DELETE FROM home_feed_entries WHERE section = :section AND scope != :scope")
    suspend fun deleteOtherScopes(section: String, scope: String)

    @Query("DELETE FROM home_feed_entries WHERE section = :section AND seenAt < :before AND mediaId LIKE :idPrefix || '%'")
    suspend fun deleteNotSeenSince(section: String, before: Long, idPrefix: String)

    /**
     * Saves one fetched page. Titles from another country or language go at once. Those TMDB hasn't
     * listed since [before] go too, but only for the types this page has ([idPrefixes]), so a failed
     * fetch never empties a list.
     */
    @Transaction
    suspend fun savePage(entries: List<HomeFeedEntryEntity>, section: String, scope: String, before: Long, idPrefixes: List<String>) {
        deleteOtherScopes(section, scope)
        idPrefixes.forEach { deleteNotSeenSince(section, before, it) }
        insertAll(entries)
    }
}
