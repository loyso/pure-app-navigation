package purenav.core.db

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.DeleteColumn
import androidx.room3.RoomDatabase
import androidx.room3.migration.AutoMigrationSpec

@Database(
    entities = [MediaRow::class, EditDraftRow::class, ShownVersionRow::class],
    version = 6,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6, spec = WithoutGenerations::class),
    ],
)
abstract class PureDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao

    abstract fun editDraftDao(): EditDraftDao

    abstract fun shownVersionDao(): ShownVersionDao
}

@DeleteColumn(tableName = "media", columnName = "generation")
class WithoutGenerations : AutoMigrationSpec
