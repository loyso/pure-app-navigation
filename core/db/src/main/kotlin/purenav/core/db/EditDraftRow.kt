package purenav.core.db

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "edit_draft")
data class EditDraftRow(
    @PrimaryKey val photoId: Long,
    val contentUri: String,
    val width: Int,
    val height: Int,
    val operation: String,
    val copyUri: String? = null,
)
