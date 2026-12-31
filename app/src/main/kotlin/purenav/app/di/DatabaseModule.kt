package purenav.app.di

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import purenav.core.db.EditDraftDao
import purenav.core.db.MediaDao
import purenav.core.db.PureDatabase
import purenav.core.db.ShownVersionDao
import purenav.core.db.startsOverFromOlderVersions

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    const val DATABASE_NAME = "pure.db"

    @Provides
    @Singleton
    fun database(
        @ApplicationContext context: Context,
        @Dispatcher(PureDispatchers.IO) io: CoroutineDispatcher,
    ): PureDatabase =
        Room.databaseBuilder<PureDatabase>(context, context.getDatabasePath(DATABASE_NAME).absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(io)
            .startsOverFromOlderVersions()
            .build()

    @Provides
    fun mediaDao(database: PureDatabase): MediaDao = database.mediaDao()

    @Provides
    fun editDraftDao(database: PureDatabase): EditDraftDao = database.editDraftDao()

    @Provides
    fun shownVersionDao(database: PureDatabase): ShownVersionDao = database.shownVersionDao()
}
