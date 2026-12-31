package purenav.app.di

import android.app.LocaleManager
import android.content.Context
import android.os.Build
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
import purenav.app.settings.AndroidLanguage
import purenav.app.settings.StoredLanguage
import purenav.app.settings.StoredTheme
import purenav.app.settings.StoredThumbnailSize
import purenav.core.data.LanguageSetting
import purenav.core.data.ThemeSetting
import purenav.core.data.ThumbnailSizeSetting

@Module
@InstallIn(SingletonComponent::class)
object SettingsModule {
    @Provides
    @Singleton
    fun settings(
        @ApplicationContext context: Context,
        @Dispatcher(PureDispatchers.IO) io: CoroutineDispatcher,
    ): DataStore<Preferences> = settings(CoroutineScope(SupervisorJob() + io)) { context.preferencesDataStoreFile("settings") }

    @Provides
    @Singleton
    fun thumbnailSizeSetting(settings: DataStore<Preferences>): ThumbnailSizeSetting = StoredThumbnailSize(settings)

    @Provides
    @Singleton
    fun themeSetting(settings: DataStore<Preferences>): ThemeSetting = StoredTheme(settings)

    @Provides
    @Singleton
    fun languageSetting(@ApplicationContext context: Context, settings: DataStore<Preferences>): LanguageSetting =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) AndroidLanguage(context.getSystemService(LocaleManager::class.java)) else StoredLanguage(settings)

    fun settings(scope: CoroutineScope, file: () -> File): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(ReplaceFileCorruptionHandler { emptyPreferences() }, scope = scope, produceFile = file)
}
