package purenav.app.editor

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import purenav.app.media.ConsentDialog
import purenav.core.data.ConsentRequest

class Consent {
    private val unseen = MutableStateFlow<ConsentRequest?>(null)
    private val answers = Channel<Boolean>(Channel.CONFLATED)

    val request: StateFlow<ConsentRequest?> = unseen.asStateFlow()

    suspend fun ask(request: ConsentRequest): Boolean {
        answers.tryReceive().getOrNull()?.let { return it }
        unseen.value = request
        return answers.receive()
    }

    fun takeRequest(): ConsentRequest? = unseen.getAndUpdate { null }

    fun onAnswer(isGiven: Boolean) {
        unseen.value = null
        answers.trySend(isGiven)
    }
}

@Composable
fun ConsentDialogs(consent: Consent) {
    val request by consent.request.collectAsStateWithLifecycle()
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { answer ->
        isOpen = false
        consent.onAnswer(answer.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(request) {
        val dialog = consent.takeRequest() as? ConsentDialog ?: return@LaunchedEffect
        if (isOpen) return@LaunchedEffect
        isOpen = true
        launcher.launch(IntentSenderRequest.Builder(dialog.sender).build())
    }
}
