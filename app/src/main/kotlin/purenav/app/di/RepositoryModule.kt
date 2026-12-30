package purenav.app.di

import android.database.SQLException
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import purenav.core.data.ContinuationStore
import purenav.core.data.EditSaver
import purenav.core.data.MediaIndexer
import purenav.core.data.MediaRepository
import purenav.core.data.MediaSource
import purenav.core.data.PermissionStatus
import purenav.core.data.PhotoCopies
import purenav.core.db.EditDraftDao
import purenav.core.db.MediaDao

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides
    @Singleton
    fun mediaIndexer(
        source: MediaSource,
        dao: MediaDao,
        permissions: PermissionStatus,
        @Dispatcher(PureDispatchers.IO) io: CoroutineDispatcher,
        @ApplicationScope scope: CoroutineScope,
    ): MediaIndexer = MediaIndexer(source, dao, permissions, io, scope, ::isDatabaseError)

    @Provides
    @Singleton
    fun mediaRepository(dao: MediaDao, indexer: MediaIndexer): MediaRepository = MediaRepository(dao, indexer, ::isDatabaseError)

    @Provides
    @Singleton
    fun continuationStore(dao: EditDraftDao, copies: PhotoCopies): ContinuationStore = ContinuationStore(dao, copies, ::isDatabaseError)

    @Provides
    fun editSaver(continuations: ContinuationStore, copies: PhotoCopies, repository: MediaRepository): EditSaver =
        EditSaver(continuations, copies, repository)

    private fun isDatabaseError(error: Throwable) = error is SQLException
}
