package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Updating from 5.9 (database 17): typed words go, the library stays. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SearchHistoryMigrationTest {

    @Test
    fun updatingKeepsTheLibraryAndEmptiesTypedSearches() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-17-18.db"
        context.deleteDatabase(name)
        val schema = listOf("schemas", "app/schemas")
            .map { File(it, "com.example.data.local.AppDatabase/17.json") }.first { it.exists() }
        val database = JSONObject(schema.readText()).getJSONObject("database")
        val old = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(17) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        val entities = database.getJSONArray("entities")
                        for (i in 0 until entities.length()) {
                            val entity = entities.getJSONObject(i)
                            val table = entity.getString("tableName")
                            db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                            val indices = entity.optJSONArray("indices") ?: continue
                            for (k in 0 until indices.length()) {
                                db.execSQL(indices.getJSONObject(k).getString("createSql").replace("\${TABLE_NAME}", table))
                            }
                        }
                        val setup = database.getJSONArray("setupQueries")
                        for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build()
        )
        old.writableDatabase.apply {
            execSQL("INSERT INTO search_history (`query`, timestamp, resultCount) VALUES ('Aveng', 1, 20)")
            execSQL("INSERT INTO custom_collections (name, description, createdAt) VALUES ('Must Watch', '', 1)")
            execSQL("INSERT INTO favorite_people (id, personId, name, profileUrl, department, birthday, placeOfBirth, createdAt) VALUES ('tmdb_p_1', 1, 'Alia Bhatt', '', '', '', '', 1)")
        }
        old.close()

        val db = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_17_18).allowMainThreadQueries().build()
        try {
            // Room checks every table against the code when it opens; a wrong migration fails here.
            assertTrue(db.searchHistoryDao().getRecent().first().isEmpty())
            assertEquals("Must Watch", db.customCollectionDao().getAllCollections().first().single().name)
            assertEquals("Alia Bhatt", db.favoritePersonDao().getAllFavoritePeopleList().single().name)
            db.searchHistoryDao().insertOrUpdate(SearchHistoryEntity(key = "m_a", type = "MOVIE", mediaId = "a", name = "A"))
            assertEquals(1, db.searchHistoryDao().count())
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
