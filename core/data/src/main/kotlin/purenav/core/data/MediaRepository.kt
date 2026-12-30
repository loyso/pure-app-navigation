package purenav.core.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import purenav.core.db.MediaDao
import purenav.core.db.MediaRow
import purenav.core.db.toMediaData
import purenav.core.model.MediaData
import purenav.core.model.MediaId

@OptIn(ExperimentalCoroutinesApi::class)
class MediaRepository(
    private val dao: MediaDao,
    private val indexer: MediaIndexer,
    private val isDatabaseError: (Throwable) -> Boolean,
) {
    @Volatile
    private var lastSeen: List<MediaData> = emptyList()

    val all: Flow<StoredPhotos> = indexer.indexedWith
        .onStart { indexer.ensureStarted() }
        .flatMapLatest { indexedWith -> dao.observeAll().orOnDatabaseError(emptyList()).map { rows -> StoredPhotos(rows.map(MediaRow::toMediaData), indexedWith) } }
        .distinctUntilChanged()
        .onEach { lastSeen = it.photos }

    fun one(id: MediaId): Flow<PhotoLookup> = indexer.indexedWith
        .onStart { indexer.ensureStarted() }
        .flatMapLatest { indexedWith -> dao.observe(id.value).orOnDatabaseError(null).map { row -> lookup(row, indexedWith) } }
        .distinctUntilChanged()

    fun alreadySeen(id: MediaId): MediaData? = lastSeen.find { it.id == id }

    private fun <T> Flow<T>.orOnDatabaseError(nothing: T): Flow<T> =
        catch { error -> if (isDatabaseError(error)) emit(nothing) else throw error }

    private fun lookup(row: MediaRow?, indexedWith: Access?): PhotoLookup = when {
        row != null -> PhotoLookup.Found(row.toMediaData())
        indexedWith == null -> PhotoLookup.WaitingForIndex
        else -> PhotoLookup.Missing(indexedWith)
    }
}
