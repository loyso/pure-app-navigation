package purenav.core.testing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import purenav.core.data.Access
import purenav.core.data.AccessDialog
import purenav.core.data.PermissionStatus
import purenav.core.data.afterRefusal

class FakePermissionStatus(initial: Access = Access.NeedsPermission) : PermissionStatus {
    private val current = MutableStateFlow(initial)

    override val access: StateFlow<Access> = current

    private val currentDialog = MutableStateFlow(AccessDialog.Expected)

    override val dialog: StateFlow<AccessDialog> = currentDialog

    var refreshCount = 0
        private set

    override fun refresh() {
        refreshCount++
    }

    override fun onAnswer(rationaleBefore: Boolean, rationaleAfter: Boolean) {
        refresh()
        if (current.value == Access.NeedsPermission) currentDialog.update { it.afterRefusal(rationaleBefore, rationaleAfter) }
    }

    fun set(access: Access) {
        current.value = access
        if (access != Access.NeedsPermission) currentDialog.value = AccessDialog.Expected
    }
}
