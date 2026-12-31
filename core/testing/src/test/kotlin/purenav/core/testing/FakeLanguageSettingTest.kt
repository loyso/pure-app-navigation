package purenav.core.testing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import purenav.core.model.Language

class FakeLanguageSettingTest {
    @Test
    fun thereIsNoLanguageUntilOneIsChosen() = runTest {
        val setting = FakeLanguageSetting()
        assertEquals(null, setting.toApply.first())
        setting.choose(Language.Russian)
        assertEquals(Language.Russian, setting.toApply.first())
    }
}
