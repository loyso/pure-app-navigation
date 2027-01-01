package purenav.app.playback

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player

fun Player.setSound(on: Boolean) {
    setAudioAttributes(film, on)
    if (on) unmute() else mute()
}

private val film = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build()
