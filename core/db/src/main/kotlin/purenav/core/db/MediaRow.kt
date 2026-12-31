package purenav.core.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(tableName = "media", indices = [Index("stackId", "edit")])
data class MediaRow(
    @PrimaryKey val id: Long,
    val contentUri: String,
    val width: Int,
    val height: Int,
    val orientation: Int,
    val dateTakenMs: Long,
    val mimeType: String,
    val volume: String?,
    @ColumnInfo(defaultValue = "") val displayName: String = "",
    val folder: String? = null,
    @ColumnInfo(defaultValue = "0") val stackId: Long = id,
    @ColumnInfo(defaultValue = "0") val edit: Int = 0,
)
