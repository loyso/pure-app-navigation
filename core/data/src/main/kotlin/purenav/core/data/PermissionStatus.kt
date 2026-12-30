package purenav.core.data

import kotlinx.coroutines.flow.StateFlow

interface PermissionStatus {
    val access: StateFlow<Access>

    val dialog: StateFlow<AccessDialog>

    fun refresh()

    fun onAnswer(rationaleBefore: Boolean, rationaleAfter: Boolean)
}
