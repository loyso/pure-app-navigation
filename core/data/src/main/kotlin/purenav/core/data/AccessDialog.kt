package purenav.core.data

enum class AccessDialog { Expected, Doubtful, Blocked }

fun AccessDialog.afterRefusal(rationaleBefore: Boolean, rationaleAfter: Boolean): AccessDialog = when {
    rationaleAfter -> AccessDialog.Expected
    rationaleBefore || this != AccessDialog.Expected -> AccessDialog.Blocked
    else -> AccessDialog.Doubtful
}
