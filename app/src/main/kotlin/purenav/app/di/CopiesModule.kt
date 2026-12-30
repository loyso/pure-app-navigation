package purenav.app.di

import android.content.Context
import android.os.Build
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import purenav.app.media.MediaStorePhotoCopies
import purenav.app.media.NoPhotoCopies
import purenav.core.data.PhotoCopies

@Module
@InstallIn(SingletonComponent::class)
object CopiesModule {
    @Provides
    @Singleton
    fun photoCopies(
        @ApplicationContext context: Context,
        @Dispatcher(PureDispatchers.IO) io: CoroutineDispatcher,
    ): PhotoCopies =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStorePhotoCopies(context.contentResolver, context.cacheDir, io) else NoPhotoCopies
}
