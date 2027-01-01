package purenav.core.data

import purenav.core.model.MediaId

data class VideoInSight(val id: MediaId, val visible: Float)

private const val ENOUGH_TO_START = 2 / 3f
private const val ENOUGH_TO_STAY = 1 / 3f

fun List<VideoInSight>.keeps(playing: MediaId): Boolean = any { it.id == playing && it.visible >= ENOUGH_TO_STAY }

fun List<VideoInSight>.nextToPlay(after: MediaId?, interrupted: MediaId?): MediaId? {
    val rest = drop(indexOfFirst { it.id == after } + 1)
    val ready = (rest + this).filter { it.visible >= ENOUGH_TO_START }
    return (ready.find { it.id == interrupted } ?: ready.firstOrNull())?.id
}
