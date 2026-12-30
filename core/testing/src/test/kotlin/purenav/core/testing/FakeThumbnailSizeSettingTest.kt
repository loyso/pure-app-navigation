package purenav.core.testing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import purenav.core.model.ThumbnailSize

class FakeThumbnailSizeSettingTest {
    @Test
    fun theLastChoiceIsTheSize() = runTest {
        val setting = FakeThumbnailSizeSetting()
        setting.choose(ThumbnailSize.Large)
        assertEquals(ThumbnailSize.Large, setting.size.first())
    }

    @Test
    fun aSizeThatIsNotReadYetIsNoSize() = runTest {
        assertEquals(null, withTimeoutOrNull(1) { FakeThumbnailSizeSetting(initial = null).size.first() })
    }
}
