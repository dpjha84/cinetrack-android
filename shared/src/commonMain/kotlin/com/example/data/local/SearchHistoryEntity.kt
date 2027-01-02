package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.MediaType
import com.example.data.model.TmdbSearchResultItem

/** A title or person opened from search. What was typed is never stored. Kept on the phone only. */
@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    /** "m_" + title id, "p_" + person id, or "p_" + name for a person without an id. */
    @PrimaryKey
    val key: String,
    /** MOVIE, TV_SHOW or [PERSON]. */
    val type: String,
    val mediaId: String = "",
    val personId: Long = 0L,
    val name: String,
    val imageUrl: String = "",
    /** 0 when unknown, and always for people. */
    val year: Int = 0,
    val department: String = "",
    val openedAt: Long = com.example.platform.nowMs()
) {
    val isPerson: Boolean get() = type == PERSON

    fun toPerson() = TmdbSearchResultItem.Person(
        id = personId,
        name = name,
        profileUrl = imageUrl.ifBlank { null },
        department = department,
        knownFor = emptyList()
    )

    companion object {
        const val PERSON = "PERSON"

        fun from(media: MediaEntity, now: Long = com.example.platform.nowMs()) = SearchHistoryEntity(
            key = "m_${media.id}",
            type = if (media.getMediaTypeEnum() == MediaType.TV_SHOW) MediaType.TV_SHOW.name else MediaType.MOVIE.name,
            mediaId = media.id,
            name = media.title,
            imageUrl = media.posterUrl.ifBlank { media.backdropUrl },
            year = media.releaseYear.coerceAtLeast(0),
            openedAt = now
        )

        fun from(person: TmdbSearchResultItem.Person, now: Long = com.example.platform.nowMs()) = SearchHistoryEntity(
            key = if (person.id > 0L) "p_${person.id}" else "p_${person.name.trim().lowercase()}",
            type = PERSON,
            personId = person.id,
            name = person.name,
            imageUrl = person.profileUrl.orEmpty(),
            department = person.department,
            openedAt = now
        )
    }
}
