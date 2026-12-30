package purenav.core.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert

@Dao
interface EditDraftDao {
    @Upsert
    suspend fun put(draft: EditDraftRow)

    @Query("SELECT * FROM edit_draft WHERE photoId = :photoId")
    suspend fun find(photoId: Long): EditDraftRow?

    @Query("UPDATE edit_draft SET operation = :operation WHERE photoId = :photoId")
    suspend fun change(photoId: Long, operation: String)

    @Query("DELETE FROM edit_draft WHERE photoId NOT IN (:photoIds)")
    suspend fun deleteAllExcept(photoIds: List<Long>)
}
