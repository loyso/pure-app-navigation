package purenav.core.nav

import androidx.compose.runtime.snapshots.Snapshot
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import purenav.core.model.MediaId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavBackStackAdapterTest {
    private val viewer = Route.Viewer(MediaId(42))
    private val backStack = NavBackStack<NavKey>(Route.Grid)
    private val adapter = NavBackStackAdapter(backStack)

    @Test
    fun pushAppendsToBackStack() {
        adapter.push(viewer)
        assertEquals(listOf(Route.Grid, viewer), backStack.toList())
        assertEquals(listOf(Route.Grid, viewer), adapter.routes)
    }

    @Test
    fun popRemovesTop() {
        adapter.push(viewer)
        assertTrue(adapter.pop())
        assertEquals(listOf<NavKey>(Route.Grid), backStack.toList())
    }

    @Test
    fun popAtRootIsRejected() {
        assertFalse(adapter.pop())
        assertEquals(listOf<NavKey>(Route.Grid), backStack.toList())
    }

    @Test
    fun replaceTopKeepsWhatIsUnderneath() {
        adapter.push(Route.Viewer(MediaId(1)))
        adapter.replaceTop(viewer)
        assertEquals(listOf(Route.Grid, viewer), backStack.toList())
    }

    @Test
    fun replaceAllReplacesBackStack() {
        adapter.push(Route.Viewer(MediaId(1)))
        adapter.replaceAll(listOf(Route.Grid, viewer))
        assertEquals(listOf(Route.Grid, viewer), backStack.toList())
    }

    @Test
    fun replaceAllAppliesAsOneSnapshot() {
        var applies = 0
        val handle = Snapshot.registerApplyObserver { _, _ -> applies++ }
        try {
            adapter.replaceAll(listOf(Route.Grid, viewer))
        } finally {
            handle.dispose()
        }
        assertEquals(1, applies)
    }

    @Test
    fun replaceAllRejectsEmpty() {
        assertFailsWith<IllegalArgumentException> { adapter.replaceAll(emptyList()) }
        assertEquals(listOf<NavKey>(Route.Grid), backStack.toList())
    }
}
