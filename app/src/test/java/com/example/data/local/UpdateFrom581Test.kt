package com.example.data.local

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Updating from 5.8.1 (database 16): the library survives, and Room accepts the updated tables. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class UpdateFrom581Test {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before @After fun freshStart() {
        AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }.set(null, null)
    }

    private fun schema16(): JSONObject {
        val path = "schemas/com.example.data.local.AppDatabase/16.json"
        val file = listOf(File(path), File("app/$path")).first { it.exists() }
        return JSONObject(file.readText()).getJSONObject("database")
    }

    @Test fun theLibraryIsStillThere() {
        val file = app.getDatabasePath("cinetrack_database").apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val schema = schema16()
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            // A saved title, with a neutral value in every other required column.
            val media = (0 until entities.length()).map { entities.getJSONObject(it) }
                .first { e -> e.getString("createSql").contains("`communityRating`") }
            val fields = media.getJSONArray("fields")
            val columns = (0 until fields.length()).map { fields.getJSONObject(it) }.filter { it.optBoolean("notNull") }
            val values = columns.map {
                when (it.getString("columnName")) {
                    "id" -> "'tmdb_m_1'"
                    "title" -> "'Whiplash'"
                    "mediaType" -> "'MOVIE'"
                    "status" -> "'PLAN_TO_WATCH'"
                    else -> if (it.getString("affinity") == "TEXT") "''" else "0"
                }
            }
            db.execSQL(
                "INSERT INTO `${media.getString("tableName")}` (${columns.joinToString { "`${it.getString("columnName")}`" }}) " +
                    "VALUES (${values.joinToString()})"
            )
            db.version = 16
        }

        val saved = runBlocking { AppDatabase.getDatabase(app).mediaDao().getMediaByIdDirect("tmdb_m_1") }
        assertEquals("Whiplash", saved?.title)
        assertEquals("PLAN_TO_WATCH", saved?.status)
        assertEquals(17, AppDatabase.getDatabase(app).openHelper.readableDatabase.version)
    }
}
