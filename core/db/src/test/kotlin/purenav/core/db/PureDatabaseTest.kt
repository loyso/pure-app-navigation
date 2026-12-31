package purenav.core.db

import androidx.room3.Room
import androidx.room3.useReaderConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

class PureDatabaseTest {
    @Test
    fun opensInMemoryWithMediaTable() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder<PureDatabase>().setDriver(BundledSQLiteDriver()).build()
        val columns = db.useReaderConnection { connection ->
            connection.usePrepared("PRAGMA table_info(media)") { statement ->
                buildList { while (statement.step()) add(statement.getText(1)) }
            }
        }
        db.close()
        assertEquals(
            listOf("id", "contentUri", "width", "height", "orientation", "dateTakenMs", "mimeType", "volume", "displayName", "folder", "stackId", "edit", "lengthMs"),
            columns,
        )
    }
}
