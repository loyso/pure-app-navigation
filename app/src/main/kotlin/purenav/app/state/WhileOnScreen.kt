package purenav.app.state

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.SharingStarted

private val LongestScreenRebuild = 5.seconds

val WhileOnScreen: SharingStarted = SharingStarted.WhileSubscribed(LongestScreenRebuild.inWholeMilliseconds)
