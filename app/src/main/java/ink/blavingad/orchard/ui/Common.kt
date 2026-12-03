package ink.blavingad.orchard.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ink.blavingad.orchard.data.remote.friendly
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Base view model: one-shot snackbar messages and a guarded "busy" action runner. */
abstract class OrchardViewModel : ViewModel() {
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    private val _busy = MutableStateFlow<String?>(null)
    /** Name of the action in flight, or null. */
    val busy: StateFlow<String?> = _busy.asStateFlow()

    protected fun say(message: String) {
        _messages.trySend(message)
    }

    /**
     * Runs [block] unless another action is running. Says [success] when it
     * worked and the server's own words when it didn't.
     */
    protected fun action(
        name: String,
        success: String? = null,
        after: (suspend () -> Unit)? = null,
        block: suspend () -> Unit,
    ) {
        if (_busy.value != null) return
        _busy.value = name
        viewModelScope.launch {
            try {
                block()
                success?.let(::say)
                after?.invoke()
            } catch (e: Exception) {
                say(e.friendly())
            } finally {
                _busy.value = null
            }
        }
    }
}

@Composable
fun CollectMessages(viewModel: OrchardViewModel, host: SnackbarHostState) {
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { host.showSnackbar(it) }
    }
}
