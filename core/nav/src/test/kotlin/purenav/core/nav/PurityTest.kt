package purenav.core.nav

import kotlin.test.Test
import kotlin.test.assertFailsWith

class PurityTest {
    @Test
    fun androidIsOffTheClasspath() {
        assertFailsWith<ClassNotFoundException> {
            Class.forName("android.os.Bundle")
        }
    }
}
