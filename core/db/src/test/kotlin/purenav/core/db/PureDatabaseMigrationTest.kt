package purenav.core.db

import androidx.room3.Room
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule

class PureDatabaseMigrationTest {
    private val databasePath: Path = Files.createTempDirectory("pure").resolve("pure.db")

    @get:Rule
    val helper = MigrationTestHelper(
        schemaDirectoryPath = Path.of("schemas"),
        databasePath = databasePath,
        driver = BundledSQLiteDriver(),
        databaseClass = PureDatabase::class,
    )

    @Test
    fun aVersion1DatabaseKeepsItsPhotosInTheCurrentVersion() = runBlocking {
        helper.createDatabase(1).use { connection ->
            connection.execSQL(
                "INSERT INTO media VALUES (42, 'content://media/external/images/media/42', 4000, 3000, 90, 1700000000000, 'image/jpeg', NULL, 1)",
            )
        }
        helper.runMigrationsAndValidate(7).close()
        val db = Room.databaseBuilder<PureDatabase>(databasePath.toString()).setDriver(BundledSQLiteDriver()).build()
        val row = db.mediaDao().all().single()
        val stack = db.mediaDao().observeAll().first().single()
        db.close()
        assertEquals(MediaRow(42, "content://media/external/images/media/42", 4000, 3000, 90, 1_700_000_000_000, "image/jpeg", null), row)
        assertEquals(StackRow(42, row.contentUri, 4000, 3000, 90, 1_700_000_000_000, versions = 1, version = 0), stack)
    }
}
