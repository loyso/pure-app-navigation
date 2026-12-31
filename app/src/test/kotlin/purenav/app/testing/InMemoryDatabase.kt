package purenav.app.testing

import androidx.room3.Room
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.AndroidSQLiteDriver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.robolectric.RuntimeEnvironment
import purenav.core.db.PureDatabase

fun inMemoryDatabase(dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate, driver: SQLiteDriver = AndroidSQLiteDriver()): PureDatabase =
    Room.inMemoryDatabaseBuilder<PureDatabase>(RuntimeEnvironment.getApplication()).setDriver(driver).setQueryCoroutineContext(dispatcher).build()
