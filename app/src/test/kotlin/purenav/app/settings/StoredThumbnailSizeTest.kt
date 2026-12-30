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
import purenav.core.model.ThumbnailSize

class StoredThumbnailSizeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "settings.preferences_pb") }

    @Test
    fun nothingStoredMeansSmall() = runTest {
        inAProcess { assertEquals(ThumbnailSize.Small, it.size.first()) }
    }

    @Test
    fun aChoiceIsBackInTheNextProcess() = runTest {
        inAProcess { it.choose(ThumbnailSize.Large) }
        inAProcess { assertEquals(ThumbnailSize.Large, it.size.first()) }
    }

    @Test
    fun theLastChoiceWins() = runTest {
        inAProcess {
            it.choose(ThumbnailSize.Large)
            it.choose(ThumbnailSize.Medium)
            assertEquals(ThumbnailSize.Medium, it.size.first())
        }
        inAProcess { assertEquals(ThumbnailSize.Medium, it.size.first()) }
    }

    @Test
    fun aDamagedFileMeansSmallAndCanBeWrittenAgain() = runTest {
        file.writeBytes(byteArrayOf(-1, 2, -3, 4, -5))
        inAProcess {
            assertEquals(ThumbnailSize.Small, it.size.first())
            it.choose(ThumbnailSize.Medium)
        }
        inAProcess { assertEquals(ThumbnailSize.Medium, it.size.first()) }
    }

    @Test
    fun aChoiceThatCannotBeStoredHoldsUntilTheProcessEnds() = runTest {
        val setting = StoredThumbnailSize(FullStorage)
        setting.choose(ThumbnailSize.Large)
        assertEquals(ThumbnailSize.Large, setting.size.first())
    }

    @Test
    fun anUnreadableFileMeansSmall() = runTest {
        assertEquals(ThumbnailSize.Small, StoredThumbnailSize(FullStorage).size.first())
    }

    private suspend fun TestScope.inAProcess(use: suspend (StoredThumbnailSize) -> Unit) {
        val process = CoroutineScope(backgroundScope.coroutineContext + Job())
        use(StoredThumbnailSize(SettingsModule.settings(process) { file }))
        process.coroutineContext.job.cancelAndJoin()
    }

    private object FullStorage : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw IOException("unreadable") }

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences = throw IOException("full")
    }
}
