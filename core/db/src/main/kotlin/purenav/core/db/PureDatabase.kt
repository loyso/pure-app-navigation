package purenav.core.db

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(
    entities = [MediaRow::class, EditDraftRow::class],
    version = 4,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
)
abstract class PureDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao

    abstract fun editDraftDao(): EditDraftDao
}
