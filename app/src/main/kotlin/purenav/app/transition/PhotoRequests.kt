package purenav.app.transition

import coil3.PlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import purenav.core.model.MediaData

fun gridCacheKey(media: MediaData): String = "grid-${media.contentUri}"

fun gridPhotoRequest(context: PlatformContext, media: MediaData): ImageRequest =
    ImageRequest.Builder(context)
        .data(media.contentUri)
        .memoryCacheKey(gridCacheKey(media))
        .placeholderMemoryCacheKey(gridCacheKey(media))
        .build()

fun viewerPhotoRequest(context: PlatformContext, media: MediaData): ImageRequest =
    ImageRequest.Builder(context)
        .data(media.contentUri)
        .placeholderMemoryCacheKey(gridCacheKey(media))
        .crossfade(false)
        .build()
