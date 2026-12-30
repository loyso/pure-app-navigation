package purenav.app.transition

enum class FlightLayer {
    Thumbnail,
    Photo,
    Buttons,
    ;

    val zIndex: Float get() = ordinal.toFloat()
}
