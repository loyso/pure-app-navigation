package purenav.core.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query("SELECT * FROM media ORDER BY dateTakenMs DESC, id DESC")
    fun observeAll(): Flow<List<MediaRow>>

    @Query("SELECT * FROM media WHERE id = :id")
    fun observe(id: Long): Flow<MediaRow?>

    @Query("SELECT * FROM media WHERE substr(displayName, 1, length(:beginning)) = :beginning")
    fun observeNamed(beginning: String): Flow<List<MediaRow>>

    @Transaction
    suspend fun replaceSnapshot(rows: List<MediaRow>) {
        val generation = (maxGeneration() ?: 0L) + 1
        upsertAll(rows.map { it.copy(generation = generation) })
        deleteOlderThan(generation)
    }

    @Upsert
    suspend fun upsertAll(rows: List<MediaRow>)

    @Query("SELECT MAX(generation) FROM media")
    suspend fun maxGeneration(): Long?

    @Query("DELETE FROM media WHERE generation < :generation")
    suspend fun deleteOlderThan(generation: Long)
}
