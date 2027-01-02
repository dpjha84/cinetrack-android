package com.example.data.remote.tmdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** TMDB sends fields we don't know, leaves out others, and sends null where a list or text belongs. */
class TmdbJsonTest {
    private fun read(json: String) = TmdbJson.decodeFromString<TmdbMediaDto>(json)

    @Test
    fun `unknown, missing and null fields don't stop a title from being read`() {
        val dto = read("""{"id":7,"title":"Jawan","something_new":{"a":[1]},"overview":null,"poster_path":null,"genre_ids":[28,53]}""")
        assertEquals(7, dto.id)
        assertEquals("Jawan", dto.title)
        assertNull(dto.posterPath)
        assertEquals(listOf(28, 53), dto.genreIds)
    }

    @Test
    fun `a title read from an answer becomes the same library id as before`() {
        assertEquals("tmdb_m_7", TmdbMapping.toMediaEntity(read("""{"id":7,"title":"Jawan","media_type":"movie"}""")).id)
        assertEquals("tmdb_tv_7", TmdbMapping.toMediaEntity(read("""{"id":7,"name":"Panchayat","media_type":"tv"}""")).id)
    }
}
