package purenav.core.db

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(entities = [MediaRow::class], version = 2, autoMigrations = [AutoMigration(from = 1, to = 2)])
abstract class PureDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
}
