package purenav.app.transition

import coil3.PlatformContext
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import purenav.core.model.MediaData

fun gridCacheKey(contentUri: String): String = "grid-$contentUri"

fun gridPhotoRequest(context: PlatformContext, media: MediaData): ImageRequest =
    ImageRequest.Builder(context)
        .data(media.contentUri)
        .memoryCacheKey(gridCacheKey(media.contentUri))
        .placeholderMemoryCacheKey(gridCacheKey(media.contentUri))
        .build()

fun viewerPhotoRequest(context: PlatformContext, contentUri: String, until: MemoryCache.Key = MemoryCache.Key(gridCacheKey(contentUri))): ImageRequest =
    ImageRequest.Builder(context)
        .data(contentUri)
        .placeholderMemoryCacheKey(until)
        .crossfade(false)
        .build()
