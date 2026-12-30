package purenav.core.data

import purenav.core.model.MediaId

fun photoStrip(stored: List<MediaId>, current: MediaId, previous: List<MediaId>): List<MediaId> {
    if (current in stored) return stored
    val place = previous.indexOf(current)
    if (place < 0) return listOf(current)
    val survivors = stored.toHashSet()
    val before = previous.subList(0, place).findLast { it in survivors }
    val after = previous.subList(place + 1, previous.size).find { it in survivors }
    val index = when {
        before != null -> stored.indexOf(before) + 1
        after != null -> stored.indexOf(after)
        else -> return listOf(current)
    }
    return stored.subList(0, index) + current + stored.subList(index, stored.size)
}
