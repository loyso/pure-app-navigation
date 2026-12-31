package purenav.core.nav

import purenav.core.model.MediaId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ParseRouteTest {
    private val photo42 = listOf(Route.Grid, Route.Viewer(MediaId(42)))

    @Test
    fun photoUrlBecomesTheWholePath() {
        assertEquals(photo42, parseRoute("https://pureapp.example/photo/42"))
    }

    @Test
    fun rootUrlBecomesTheGrid() {
        assertEquals(listOf(Route.Grid), parseRoute("https://pureapp.example/"))
        assertEquals(listOf(Route.Grid), parseRoute("https://pureapp.example"))
    }

    @Test
    fun aboutIsOverTheGridToo() {
        assertEquals(listOf(Route.Grid, Route.About), parseRoute("https://pureapp.example/about"))
        assertEquals(listOf(Route.Grid, Route.About), parseRoute("pureapp-test://about", testLinks = true))
    }

    @Test
    fun testLinksTakePhotoAsTheHost() {
        assertEquals(photo42, parseRoute("pureapp-test://photo/42", testLinks = true))
    }

    @Test
    fun testLinksAreRejectedUnlessAllowed() {
        assertNull(parseRoute("pureapp-test://photo/42"))
    }

    @Test
    fun anythingElseIsRejected() {
        listOf(
            "https://pureapp.example/photo/abc",
            "https://pureapp.example/photo/",
            "https://pureapp.example/photo",
            "https://pureapp.example/about/42",
            "https://pureapp.example/album/42",
            "https://pureapp.example/photo/42/edit",
            "https://other.example/photo/42",
            "http://pureapp.example/photo/42",
            "pureapp-test://album/42",
            "not a url",
            "",
        ).forEach { assertNull(parseRoute(it, testLinks = true), it) }
    }
}
