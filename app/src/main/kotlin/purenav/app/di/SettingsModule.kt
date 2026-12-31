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
import purenav.app.settings.StoredSettings
import purenav.core.data.SettingsStore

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
    fun settingsStore(@ApplicationContext context: Context, settings: DataStore<Preferences>): SettingsStore {
        val stored = StoredSettings(settings)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) AndroidLanguage(stored, context.getSystemService(LocaleManager::class.java)) else stored
    }

    fun settings(scope: CoroutineScope, file: () -> File): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(ReplaceFileCorruptionHandler { emptyPreferences() }, scope = scope, produceFile = file)
}
