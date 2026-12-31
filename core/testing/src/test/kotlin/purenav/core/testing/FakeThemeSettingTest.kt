package purenav.core.testing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import purenav.core.model.ThemeChoice

class FakeThemeSettingTest {
    @Test
    fun theLastChoiceIsTheTheme() = runTest {
        val setting = FakeThemeSetting()
        setting.choose(ThemeChoice.Dark)
        assertEquals(ThemeChoice.Dark, setting.theme.first())
    }

    @Test
    fun aThemeThatIsNotReadYetIsNoTheme() = runTest {
        assertEquals(null, withTimeoutOrNull(1) { FakeThemeSetting(initial = null).theme.first() })
    }
}
