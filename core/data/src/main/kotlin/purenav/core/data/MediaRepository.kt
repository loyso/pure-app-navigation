package purenav.core.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import purenav.core.db.MediaDao
import purenav.core.db.MediaRow
import purenav.core.db.ShownVersionDao
import purenav.core.model.MediaData
import purenav.core.model.MediaId
import purenav.core.model.nameBeforeEdits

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
        .flatMapLatest { indexedWith -> dao.observeAll().inStacks().orOnDatabaseError(emptyList()).map { stacks -> StoredPhotos(stacks.map(EditStack::toMediaData), indexedWith) } }
        .distinctUntilChanged()
        .onEach { lastSeen = it.photos }
        .flowOn(background)

    fun one(id: MediaId): Flow<PhotoLookup> = indexer.indexedWith
        .onStart { indexer.ensureStarted() }
        .flatMapLatest { indexedWith -> stackWith(id).orOnDatabaseError(null).map { stack -> lookup(stack, indexedWith) } }
        .distinctUntilChanged()
        .flowOn(background)

    fun alreadySeen(id: MediaId): MediaData? = lastSeen.find { it.id == id }

    suspend fun stackOf(id: MediaId): EditStack? = stackWith(id).orOnDatabaseError(null).flowOn(background).first()

    suspend fun awaitStored(contentUri: String) = indexer.awaitStored(idOf(contentUri))

    private fun stackWith(id: MediaId): Flow<EditStack?> = dao.observe(id.value)
        .map { photo -> photo?.let { nameBeforeEdits(it.displayName) } }
        .distinctUntilChanged()
        .flatMapLatest { name -> if (name == null) flowOf(null) else dao.observeNamed(name).inStacks().map { stacks -> stacks.find { id in it } } }

    private fun Flow<List<MediaRow>>.inStacks(): Flow<List<EditStack>> =
        combine(shownVersions.observeAll()) { photos, shown -> editStacks(photos, shown.associate { it.photoId to it.edit }) }

    private fun <T> Flow<T>.orOnDatabaseError(nothing: T): Flow<T> =
        catch { error -> if (isDatabaseError(error)) emit(nothing) else throw error }

    private fun lookup(stack: EditStack?, indexedWith: Access?): PhotoLookup = when {
        stack != null -> PhotoLookup.Found(stack.toMediaData())
        indexedWith == null -> PhotoLookup.WaitingForIndex
        else -> PhotoLookup.Missing(indexedWith)
    }
}

internal fun idOf(contentUri: String): Long = contentUri.substringAfterLast('/').toLong()
