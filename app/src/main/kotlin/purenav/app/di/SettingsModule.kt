package purenav.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import purenav.app.settings.StoredThumbnailSize
import purenav.core.data.ThumbnailSizeSetting

@Module
@InstallIn(SingletonComponent::class)
object SettingsModule {
    @Provides
    @Singleton
    fun thumbnailSizeSetting(
        @ApplicationContext context: Context,
        @Dispatcher(PureDispatchers.IO) io: CoroutineDispatcher,
    ): ThumbnailSizeSetting = StoredThumbnailSize(settings(CoroutineScope(SupervisorJob() + io)) { context.preferencesDataStoreFile("settings") })

    fun settings(scope: CoroutineScope, file: () -> File): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(ReplaceFileCorruptionHandler { emptyPreferences() }, scope = scope, produceFile = file)
}
