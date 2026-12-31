package purenav.core.nav

import kotlinx.serialization.json.Json
import purenav.core.model.MediaId
import kotlin.test.Test
import kotlin.test.assertEquals

class RouteSerializationTest {
    private fun roundTrip(route: Route): Route = Json.decodeFromString(Json.encodeToString(route))

    @Test
    fun gridRoundTrips() {
        assertEquals(Route.Grid, roundTrip(Route.Grid))
    }

    @Test
    fun aboutRoundTrips() {
        assertEquals(Route.About, roundTrip(Route.About))
    }

    @Test
    fun viewerRoundTrips() {
        assertEquals(Route.Viewer(MediaId(7)), roundTrip(Route.Viewer(MediaId(7))))
    }

    @Test
    fun editorRoundTrips() {
        assertEquals(Route.Editor(MediaId(7)), roundTrip(Route.Editor(MediaId(7))))
    }
}
