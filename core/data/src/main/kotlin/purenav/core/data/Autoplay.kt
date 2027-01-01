package purenav.core.data

import purenav.core.model.MediaId

data class VideoInSight(val id: MediaId, val visible: Float)

private const val WHOLE = 1f
private const val HALF = 0.5f

fun List<VideoInSight>.keeps(playing: MediaId): Boolean = any { it.id == playing && it.visible >= HALF }

fun List<VideoInSight>.nextToPlay(after: MediaId?): MediaId? {
    val rest = drop(indexOfFirst { it.id == after } + 1)
    return (rest + this).firstOrNull { it.visible >= WHOLE }?.id
}
