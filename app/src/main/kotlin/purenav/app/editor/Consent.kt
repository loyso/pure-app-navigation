package purenav.app.editor

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    fun onShown() {
        unseen.value = null
    }

    fun onAnswer(isGiven: Boolean) {
        answers.trySend(isGiven)
    }
}

@Composable
fun ConsentDialogs(consent: Consent) {
    val request by consent.request.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { answer ->
        consent.onAnswer(answer.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(request) {
        val dialog = request as? ConsentDialog ?: return@LaunchedEffect
        consent.onShown()
        launcher.launch(IntentSenderRequest.Builder(dialog.sender).build())
    }
}
