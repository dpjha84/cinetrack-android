package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.remote.tmdb.TmdbKnownForDto
import org.junit.Assert.assertEquals
import org.junit.Test

class FollowedPersonCreditsTest {
    private fun credit(id: Long, department: String? = null, job: String? = null) =
        TmdbKnownForDto(id = id, title = "t$id", mediaType = "movie", department = department, job = job)

    private val cast = listOf(credit(1), credit(2))
    private val crew = listOf(
        credit(3, "Production", "Producer"), credit(4, "Directing", "Director"), credit(5, "Sound", "Playback Singer"),
        credit(6, "Directing", "Assistant Director")
    )

    private fun entity(cast: String = "", director: String = "", mediaType: String = "MOVIE") = MediaEntity(
        id = "m", title = "m", mediaType = mediaType, releaseYear = 2024, genres = "", posterUrl = "", backdropUrl = "",
        overview = "", directorOrCreator = director, cast = cast, communityRating = 7f, runtimeMinutes = 100
    )

    @Test fun anActorCountsOnlyForActing() {
        // Nazriya Nazim case: known for acting; her producer and singer credits do not count.
        assertEquals(listOf(1L, 2L), FollowedPersonCredits.creditsFor("Acting", cast, crew).map { it.id })
    }

    @Test fun aDirectorCountsOnlyForTitlesTheyDirected() {
        // An assistant-director credit is in the Directing department but isn't "Directed by".
        assertEquals(listOf(4L), FollowedPersonCredits.creditsFor("Directing", cast, crew).map { it.id })
    }

    @Test fun unknownDepartmentIsTreatedAsActing() {
        assertEquals(listOf(1L, 2L), FollowedPersonCredits.creditsFor(null, cast, crew).map { it.id })
        assertEquals(listOf(1L, 2L), FollowedPersonCredits.creditsFor("", cast, crew).map { it.id })
    }

    @Test fun otherDepartmentsUseTheirOwnCrewCredits() {
        assertEquals(listOf(3L), FollowedPersonCredits.creditsFor("Production", cast, crew).map { it.id })
    }

    @Test fun tagNamesTheFieldThatMatchesTheirWork() {
        assertEquals("Nazriya Nazim", FollowedPersonCredits.tag(entity(), "Nazriya Nazim", "Acting").cast)
        assertEquals("", FollowedPersonCredits.tag(entity(), "Nazriya Nazim", "Acting").directorOrCreator)
        assertEquals("Dileesh Pothan", FollowedPersonCredits.tag(entity(), "Dileesh Pothan", "Directing").directorOrCreator)
        assertEquals("", FollowedPersonCredits.tag(entity(), "Dileesh Pothan", "Directing").cast)
        // A producer is not named, so no reason line claims them.
        assertEquals(entity(), FollowedPersonCredits.tag(entity(), "Someone", "Production"))
        // Known cast is kept.
        assertEquals("A, B", FollowedPersonCredits.tag(entity(cast = "A, B"), "Nazriya Nazim", "Acting").cast)
        // A show's directorOrCreator is "Created by", so an episode director isn't named there.
        val show = entity(mediaType = "TV_SHOW")
        assertEquals(show, FollowedPersonCredits.tag(show, "Dileesh Pothan", "Directing"))
        assertEquals("Nazriya Nazim", FollowedPersonCredits.tag(show, "Nazriya Nazim", "Acting").cast)
    }
}
