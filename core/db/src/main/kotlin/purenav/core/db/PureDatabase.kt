package purenav.core.db

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(
    entities = [MediaRow::class, EditDraftRow::class],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class PureDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao

    abstract fun editDraftDao(): EditDraftDao
}
