package purenav.app.di

import android.content.Context
import androidx.media3.exoplayer.ExoPlayer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import purenav.app.playback.NewPlayer

@Module
@InstallIn(SingletonComponent::class)
object PlayerModule {
    @Provides
    fun newPlayer(@ApplicationContext context: Context) = NewPlayer {
        ExoPlayer.Builder(context).setHandleAudioBecomingNoisy(true).build()
    }
}
