package purenav.core.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

class DatabaseErrors(private val isDatabaseError: (Throwable) -> Boolean) {
    suspend fun <T> nullOnError(work: suspend () -> T): T? = try {
        work()
    } catch (error: Exception) {
        if (isDatabaseError(error)) null else throw error
    }

    fun <T> onError(nothing: T, read: Flow<T>): Flow<T> =
        read.catch { error -> if (isDatabaseError(error)) emit(nothing) else throw error }
}
