package purenav.core.db

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "shown_version")
data class ShownVersionRow(@PrimaryKey val photoId: Long, val edit: Int)
