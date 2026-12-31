package purenav.app.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import purenav.core.db.EditDraftDao
import purenav.core.db.MediaDao
import purenav.core.db.PureDatabase
import purenav.core.db.ShownVersionDao

@Module
@InstallIn(SingletonComponent::class)
object DaoModule {
    @Provides
    fun mediaDao(database: PureDatabase): MediaDao = database.mediaDao()

    @Provides
    fun editDraftDao(database: PureDatabase): EditDraftDao = database.editDraftDao()

    @Provides
    fun shownVersionDao(database: PureDatabase): ShownVersionDao = database.shownVersionDao()
}
