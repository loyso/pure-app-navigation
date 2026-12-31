package purenav.core.db

import androidx.room3.Dao
import androidx.room3.Delete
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
        val stored = all().associateBy(MediaRow::id)
        val ids = rows.mapTo(HashSet(rows.size), MediaRow::id)
        upsertAll(rows.filter { it != stored[it.id] })
        deleteAll(stored.values.filter { it.id !in ids })
    }

    @Query("SELECT * FROM media")
    suspend fun all(): List<MediaRow>

    @Upsert
    suspend fun upsertAll(rows: List<MediaRow>)

    @Delete
    suspend fun deleteAll(rows: List<MediaRow>)
}
