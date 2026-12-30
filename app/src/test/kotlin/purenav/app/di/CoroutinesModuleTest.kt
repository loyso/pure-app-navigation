package purenav.app.di

import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

@OptIn(ExperimentalCoroutinesApi::class)
class CoroutinesModuleTest {
    private val test = TestScope()
    private val scope = CoroutinesModule.appScope(StandardTestDispatcher(test.testScheduler)) +
        CoroutineExceptionHandler { _, _ -> }

    @Test
    fun oneFailedJobLeavesTheAppScopeWorking() {
        scope.launch { error("boom") }
        test.runCurrent()
        var ranAfter = false
        scope.launch { ranAfter = true }
        test.runCurrent()
        assertTrue(scope.isActive)
        assertTrue(ranAfter)
    }
}
