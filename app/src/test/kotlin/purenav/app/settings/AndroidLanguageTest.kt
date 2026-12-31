package purenav.app.settings

import android.app.LocaleManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import purenav.core.data.Settings
import purenav.core.model.Language
import purenav.core.model.ThemeChoice
import purenav.core.testing.FakeSettingsStore

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AndroidLanguageTest {
    private val android = RuntimeEnvironment.getApplication().getSystemService(LocaleManager::class.java)
    private val stored = FakeSettingsStore(Settings(language = Language.Russian))
    private val store = AndroidLanguage(stored, android)

    @Test
    fun aLanguageStoredBeforeAnUpdateOfAndroidNoLongerCounts() = runTest {
        assertEquals(null, store.settings.first().language)
        store.change { it.copy(theme = ThemeChoice.Dark) }
        assertEquals(Settings(theme = ThemeChoice.Dark), store.settings.first())
        assertEquals("", android.applicationLocales.toLanguageTags())
    }

    @Test
    fun aChosenLanguageGoesToAndroid() = runTest {
        store.change { it.copy(language = Language.Russian) }
        assertEquals(Language.Russian.tag, android.applicationLocales.toLanguageTags())
        assertEquals(null, store.settings.first().language)
    }
}
