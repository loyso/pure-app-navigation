package purenav.core.data

import purenav.core.db.MediaRow
import purenav.core.db.toMediaData
import purenav.core.model.MediaData
import purenav.core.model.MediaId
import purenav.core.model.PhotoName
import purenav.core.model.editedName
import purenav.core.model.photoName
import purenav.core.model.withoutExtension

data class EditStack(val original: MediaRow, val edits: List<MediaRow>, private val shownEdit: Int? = null) {
    val version: Int get() = if (shownEdit == null) edits.size else edits.count { it.edit <= shownEdit }
    val shown: MediaRow get() = if (version == 0) original else edits[version - 1]

    fun editAt(version: Int): Int = if (version == 0) 0 else edits[version - 1].edit

    operator fun contains(id: MediaId): Boolean = original.id == id.value || edits.any { it.id == id.value }

    fun placeOfNextEdit(): CopyPlace? {
        val folder = original.folder ?: return null
        val number = editAt(edits.size) + 1
        return CopyPlace(original.volume, folderOfEdits(folder), editedName(original.displayName.withoutExtension(), number))
    }

    fun undoneSince(contentUri: String): List<MediaRow> = when (contentUri) {
        original.contentUri -> edits
        else -> edits.dropWhile { it.contentUri != contentUri }.drop(1)
    }

    fun toMediaData(): MediaData = shown.toMediaData().copy(
        id = MediaId(original.id),
        takenAtEpochMs = original.dateTakenMs,
        versions = 1 + edits.size,
        version = version,
    )
}

fun editStacks(photos: List<MediaRow>, shownEdits: Map<Long, Int> = emptyMap()): List<EditStack> {
    val originals = OriginalPhotos(photos)
    val edits = photos.filter { originals.of(it) != null }.groupBy { originals.of(it)?.id }
    val edited = edits.values.flatten().mapTo(mutableSetOf(), MediaRow::id)
    return photos.filter { it.id !in edited }.map { photo ->
        EditStack(photo, edits[photo.id].orEmpty().sortedBy { it.edit }, shownEdits[photo.id])
    }
}

fun folderOfEdits(folder: String): String =
    if (foldersOpenToApps.any(folder::startsWith)) folder else "Pictures/$folder"

private val MediaRow.edit: Int get() = photoName(displayName).edit ?: 0

private class OriginalPhotos(photos: List<MediaRow>) {
    private val names = photos.associate { it.id to photoName(it.displayName) }.filterValues { it.edit != null }
    private val bases = names.values.mapTo(mutableSetOf(), PhotoName::base)
    private val byPlace = photos
        .filter { it.folder != null && it.displayName.withoutExtension() in bases }
        .groupBy { Place(it.volume, folderOfEdits(it.folder.orEmpty()), it.displayName.withoutExtension()) }

    fun of(photo: MediaRow): MediaRow? {
        val name = names[photo.id] ?: return null
        val original = byPlace[Place(photo.volume, photo.folder.orEmpty(), name.base)]?.singleOrNull()
        return original?.takeIf { of(it) == null }
    }

    private data class Place(val volume: String?, val folder: String, val name: String)
}

private val foldersOpenToApps = listOf("DCIM/", "Pictures/")
