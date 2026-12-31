package purenav.core.db

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.DeleteColumn
import androidx.room3.RoomDatabase
import androidx.room3.migration.AutoMigrationSpec
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

@Database(
    entities = [MediaRow::class, EditDraftRow::class, ShownVersionRow::class],
    views = [StackRow::class],
    version = 7,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6, spec = WithoutGenerations::class),
        AutoMigration(from = 6, to = 7, spec = EveryPhotoIsAStack::class),
    ],
)
abstract class PureDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao

    abstract fun editDraftDao(): EditDraftDao

    abstract fun shownVersionDao(): ShownVersionDao
}

@DeleteColumn(tableName = "media", columnName = "generation")
class WithoutGenerations : AutoMigrationSpec

class EveryPhotoIsAStack : AutoMigrationSpec {
    override suspend fun onPostMigrate(connection: SQLiteConnection) {
        connection.execSQL("UPDATE media SET stackId = id")
    }
}
