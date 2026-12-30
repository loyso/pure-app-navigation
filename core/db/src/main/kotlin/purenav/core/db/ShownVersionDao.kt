package purenav.core.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ShownVersionDao {
    @Query("SELECT * FROM shown_version")
    fun observeAll(): Flow<List<ShownVersionRow>>

    @Upsert
    suspend fun put(version: ShownVersionRow)

    @Query("DELETE FROM shown_version WHERE photoId = :photoId")
    suspend fun delete(photoId: Long)
}
