package purenav.core.data

import androidx.room3.Room
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.CoroutineDispatcher
import purenav.core.db.PureDatabase

fun inMemoryDatabase(dispatcher: CoroutineDispatcher, driver: SQLiteDriver = BundledSQLiteDriver()): PureDatabase =
    Room.inMemoryDatabaseBuilder<PureDatabase>().setDriver(driver).setQueryCoroutineContext(dispatcher).build()
