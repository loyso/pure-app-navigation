package purenav.app.transition

import coil3.PlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import purenav.core.model.MediaData
import purenav.core.model.MediaId

fun gridCacheKey(id: MediaId): String = "grid-${id.value}"

fun gridPhotoRequest(context: PlatformContext, media: MediaData): ImageRequest =
    ImageRequest.Builder(context)
        .data(media.contentUri)
        .memoryCacheKey(gridCacheKey(media.id))
        .placeholderMemoryCacheKey(gridCacheKey(media.id))
        .build()

fun viewerPhotoRequest(context: PlatformContext, media: MediaData): ImageRequest =
    ImageRequest.Builder(context)
        .data(media.contentUri)
        .placeholderMemoryCacheKey(gridCacheKey(media.id))
        .crossfade(false)
        .build()
