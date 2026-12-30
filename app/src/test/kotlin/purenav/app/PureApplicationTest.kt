package purenav.app

import androidx.test.core.app.ApplicationProvider
import kotlin.test.Test
import kotlin.test.assertSame
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PureApplicationTest {
    @Test
    fun coilUsesTheLoaderFromTheGraph() {
        val app = ApplicationProvider.getApplicationContext<PureApplication>()
        assertSame(app.imageLoader.get(), app.newImageLoader(app))
    }
}
