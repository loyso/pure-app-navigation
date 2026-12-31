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
import purenav.core.data.DatabaseErrors
import purenav.core.data.EditHistory
import purenav.core.data.EditSaver
import purenav.core.data.Gallery
import purenav.core.data.MediaIndexer
import purenav.core.data.MediaRepository
import purenav.core.data.MediaSource
import purenav.core.data.PermissionStatus
import purenav.core.data.PhotoCopies
import purenav.core.db.EditDraftDao
import purenav.core.db.MediaDao
import purenav.core.db.ShownVersionDao

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides
    fun databaseErrors() = DatabaseErrors { it is SQLException }

    @Provides
    @Singleton
    fun mediaIndexer(
        source: MediaSource,
        dao: MediaDao,
        permissions: PermissionStatus,
        @Dispatcher(PureDispatchers.IO) io: CoroutineDispatcher,
        @ApplicationScope scope: CoroutineScope,
        errors: DatabaseErrors,
    ): MediaIndexer = MediaIndexer(source, dao, permissions, io, scope, errors)

    @Provides
    @Singleton
    fun mediaRepository(
        dao: MediaDao,
        indexer: MediaIndexer,
        @Dispatcher(PureDispatchers.Default) background: CoroutineDispatcher,
        errors: DatabaseErrors,
    ): MediaRepository = MediaRepository(dao, indexer, background, errors)

    @Provides
    fun gallery(permissions: PermissionStatus, indexer: MediaIndexer): Gallery = Gallery(permissions, indexer)

    @Provides
    @Singleton
    fun editHistory(shownVersions: ShownVersionDao, repository: MediaRepository, errors: DatabaseErrors): EditHistory =
        EditHistory(shownVersions, repository, errors)

    @Provides
    @Singleton
    fun continuationStore(dao: EditDraftDao, copies: PhotoCopies, errors: DatabaseErrors): ContinuationStore = ContinuationStore(dao, copies, errors)

    @Provides
    fun editSaver(continuations: ContinuationStore, copies: PhotoCopies, repository: MediaRepository, history: EditHistory): EditSaver =
        EditSaver(continuations, copies, repository, history)
}
