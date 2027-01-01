package purenav.app.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import purenav.app.di.SettingsModule
import purenav.core.data.Settings
import purenav.core.model.Language
import purenav.core.model.ThemeChoice
import purenav.core.model.ThumbnailSize

class StoredSettingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "settings.preferences_pb") }

    @Test
    fun nothingStoredMeansSmall() = runTest {
        inAProcess { assertEquals(ThumbnailSize.Small, it.settings.first().size) }
    }

    @Test
    fun aChoiceIsBackInTheNextProcess() = runTest {
        inAProcess { it.change { settings -> settings.copy(size = ThumbnailSize.Large) } }
        inAProcess { assertEquals(ThumbnailSize.Large, it.settings.first().size) }
    }

    @Test
    fun theLastChoiceWins() = runTest {
        inAProcess {
            it.change { settings -> settings.copy(size = ThumbnailSize.Large) }
            it.change { settings -> settings.copy(size = ThumbnailSize.Medium) }
            assertEquals(ThumbnailSize.Medium, it.settings.first().size)
        }
        inAProcess { assertEquals(ThumbnailSize.Medium, it.settings.first().size) }
    }

    @Test
    fun theSettingsShareAFileAndKeepEachOther() = runTest {
        inAProcess {
            it.change { settings -> settings.copy(theme = ThemeChoice.Dark) }
            it.change { settings -> settings.copy(size = ThumbnailSize.Large, language = Language.Russian) }
        }
        inAProcess { assertEquals(Settings(ThumbnailSize.Large, ThemeChoice.Dark, Language.Russian), it.settings.first()) }
    }

    @Test
    fun soundAndAutoplayAreOnUntilTheyAreSwitchedOff() = runTest {
        inAProcess {
            assertEquals(true to true, it.settings.first().run { sound to autoplay })
            it.change { settings -> settings.copy(sound = false, autoplay = false) }
        }
        inAProcess { assertEquals(false to false, it.settings.first().run { sound to autoplay }) }
    }

    @Test
    fun aDamagedFileMeansSmallAndCanBeWrittenAgain() = runTest {
        file.writeBytes(byteArrayOf(-1, 2, -3, 4, -5))
        inAProcess {
            assertEquals(ThumbnailSize.Small, it.settings.first().size)
            it.change { settings -> settings.copy(size = ThumbnailSize.Medium) }
        }
        inAProcess { assertEquals(ThumbnailSize.Medium, it.settings.first().size) }
    }

    @Test
    fun aChoiceThatCannotBeStoredHoldsUntilTheProcessEnds() = runTest {
        val setting = StoredSettings(FullStorage)
        setting.change { settings -> settings.copy(size = ThumbnailSize.Large) }
        assertEquals(ThumbnailSize.Large, setting.settings.first().size)
    }

    @Test
    fun anUnreadableFileMeansSmall() = runTest {
        assertEquals(ThumbnailSize.Small, StoredSettings(FullStorage).settings.first().size)
    }

    private suspend fun TestScope.inAProcess(use: suspend (StoredSettings) -> Unit) {
        val process = CoroutineScope(backgroundScope.coroutineContext + Job())
        use(StoredSettings(SettingsModule.settings(process) { file }))
        process.coroutineContext.job.cancelAndJoin()
    }

    private object FullStorage : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw IOException("unreadable") }

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences = throw IOException("full")
    }
}
