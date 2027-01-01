package purenav.app.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.Player

fun interface NewPlayer {
    operator fun invoke(): Player
}

fun interface Borrower {
    fun onTakenBack(positionMs: Long)
}

class Players(private val limit: Int, private val newPlayer: NewPlayer) {
    private val loans = LinkedHashMap<Borrower, Playback>()

    val lent: List<Playback> get() = loans.values.toList()

    fun lend(borrower: Borrower, contentUri: String, startMs: Long): Playback {
        val sameVideo = loans.entries.find { it.value.contentUri == contentUri }?.key
        val playback = sameVideo?.let(::takeBack) ?: Playback(contentUri, freePlayerFor(borrower)).apply {
            player.pause()
            player.setMediaItem(MediaItem.fromUri(contentUri), startMs)
            player.prepare()
        }
        giveBack(borrower)
        loans[borrower] = playback
        return playback
    }

    fun giveBack(borrower: Borrower) {
        takeBack(borrower)?.run {
            end()
            player.release()
        }
    }

    private fun freePlayerFor(borrower: Borrower): Player {
        val longestLent = loans.keys.firstOrNull().takeIf { loans.size >= limit }
        val used = takeBack(borrower) ?: longestLent?.let(::takeBack) ?: return newPlayer()
        used.end()
        return used.player
    }

    private fun takeBack(borrower: Borrower): Playback? {
        val playback = loans.remove(borrower) ?: return null
        borrower.onTakenBack(playback.player.currentPosition)
        return playback
    }
}
