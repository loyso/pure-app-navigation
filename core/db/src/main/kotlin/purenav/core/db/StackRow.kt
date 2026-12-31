package purenav.core.db

import androidx.room3.DatabaseView

@DatabaseView(
    viewName = "stack",
    value = """
        SELECT
            original.id AS id,
            shown.contentUri AS contentUri,
            shown.width AS width,
            shown.height AS height,
            shown.orientation AS orientation,
            original.dateTakenMs AS dateTakenMs,
            (SELECT COUNT(*) FROM media AS version WHERE version.stackId = original.id) AS versions,
            (SELECT COUNT(*) FROM media AS version WHERE version.stackId = original.id AND version.edit BETWEEN 1 AND shown.edit) AS version,
            shown.lengthMs AS lengthMs
        FROM media AS original
        LEFT JOIN shown_version ON shown_version.photoId = original.id
        JOIN media AS shown ON shown.id = (
            SELECT version.id FROM media AS version
            WHERE version.stackId = original.id AND (shown_version.edit IS NULL OR version.edit <= shown_version.edit)
            ORDER BY version.edit DESC, version.id LIMIT 1
        )
        WHERE original.edit = 0
    """,
)
data class StackRow(
    val id: Long,
    val contentUri: String,
    val width: Int,
    val height: Int,
    val orientation: Int,
    val dateTakenMs: Long,
    val versions: Int,
    val version: Int,
    val lengthMs: Long? = null,
)
