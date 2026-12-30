package purenav.core.model

data class PhotoTransitionKey(val mediaId: MediaId, val role: PhotoTransitionRole)

enum class PhotoTransitionRole { Image, Container }
