package purenav.app

import android.app.LocaleManager
import android.content.res.Configuration
import android.os.LocaleList
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import purenav.app.di.DatabaseModule
import purenav.app.di.PermissionModule
import purenav.app.di.SourceModule
import purenav.app.testing.PicturesRule
import purenav.core.data.Access
import purenav.core.data.MediaSource
import purenav.core.data.PermissionStatus
import purenav.core.db.EditDraftDao
import purenav.core.db.MediaDao
import purenav.core.db.ShownVersionDao
import purenav.core.model.MediaWire
import purenav.core.testing.FakeEditDraftDao
import purenav.core.testing.FakeMediaDao
import purenav.core.testing.FakeMediaSource
import purenav.core.testing.FakePermissionStatus
import purenav.core.testing.FakeShownVersionDao

@HiltAndroidTest
@UninstallModules(DatabaseModule::class, SourceModule::class, PermissionModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class LanguageTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val pictures = PicturesRule()

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    @BindValue
    val source: MediaSource = FakeMediaSource((1L..60L).map { MediaWire(it, "content://media/external/images/media/$it", 100, 100, 0, it, "image/jpeg", null) })

    @BindValue
    val permissions: PermissionStatus = FakePermissionStatus(Access.Granted)

    @BindValue
    val shownVersions: ShownVersionDao = FakeShownVersionDao()

    @BindValue
    val drafts: EditDraftDao = FakeEditDraftDao()

    @BindValue
    val dao: MediaDao = FakeMediaDao(shownVersions = shownVersions)

    @Test
    @Config(sdk = [32])
    fun theLanguageChangesUnderTheOpenMenuAndNothingElseDoes() {
        scrollTo("Photo 20")
        val top = topOf("Photo 20")
        val activity = compose.activity
        openTheMenu("Menu")
        compose.onNodeWithText("ru").performClick()
        compose.onNodeWithText("Тема").assertIsDisplayed()
        compose.onNodeWithText("ru").assertIsSelected()
        assertEquals(top, topOf("Фото 20"))
        assertSame(activity, compose.activity)
        compose.onNodeWithText("en").performClick()
        compose.onNodeWithText("Theme").assertIsDisplayed()
        assertEquals(top, topOf("Photo 20"))
    }

    @Test
    @Config(sdk = [32])
    fun theChosenLanguageIsThereAfterARebuildAndWhenNightFalls() {
        openTheMenu("Menu")
        compose.onNodeWithText("ru").performClick()
        compose.activityRule.scenario.recreate()
        await("Фото 60")
        compose.runOnUiThread {
            val night = Configuration(compose.activity.resources.configuration)
            night.setLocales(LocaleList.forLanguageTags("en"))
            night.uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
            @Suppress("DEPRECATION")
            compose.activity.resources.updateConfiguration(night, compose.activity.resources.displayMetrics)
            compose.activity.onConfigurationChanged(night)
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Фото 60").assertIsDisplayed()
    }

    @Test
    fun fromAndroid13TheSystemKeepsTheChoice() {
        val android = compose.activity.getSystemService(LocaleManager::class.java)
        openTheMenu("Menu")
        compose.onNodeWithText("ru").performClick()
        compose.waitForIdle()
        assertEquals("ru", android.applicationLocales.toLanguageTags())
    }

    @Test
    @Config(qualifiers = "ru", sdk = [32])
    fun aRussianPhoneStartsInRussianAndCanChooseEnglish() {
        openTheMenu("Меню")
        compose.onNodeWithText("en").performClick()
        compose.onNodeWithText("Theme").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de")
    fun aGermanPhoneGetsEnglish() {
        openTheMenu("Menu")
        compose.onNodeWithText("en").assertIsSelected()
    }

    private fun scrollTo(photo: String) {
        await("Photo 60")
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription(photo))
    }

    private fun openTheMenu(name: String) {
        await(name)
        compose.onNodeWithContentDescription(name).performClick()
        compose.waitForIdle()
    }

    private fun await(description: String) {
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun topOf(description: String): Float = compose.onNodeWithContentDescription(description).fetchSemanticsNode().boundsInRoot.top
}
