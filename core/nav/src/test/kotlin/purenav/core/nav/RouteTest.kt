package purenav.core.nav

import purenav.core.model.MediaId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class RouteTest {
    @Test
    fun viewersOfTheSameIdAreEqual() {
        assertEquals<Route>(Route.Viewer(MediaId(7)), Route.Viewer(MediaId(7)))
    }

    @Test
    fun viewersOfDistinctIdsAreUnequal() {
        assertNotEquals<Route>(Route.Viewer(MediaId(7)), Route.Viewer(MediaId(8)))
    }

    @Test
    fun gridIsNotAViewer() {
        assertNotEquals<Route>(Route.Grid, Route.Viewer(MediaId(7)))
    }
}
