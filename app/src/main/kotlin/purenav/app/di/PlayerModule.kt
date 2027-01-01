package purenav.app.di

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import purenav.app.viewer.NewPlayer

@Module
@InstallIn(SingletonComponent::class)
object PlayerModule {
    @Provides
    fun newPlayer(@ApplicationContext context: Context) = NewPlayer {
        val film = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build()
        ExoPlayer.Builder(context).setAudioAttributes(film, true).setHandleAudioBecomingNoisy(true).build()
    }
}
