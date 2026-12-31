package purenav.core.model

data class PhotoName(val base: String, val edit: Int?)

fun photoName(displayName: String): PhotoName = nameOf(displayName.withoutExtension())

fun editedName(base: String, edit: Int): String = "$base$EDIT_MARK$edit.jpg"

fun String.withoutExtension(): String = substringBeforeLast('.')

private fun nameOf(stem: String): PhotoName {
    if (EDIT_MARK !in stem) return PhotoName(stem, edit = null)
    val (base, number) = nameOfAnEdit.matchEntire(stem)?.destructured ?: return PhotoName(stem, edit = null)
    return PhotoName(base, number.toInt())
}

private const val EDIT_MARK = "_edit"

private val nameOfAnEdit = Regex("""(.+)$EDIT_MARK([1-9]\d{0,5})(?: \(\d+\))?""")
