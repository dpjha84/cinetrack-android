package com.example.data.remote.firebase

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.base.FirestoreEmulatorTestBase
import com.example.data.local.AppDatabase
import com.example.data.local.CustomCollectionEntity
import com.example.data.local.FavoritePersonEntity
import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import com.example.data.repository.MediaRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One account on two devices: a deletion on one must reach the other, and nothing else may vanish. */
class TwoDeviceSyncTest : FirestoreEmulatorTestBase() {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    /** Each device has its own database and its own preference files. */
    private inner class Device(private val name: String) {
        private val context: Context = object : ContextWrapper(app) {
            override fun getSharedPreferences(file: String, mode: Int): SharedPreferences =
                super.getSharedPreferences("${name}_$file", mode)
        }
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
        val sync = FirestoreSyncManager(context, firestore)
        val repo = MediaRepository(
            db.mediaDao(), db.preferencesDao(), db.searchHistoryDao(), db.customCollectionDao(),
            db.tvProgressDao(), db.favoritePersonDao(), firestoreSyncManager = sync
        )

        suspend fun lists() = db.customCollectionDao().getAllCollections().first().map { it.name }.toSet()
        suspend fun people() = db.favoritePersonDao().getAllFavoritePeopleList().map { it.id }.toSet()
        suspend fun title(id: String) = db.mediaDao().getMediaByIdDirect(id)
    }

    private suspend fun account(name: String) = signInTestUser("${name}_${System.nanoTime()}@test.com")

    private val movie = MediaEntity(
        id = "tmdb_m_77", title = "A Film", mediaType = "MOVIE", releaseYear = 2026, genres = "Drama",
        posterUrl = "p", backdropUrl = "b", overview = "", directorOrCreator = "", cast = "", communityRating = 7f,
        runtimeMinutes = 100
    )

    @Test
    fun listDeletedOnOneDeviceGoesFromTheOther() = runBlocking {
        val uid = account("list")
        val phone = Device("phone1"); val tv = Device("tv1")
        phone.repo.createCustomCollection("Trip")
        phone.repo.createCustomCollection("Keep")
        phone.db.mediaDao().insertOrUpdate(movie)
        phone.repo.updateStatus(movie.id, WatchStatus.PLAN_TO_WATCH)
        phone.repo.updateCustomWatchlist(movie.id, "Trip")
        phone.repo.syncWithCloud(uid); tv.repo.syncWithCloud(uid)
        assertEquals(setOf("Trip", "Keep"), tv.lists())
        assertEquals("Trip", tv.title(movie.id)?.customWatchlist)

        phone.repo.deleteCustomCollection("Trip")
        tv.repo.syncWithCloud(uid); phone.repo.syncWithCloud(uid)

        assertEquals(setOf("Keep"), tv.lists())
        assertEquals(setOf("Keep"), phone.lists())
        assertNull(tv.title(movie.id)?.customWatchlist)
        assertEquals("the title itself stays", "PLAN_TO_WATCH", tv.title(movie.id)?.status)
    }

    @Test
    fun renamedListIsRenamedOnTheOtherDevice() = runBlocking {
        val uid = account("rename")
        val phone = Device("phone2"); val tv = Device("tv2")
        phone.repo.createCustomCollection("Old")
        phone.db.mediaDao().insertOrUpdate(movie)
        phone.repo.updateStatus(movie.id, WatchStatus.PLAN_TO_WATCH)
        phone.repo.updateCustomWatchlist(movie.id, "Old")
        phone.repo.syncWithCloud(uid); tv.repo.syncWithCloud(uid)

        phone.repo.renameCustomCollection("Old", "New")
        tv.repo.syncWithCloud(uid)

        assertEquals(setOf("New"), tv.lists())
        assertEquals("New", tv.title(movie.id)?.customWatchlist)
    }

    @Test
    fun listMadeOnOneDeviceIsNotMistakenForADeletedOne() = runBlocking {
        val uid = account("new")
        val phone = Device("phone3"); val tv = Device("tv3")
        phone.repo.createCustomCollection("First")
        phone.repo.syncWithCloud(uid); tv.repo.syncWithCloud(uid)
        // Made without reaching the cloud, as when there is no connection.
        tv.db.customCollectionDao().insert(CustomCollectionEntity("Made offline"))

        tv.repo.syncWithCloud(uid); phone.repo.syncWithCloud(uid)

        assertEquals(setOf("First", "Made offline"), tv.lists())
        assertEquals(setOf("First", "Made offline"), phone.lists())
    }

    @Test
    fun firstSyncAfterUpdatingDeletesNothingThePersonMade() = runBlocking {
        val uid = account("update")
        val other = Device("other4")
        other.repo.createCustomCollection("From tablet"); other.repo.syncWithCloud(uid)
        // 5.9 kept no record of what had reached the cloud.
        val updated = Device("updated4")
        updated.sync.setLastSyncedUserId(uid)
        updated.db.customCollectionDao().insert(CustomCollectionEntity("Never uploaded"))
        updated.db.favoritePersonDao().insert(person("p_9"))

        updated.repo.syncWithCloud(uid)

        assertEquals(setOf("From tablet", "Never uploaded"), updated.lists())
        assertEquals(setOf("p_9"), updated.people())
    }

    @Test
    fun deletionThatDidNotReachTheCloudIsFinishedByTheNextSync() = runBlocking {
        val uid = account("offline")
        val phone = Device("phone5")
        phone.repo.createCustomCollection("Trip"); phone.repo.syncWithCloud(uid)
        // Signed out while deleting: the rules refuse the request, like a lost connection would.
        auth.signOut()
        phone.sync.deleteCollection(uid, "Trip")
        phone.db.customCollectionDao().deleteByName("Trip")
        assertEquals(setOf("Trip"), phone.sync.deletedHere(FirestoreSyncManager.SyncedKind.LIST))

        val email = "offline_again_${System.nanoTime()}@test.com"
        signInTestUser(email)
        // Another account must not inherit the unfinished deletion.
        phone.sync.setLastSyncedUserId(auth.currentUser!!.uid)
        assertTrue(phone.sync.deletedHere(FirestoreSyncManager.SyncedKind.LIST).isEmpty())
    }

    @Test
    fun unfinishedDeletionIsSentAgainInsteadOfRestoringTheList() = runBlocking {
        val email = "again_${System.nanoTime()}@test.com"
        val uid = signInTestUser(email)
        val phone = Device("phone6")
        phone.repo.createCustomCollection("Trip"); phone.repo.syncWithCloud(uid)
        auth.signOut()
        phone.sync.deleteCollection(uid, "Trip")
        phone.db.customCollectionDao().deleteByName("Trip")
        assertEquals(uid, signInTestUser(email))

        phone.repo.syncWithCloud(uid)

        assertFalse("Trip" in phone.lists())
        assertTrue(phone.sync.deletedHere(FirestoreSyncManager.SyncedKind.LIST).isEmpty())
        val fresh = Device("fresh6"); fresh.repo.syncWithCloud(uid)
        assertFalse("Trip" in fresh.lists())
    }

    @Test
    fun listDeletedAndMadeAgainStays() = runBlocking {
        val uid = account("remake")
        val phone = Device("phone7"); val tv = Device("tv7")
        phone.repo.createCustomCollection("Trip")
        phone.repo.syncWithCloud(uid); tv.repo.syncWithCloud(uid)
        phone.repo.deleteCustomCollection("Trip")
        phone.repo.createCustomCollection("Trip")
        phone.repo.syncWithCloud(uid); tv.repo.syncWithCloud(uid)
        assertTrue("Trip" in phone.lists())
        assertTrue("Trip" in tv.lists())
    }

    @Test
    fun starterListsAreNotAddedToAnAccountThatHasItsOwn() = runBlocking {
        val uid = account("starter")
        val phone = Device("phone8"); phone.repo.seedIfEmpty(); phone.repo.syncWithCloud(uid)
        assertEquals("a new account keeps them", 5, phone.lists().size)
        phone.repo.deleteCustomCollection("Oscar Winners"); phone.repo.syncWithCloud(uid)

        val second = Device("second8"); second.repo.seedIfEmpty(); second.repo.syncWithCloud(uid)
        phone.repo.syncWithCloud(uid)

        assertFalse("Oscar Winners" in second.lists())
        assertFalse("Oscar Winners" in phone.lists())
        assertEquals(4, phone.lists().size)
    }

    @Test
    fun personRemovedOnOneDeviceGoesFromTheOther() = runBlocking {
        val uid = account("person")
        val phone = Device("phone9"); val tv = Device("tv9")
        phone.repo.toggleFavoritePerson(person("p_1")); phone.repo.toggleFavoritePerson(person("p_2"))
        phone.repo.syncWithCloud(uid); tv.repo.syncWithCloud(uid)
        assertEquals(setOf("p_1", "p_2"), tv.people())

        phone.repo.toggleFavoritePerson(person("p_1"))
        tv.repo.syncWithCloud(uid); phone.repo.syncWithCloud(uid)

        assertEquals(setOf("p_2"), tv.people())
        assertEquals(setOf("p_2"), phone.people())
    }

    @Test
    fun listWithASlashReachesTheOtherDeviceAndCanBeDeleted() = runBlocking {
        val uid = account("slash")
        val phone = Device("phone10"); val tv = Device("tv10")
        phone.repo.createCustomCollection("Action/Comedy")
        phone.repo.syncWithCloud(uid); tv.repo.syncWithCloud(uid)
        assertEquals(setOf("Action/Comedy"), tv.lists())

        phone.repo.deleteCustomCollection("Action/Comedy")
        tv.repo.syncWithCloud(uid)
        assertTrue(tv.lists().isEmpty())
    }

    private fun person(id: String) =
        FavoritePersonEntity(id = id, personId = id.removePrefix("p_").toLong(), name = "Person $id", profileUrl = "")
}
