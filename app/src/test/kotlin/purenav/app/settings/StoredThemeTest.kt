package purenav.app.settings

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import purenav.app.di.SettingsModule
import purenav.core.model.ThemeChoice
import purenav.core.model.ThumbnailSize

class StoredThemeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun nothingStoredMeansThePhonesTheme() = runTest {
        inAProcess { theme, _ -> assertEquals(ThemeChoice.System, theme.theme.first()) }
    }

    @Test
    fun theThemeAndTheThumbnailSizeShareAFile() = runTest {
        inAProcess { theme, size ->
            theme.choose(ThemeChoice.Dark)
            size.choose(ThumbnailSize.Large)
        }
        inAProcess { theme, size ->
            assertEquals(ThemeChoice.Dark, theme.theme.first())
            assertEquals(ThumbnailSize.Large, size.size.first())
        }
    }

    private suspend fun TestScope.inAProcess(use: suspend (StoredTheme, StoredThumbnailSize) -> Unit) {
        val process = CoroutineScope(backgroundScope.coroutineContext + Job())
        val settings = SettingsModule.settings(process) { File(folder.root, "settings.preferences_pb") }
        use(StoredTheme(settings), StoredThumbnailSize(settings))
        process.coroutineContext.job.cancelAndJoin()
    }
}
