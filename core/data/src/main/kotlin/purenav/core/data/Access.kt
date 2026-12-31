package purenav.core.data

enum class Access { NeedsPermission, Partial, Granted }

fun requiredPermissions(sdkInt: Int): List<String> = when {
    sdkInt >= ANDROID_14 -> listOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO, READ_MEDIA_VISUAL_USER_SELECTED)
    sdkInt >= ANDROID_13 -> listOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO)
    else -> listOf(READ_EXTERNAL_STORAGE)
}

fun interpretAccess(sdkInt: Int, granted: Set<String>): Access = when {
    sdkInt >= ANDROID_14 && READ_MEDIA_IMAGES in granted -> Access.Granted
    sdkInt >= ANDROID_14 && READ_MEDIA_VISUAL_USER_SELECTED in granted -> Access.Partial
    sdkInt == ANDROID_13 && READ_MEDIA_IMAGES in granted -> Access.Granted
    sdkInt < ANDROID_13 && READ_EXTERNAL_STORAGE in granted -> Access.Granted
    else -> Access.NeedsPermission
}

fun seesPhotosButNoVideos(sdkInt: Int, granted: Set<String>): Boolean =
    sdkInt >= ANDROID_13 && READ_MEDIA_IMAGES in granted && READ_MEDIA_VIDEO !in granted

private const val ANDROID_13 = 33
private const val ANDROID_14 = 34

private const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
private const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
private const val READ_MEDIA_VIDEO = "android.permission.READ_MEDIA_VIDEO"
private const val READ_MEDIA_VISUAL_USER_SELECTED = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
