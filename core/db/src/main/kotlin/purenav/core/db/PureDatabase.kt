package purenav.core.db

import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(entities = [MediaRow::class], version = 1)
abstract class PureDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
}
