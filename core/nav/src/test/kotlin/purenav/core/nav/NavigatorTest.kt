package purenav.core.nav

import purenav.core.model.MediaId
import purenav.core.testing.FakeRouteStack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigatorTest {
    private val stack = FakeRouteStack()
    private val nav = Navigator(stack)

    @Test
    fun openViewerPushesIt() {
        nav.openViewer(MediaId(7))
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(7))), stack.routes)
    }

    @Test
    fun openViewerOfTheTopIsANoOp() {
        nav.openViewer(MediaId(7))
        nav.openViewer(MediaId(7))
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(7))), stack.routes)
    }

    @Test
    fun openViewerOfAnotherIdPushesIt() {
        nav.openViewer(MediaId(7))
        nav.openViewer(MediaId(8))
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(7)), Route.Viewer(MediaId(8))), stack.routes)
    }

    @Test
    fun knowsWhetherItIsOnAPhoto() {
        assertFalse(nav.isOnPhoto)
        nav.openViewer(MediaId(7))
        assertTrue(nav.isOnPhoto)
        nav.back()
        assertFalse(nav.isOnPhoto)
    }

    @Test
    fun backPopsTheTop() {
        nav.openViewer(MediaId(7))
        assertTrue(nav.back())
        assertEquals(listOf(Route.Grid), stack.routes)
    }

    @Test
    fun backAtTheRootIsRejected() {
        assertFalse(nav.back())
        assertEquals(listOf(Route.Grid), stack.routes)
    }

    @Test
    fun openDeepLinkReplacesTheStack() {
        nav.openViewer(MediaId(7))
        assertTrue(nav.openDeepLink("https://pureapp.example/photo/42"))
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(42))), stack.routes)
    }

    @Test
    fun openDeepLinkReadsTestLinksOnlyWhenAllowed() {
        assertFalse(nav.openDeepLink("pureapp-test://photo/42"))
        assertEquals(listOf<Route>(Route.Grid), stack.routes)
        assertTrue(nav.openDeepLink("pureapp-test://photo/42", testLinks = true))
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(42))), stack.routes)
    }

    @Test
    fun openDeepLinkOfAnInvalidUrlChangesNothing() {
        nav.openViewer(MediaId(7))
        assertFalse(nav.openDeepLink("https://pureapp.example/photo/abc"))
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(7))), stack.routes)
    }

    @Test
    fun showPhotoReplacesThePhotoOnTopSoBackReturnsToTheGrid() {
        nav.openViewer(MediaId(7))
        nav.showPhoto(MediaId(8))
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(8))), stack.routes)
        assertTrue(nav.back())
        assertEquals(listOf<Route>(Route.Grid), stack.routes)
    }

    @Test
    fun showPhotoOfTheTopChangesNothing() {
        nav.openViewer(MediaId(7))
        nav.showPhoto(MediaId(7))
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(7))), stack.routes)
    }

    @Test
    fun showPhotoOnTheGridChangesNothing() {
        nav.showPhoto(MediaId(7))
        assertEquals(listOf<Route>(Route.Grid), stack.routes)
    }

    @Test
    fun theEditorOpensOnlyOnThePhotoThatIsShown() {
        nav.openEditor(MediaId(7))
        assertEquals(listOf<Route>(Route.Grid), stack.routes)
        nav.openViewer(MediaId(7))
        nav.openEditor(MediaId(8))
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(7))), stack.routes)
        nav.openEditor(MediaId(7))
        nav.openEditor(MediaId(7))
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(7)), Route.Editor(MediaId(7))), stack.routes)
    }

    @Test
    fun aboutOpensOnceAndOnlyOnTheGrid() {
        nav.openAbout()
        nav.openAbout()
        assertEquals(listOf(Route.Grid, Route.About), stack.routes)
        nav.back()
        nav.openViewer(MediaId(7))
        nav.openAbout()
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(7))), stack.routes)
    }

    @Test
    fun leavingTheEditorTwiceStaysOnThePhoto() {
        nav.openViewer(MediaId(7))
        nav.openEditor(MediaId(7))
        nav.leaveEditor()
        nav.leaveEditor()
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(7))), stack.routes)
    }

    @Test
    fun thePhotoUnderTheEditorDoesNotChange() {
        nav.openViewer(MediaId(7))
        nav.openEditor(MediaId(7))
        nav.showPhoto(MediaId(8))
        assertEquals(listOf(Route.Grid, Route.Viewer(MediaId(7)), Route.Editor(MediaId(7))), stack.routes)
    }
}
