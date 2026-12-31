package purenav.core.db

import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(
    entities = [MediaRow::class, EditDraftRow::class, ShownVersionRow::class],
    views = [StackRow::class],
    version = 8,
)
abstract class PureDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao

    abstract fun editDraftDao(): EditDraftDao

    abstract fun shownVersionDao(): ShownVersionDao
}

fun RoomDatabase.Builder<PureDatabase>.startsOverFromOlderVersions(): RoomDatabase.Builder<PureDatabase> =
    fallbackToDestructiveMigrationFrom(dropAllTables = true, 1, 2, 3, 4, 5, 6, 7)
