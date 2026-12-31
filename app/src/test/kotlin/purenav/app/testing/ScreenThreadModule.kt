package purenav.app.testing

import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import purenav.app.di.ApplicationScope
import purenav.app.di.CoroutinesModule
import purenav.app.di.Dispatcher
import purenav.app.di.PureDispatchers

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [CoroutinesModule::class])
object ScreenThreadModule {
    @Provides
    @Dispatcher(PureDispatchers.IO)
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Dispatcher(PureDispatchers.Default)
    fun whereIdlenessIsSeen(): CoroutineDispatcher = Dispatchers.Main.immediate

    @Provides
    @Singleton
    @ApplicationScope
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
