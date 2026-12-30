package purenav.core.model

data class PhotoName(val base: String, val edit: Int?)

fun photoName(displayName: String): PhotoName = nameOf(displayName.withoutExtension())

fun editedName(base: String, edit: Int): String = "${base}_edit$edit.jpg"

fun nameBeforeEdits(displayName: String): String =
    generateSequence(photoName(displayName)) { name -> if (name.edit == null) null else nameOf(name.base) }.last().base

fun String.withoutExtension(): String = substringBeforeLast('.')

private fun nameOf(stem: String): PhotoName {
    val (base, number) = nameOfAnEdit.matchEntire(stem)?.destructured ?: return PhotoName(stem, edit = null)
    return PhotoName(base, number.toInt())
}

private val nameOfAnEdit = Regex("""(.+)_edit([1-9]\d{0,5})(?: \(\d+\))?""")
