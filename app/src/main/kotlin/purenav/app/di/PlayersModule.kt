package purenav.app.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityRetainedComponent
import dagger.hilt.android.scopes.ActivityRetainedScoped
import purenav.app.playback.NewPlayer
import purenav.app.playback.Players

@Module
@InstallIn(ActivityRetainedComponent::class)
object PlayersModule {
    private const val MOST_AT_ONCE = 1

    @Provides
    @ActivityRetainedScoped
    fun players(newPlayer: NewPlayer) = Players(MOST_AT_ONCE, newPlayer)
}
