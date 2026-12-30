package purenav.core.testing

import purenav.core.model.MediaId
import purenav.core.nav.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FakeRouteStackTest {
    private val viewer = Route.Viewer(MediaId(7))

    @Test
    fun startsAtTheGrid() {
        assertEquals(listOf(Route.Grid), FakeRouteStack().routes)
    }

    @Test
    fun pushAddsOnTop() {
        val stack = FakeRouteStack()
        stack.push(viewer)
        assertEquals(listOf(Route.Grid, viewer), stack.routes)
    }

    @Test
    fun popRemovesTheTop() {
        val stack = FakeRouteStack(listOf(Route.Grid, viewer))
        assertTrue(stack.pop())
        assertEquals(listOf(Route.Grid), stack.routes)
    }

    @Test
    fun popAtTheRootIsRejected() {
        val stack = FakeRouteStack()
        assertFalse(stack.pop())
        assertEquals(listOf(Route.Grid), stack.routes)
    }

    @Test
    fun replaceTopKeepsWhatIsUnderneath() {
        val stack = FakeRouteStack(listOf(Route.Grid, Route.Viewer(MediaId(1))))
        stack.replaceTop(viewer)
        assertEquals(listOf(Route.Grid, viewer), stack.routes)
    }

    @Test
    fun replaceAllSwapsEveryRoute() {
        val stack = FakeRouteStack()
        stack.replaceAll(listOf(Route.Grid, viewer))
        assertEquals(listOf(Route.Grid, viewer), stack.routes)
    }

    @Test
    fun replaceAllRejectsAnEmptyList() {
        val stack = FakeRouteStack()
        assertFailsWith<IllegalArgumentException> { stack.replaceAll(emptyList()) }
        assertEquals(listOf(Route.Grid), stack.routes)
    }
}
