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
    private data class Loan(val contentUri: String, val player: Player)

    private val loans = LinkedHashMap<Borrower, Loan>()

    fun lend(borrower: Borrower, contentUri: String, startMs: Long): Player {
        val sameVideo = loans.entries.find { it.value.contentUri == contentUri }?.key
        val player = sameVideo?.let(::takeBack) ?: freePlayerFor(borrower).apply {
            pause()
            setMediaItem(MediaItem.fromUri(contentUri), startMs)
            prepare()
        }
        takeBack(borrower)?.release()
        loans[borrower] = Loan(contentUri, player)
        return player
    }

    fun giveBack(borrower: Borrower) {
        takeBack(borrower)?.release()
    }

    private fun freePlayerFor(borrower: Borrower): Player {
        val longestLent = loans.keys.firstOrNull().takeIf { loans.size >= limit }
        return takeBack(borrower) ?: longestLent?.let(::takeBack) ?: newPlayer()
    }

    private fun takeBack(borrower: Borrower): Player? {
        val loan = loans.remove(borrower) ?: return null
        borrower.onTakenBack(loan.player.currentPosition)
        return loan.player
    }
}
