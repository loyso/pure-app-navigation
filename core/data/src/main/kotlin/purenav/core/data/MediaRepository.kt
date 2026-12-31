package purenav.core.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import purenav.core.db.MediaDao
import purenav.core.db.ShownVersionDao
import purenav.core.db.StackRow
import purenav.core.db.toMediaData
import purenav.core.model.MediaData
import purenav.core.model.MediaId

@OptIn(ExperimentalCoroutinesApi::class)
class MediaRepository(
    private val dao: MediaDao,
    private val shownVersions: ShownVersionDao,
    private val indexer: MediaIndexer,
    private val background: CoroutineDispatcher,
    private val isDatabaseError: (Throwable) -> Boolean,
) {
    @Volatile
    private var lastSeen: List<MediaData> = emptyList()

    val all: Flow<StoredPhotos> = indexer.indexedWith
        .onStart { indexer.ensureStarted() }
        .flatMapLatest { indexedWith -> dao.observeAll().orOnDatabaseError(emptyList()).map { stacks -> StoredPhotos(stacks.map(StackRow::toMediaData), indexedWith) } }
        .distinctUntilChanged()
        .onEach { lastSeen = it.photos }
        .flowOn(background)

    fun one(id: MediaId): Flow<PhotoLookup> = indexer.indexedWith
        .onStart { indexer.ensureStarted() }
        .flatMapLatest { indexedWith -> dao.observe(id.value).orOnDatabaseError(null).map { stack -> lookup(stack, indexedWith) } }
        .distinctUntilChanged()
        .flowOn(background)

    fun alreadySeen(id: MediaId): MediaData? = lastSeen.find { it.id == id }

    suspend fun stackOf(id: MediaId): EditStack? = flow { emit(readStack(id)) }.orOnDatabaseError(null).first()

    suspend fun awaitStored(contentUri: String) = indexer.awaitStored(idOf(contentUri))

    private suspend fun readStack(id: MediaId): EditStack? {
        val versions = dao.versionsOf(id.value)
        val original = versions.firstOrNull() ?: return null
        return EditStack(original, versions.drop(1), shownVersions.observeAll().first().find { it.photoId == original.id }?.edit)
    }

    private fun <T> Flow<T>.orOnDatabaseError(nothing: T): Flow<T> =
        catch { error -> if (isDatabaseError(error)) emit(nothing) else throw error }

    private fun lookup(stack: StackRow?, indexedWith: Access?): PhotoLookup = when {
        stack != null -> PhotoLookup.Found(stack.toMediaData())
        indexedWith == null -> PhotoLookup.WaitingForIndex
        else -> PhotoLookup.Missing(indexedWith)
    }
}

internal fun idOf(contentUri: String): Long = contentUri.substringAfterLast('/').toLong()
