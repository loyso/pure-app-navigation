package purenav.core.data

import purenav.core.db.MediaRow
import purenav.core.model.PhotoName
import purenav.core.model.editedName
import purenav.core.model.photoName
import purenav.core.model.withoutExtension

data class EditStack(val original: MediaRow, val edits: List<MediaRow>, private val shownEdit: Int? = null) {
    val version: Int get() = if (shownEdit == null) edits.size else edits.count { it.edit <= shownEdit }

    fun editAt(version: Int): Int = if (version == 0) 0 else edits[version - 1].edit

    fun placeOfNextEdit(): CopyPlace? {
        val folder = original.folder ?: return null
        val number = editAt(edits.size) + 1
        return CopyPlace(original.volume, folderOfEdits(folder), editedName(original.displayName.withoutExtension(), number))
    }

    fun undoneSince(contentUri: String): List<MediaRow> = when (contentUri) {
        original.contentUri -> edits
        else -> edits.dropWhile { it.contentUri != contentUri }.drop(1)
    }
}

fun List<MediaRow>.inStacks(): List<MediaRow> {
    val originals = OriginalPhotos(this)
    return map { photo ->
        val original = originals.of(photo)
        if (original == null) photo else photo.copy(stackId = original.id, edit = photoName(photo.displayName).edit ?: 0)
    }
}

fun folderOfEdits(folder: String): String =
    if (foldersOpenToApps.any(folder::startsWith)) folder else "Pictures/$folder"

private class OriginalPhotos(photos: List<MediaRow>) {
    private val names = buildMap { for (photo in photos) photoName(photo.displayName).let { if (it.edit != null) put(photo.id, it) } }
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
