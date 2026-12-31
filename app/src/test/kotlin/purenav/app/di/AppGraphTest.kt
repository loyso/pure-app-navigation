package purenav.app.di

import android.content.Context
import coil3.ImageLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import purenav.app.media.MediaStoreSource
import purenav.app.permission.AndroidPermissionStatus
import purenav.app.settings.StoredTheme
import purenav.app.settings.StoredThumbnailSize
import purenav.core.data.MediaIndexer
import purenav.core.data.MediaRepository
import purenav.core.data.MediaSource
import purenav.core.data.PermissionStatus
import purenav.core.data.ThemeSetting
import purenav.core.data.ThumbnailSizeSetting
import purenav.core.db.PureDatabase

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class AppGraphTest {
    @get:Rule
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var repository: MediaRepository
    @Inject lateinit var sameRepository: MediaRepository
    @Inject lateinit var indexer: MediaIndexer
    @Inject lateinit var source: MediaSource
    @Inject lateinit var permissions: PermissionStatus
    @Inject lateinit var thumbnailSize: ThumbnailSizeSetting
    @Inject lateinit var theme: ThemeSetting
    @Inject lateinit var database: PureDatabase
    @Inject lateinit var imageLoader: ImageLoader
    @Inject lateinit var sameImageLoader: ImageLoader
    @Inject @ApplicationContext lateinit var context: Context

    @Before
    fun inject() {
        hilt.inject()
    }

    @Test
    fun theRealAdaptersAreBound() {
        assertIs<MediaStoreSource>(source)
        assertIs<AndroidPermissionStatus>(permissions)
        assertIs<StoredThumbnailSize>(thumbnailSize)
        assertIs<StoredTheme>(theme)
    }

    @Test
    fun oneRepositoryForTheWholeProcess() {
        assertSame(repository, sameRepository)
    }

    @Test
    fun oneImageLoaderForTheWholeProcess() {
        assertSame(imageLoader, sameImageLoader)
    }

    @Test
    fun buildingTheGraphOpensNoDatabaseFile() {
        assertFalse(context.getDatabasePath(DatabaseModule.DATABASE_NAME).exists())
    }
}
