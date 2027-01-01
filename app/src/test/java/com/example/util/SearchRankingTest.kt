package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.MultiSearchCategory.ALL
import com.example.data.model.MultiSearchCategory.MOVIES
import com.example.data.model.MultiSearchCategory.PEOPLE
import com.example.data.model.MultiSearchCategory.TV_SHOWS
import com.example.data.model.TmdbSearchResultItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRankingTest {

    private fun title(name: String, popularity: Double, votes: Int) = SearchRanking.Hit(name, name, false, popularity, votes)
    private fun person(name: String, popularity: Double) = SearchRanking.Hit(name, name, true, popularity, 0)

    @Test
    fun `a well known title with exactly that name goes first`() {
        val hits = listOf(title("Dark Shadows", 60.0, 100), title("AEW Dark", 14.0, 9), title("Dark", 55.0, 7000))
        assertEquals(listOf("Dark", "Dark Shadows", "AEW Dark"), SearchRanking.exactNameFirst("dark ", hits))
    }

    @Test
    fun `a little known title with exactly that name stays where it is`() {
        val hits = listOf(person("Alia Bhatt", 4.0), person("Alia Shawkat", 3.0), title("Alia", 2.0, 3))
        assertEquals(hits.map { it.item }, SearchRanking.exactNameFirst("alia", hits))
        val unvoted = listOf(title("Big Film", 9.0, 0), title("New", 1.0, 0))
        assertEquals(unvoted.map { it.item }, SearchRanking.exactNameFirst("new", unvoted))
    }

    @Test
    fun `a leading the, capitals, punctuation and accents make no difference`() {
        val hits = listOf(title("Avengers: Doomsday", 864.0, 0), title("The Avengers", 68.0, 31000))
        assertEquals("The Avengers", SearchRanking.exactNameFirst("AVENGERS", hits).first())
        assertEquals("spider man", SearchRanking.normalize("Spider-Man"))
        assertEquals("pokemon", SearchRanking.normalize("Pokémon"))
        // Hindi vowel signs are part of the word.
        assertEquals("दिल", SearchRanking.normalize("दिल"))
    }

    @Test
    fun `the name as typed wins over one with the`() {
        val hits = listOf(title("TV Animal Farm", 5.0, 4), title("The Animal", 9.0, 1449), title("Animal", 8.0, 300))
        assertEquals(listOf("Animal", "TV Animal Farm", "The Animal"), SearchRanking.exactNameFirst("animal", hits))
    }

    @Test
    fun `an exact first result and an unfinished word change nothing`() {
        val hits = listOf(person("Tom Cruise", 18.0), title("Tom Cruise", 0.1, 500))
        assertEquals(hits.map { it.item }, SearchRanking.exactNameFirst("tom cruise", hits))
        val part = listOf(title("Avengers: Doomsday", 864.0, 0), title("The Avengers", 68.0, 31000))
        assertEquals(part.map { it.item }, SearchRanking.exactNameFirst("aveng", part))
        assertTrue(SearchRanking.exactNameFirst("x", emptyList<SearchRanking.Hit<String>>()).isEmpty())
    }

    private val human = TmdbSearchResultItem.Person(1L, "Shah Rukh Khan", null, "Acting", emptyList())
    private fun media(isMovie: Boolean) = TmdbSearchResultItem.Media(
        MediaEntity("id$isMovie", "T", if (isMovie) "MOVIE" else "TV_SHOW", 2020, "", "", "", "", "", "", 0f, 0), isMovie
    )

    @Test
    fun `the chip of the best match follows All, whatever there is most of`() {
        assertEquals(listOf(ALL, PEOPLE, MOVIES, TV_SHOWS), SearchRanking.chipOrder(listOf(human, media(true), media(true))))
        assertEquals(listOf(ALL, TV_SHOWS, MOVIES, PEOPLE), SearchRanking.chipOrder(listOf(media(false), media(true), media(true))))
        assertEquals(listOf(ALL, MOVIES, TV_SHOWS, PEOPLE), SearchRanking.chipOrder(listOf(media(true), human)))
        assertEquals(listOf(ALL, MOVIES, TV_SHOWS, PEOPLE), SearchRanking.chipOrder(emptyList()))
    }

    @Test
    fun `typing on or correcting is the same search, other words are a new one`() {
        assertFalse(SearchRanking.startsNewSearch("shah", "shah rukh"))
        assertFalse(SearchRanking.startsNewSearch("shah rukk", "shah ruk"))
        assertFalse(SearchRanking.startsNewSearch("dark", "Dark "))
        assertTrue(SearchRanking.startsNewSearch("avengers", "tom cruise"))
        assertTrue(SearchRanking.startsNewSearch("avengers", ""))
        assertTrue(SearchRanking.startsNewSearch("", "a"))
        assertFalse(SearchRanking.startsNewSearch("", " "))
    }
}
