package purenav.app.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import purenav.app.permission.AndroidPermissionStatus
import purenav.core.data.PermissionStatus

@Module
@InstallIn(SingletonComponent::class)
object PermissionModule {
    @Provides
    @Singleton
    fun permissionStatus(@ApplicationContext context: Context): PermissionStatus = AndroidPermissionStatus(context)
}
