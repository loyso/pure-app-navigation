package purenav.core.db

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class OlderVersionsTest {
    private val path = Files.createTempDirectory("pure").resolve("pure.db").toString()
    private val driver = BundledSQLiteDriver()

    @Test
    fun aDatabaseOfAnOlderVersionStartsEmptyAndWorks() = runBlocking {
        for (version in 1..7) {
            storedBy(version)
            val db = open()
            assertEquals(emptyList(), db.mediaDao().all())
            assertNull(db.editDraftDao().find(42))
            val row = MediaRow(42, "content://media/external/images/media/42", 4000, 3000, 90, 0, "image/jpeg", null)
            db.mediaDao().replaceSnapshot(listOf(row))
            assertEquals(42, db.mediaDao().observeAll().first().single().id)
            db.close()
        }
    }

    @Test
    fun aDatabaseOfThisVersionIsKept() = runBlocking {
        val draft = EditDraftRow(42, "content://media/external/images/media/42", 4000, 3000, "crop")
        open().apply { editDraftDao().put(draft) }.close()
        assertEquals(draft, open().run { editDraftDao().find(42).also { close() } })
    }

    @Test
    fun aDatabaseOfVersion8KeepsItsPhotosAndTheirUndo() = runBlocking {
        driver.open(path).use { connection ->
            connection.execSQL("CREATE TABLE media (id INTEGER NOT NULL, contentUri TEXT NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, orientation INTEGER NOT NULL, dateTakenMs INTEGER NOT NULL, mimeType TEXT NOT NULL, volume TEXT, displayName TEXT NOT NULL, folder TEXT, stackId INTEGER NOT NULL, edit INTEGER NOT NULL, PRIMARY KEY(id))")
            connection.execSQL("CREATE INDEX index_media_stackId_edit ON media (stackId, edit)")
            connection.execSQL("CREATE TABLE edit_draft (photoId INTEGER NOT NULL, contentUri TEXT NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, operation TEXT NOT NULL, copyUri TEXT, PRIMARY KEY(photoId))")
            connection.execSQL("CREATE TABLE shown_version (photoId INTEGER NOT NULL, edit INTEGER NOT NULL, PRIMARY KEY(photoId))")
            connection.execSQL("CREATE VIEW `stack` AS SELECT id FROM media")
            for (edit in 0..1) connection.execSQL("INSERT INTO media VALUES (${42 + edit}, 'photo$edit', 4, 3, 0, 0, 'image/jpeg', NULL, '', NULL, 42, $edit)")
            connection.execSQL("INSERT INTO shown_version VALUES (42, 0)")
            connection.execSQL("PRAGMA user_version = 8")
        }
        val db = open()
        assertEquals(StackRow(42, "photo0", 4, 3, 0, 0, versions = 2, version = 0), db.mediaDao().observeAll().first().single())
        db.close()
    }

    @Test
    fun aDatabaseOfANewerVersionIsNotThrownAway() {
        storedBy(version = 10)
        assertFailsWith<IllegalStateException> { runBlocking { open().mediaDao().all() } }
    }

    private fun storedBy(version: Int) = driver.open(path).use { connection ->
        connection.execSQL("DROP VIEW IF EXISTS stack")
        for (table in listOf("media", "edit_draft", "shown_version")) connection.execSQL("DROP TABLE IF EXISTS $table")
        connection.execSQL("CREATE TABLE media (id INTEGER PRIMARY KEY NOT NULL, contentUri TEXT NOT NULL)")
        connection.execSQL("INSERT INTO media VALUES (42, 'old')")
        connection.execSQL("CREATE TABLE edit_draft (photoId INTEGER PRIMARY KEY NOT NULL, contentUri TEXT NOT NULL)")
        connection.execSQL("INSERT INTO edit_draft VALUES (42, 'old')")
        if (version == 7) connection.execSQL("CREATE VIEW stack AS SELECT * FROM media")
        connection.execSQL("PRAGMA user_version = $version")
    }

    private fun open() = Room.databaseBuilder<PureDatabase>(path).setDriver(driver).startsOverFromOlderVersions().build()
}
