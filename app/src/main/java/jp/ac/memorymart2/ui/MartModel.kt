package jp.ac.memorymart2.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import jp.ac.memorymart2.R
import jp.ac.memorymart2.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

sealed interface Session {
    data object Welcome : Session
    data object Rules : Session
    data class Name(val id: String) : Session
    data class Ready(val id: String, val name: String) : Session
    data object Loading : Session
    data object Ending : Session
    data class CleanupError(val reason: MartMessage) : Session
    data class Error(val reason: MartMessage) : Session
}

class MartModel(val repo: MartRepository) : ViewModel() {
    val session = MutableStateFlow<Session>(Session.Welcome)
    val version = MutableStateFlow(0)
    val message = MutableStateFlow<MartMessage?>(null)
    val busy = MutableStateFlow(false)
    var lastTouch = SystemClock.elapsedRealtime()
        private set
    fun touch() { lastTouch = SystemClock.elapsedRealtime() }
    fun changed() { version.value++ }
    private var saving: Job? = null
    fun autosave(value: Draft) {
        saving?.cancel()
        saving = viewModelScope.launch {
            delay(180)
            attempt { repo.saveDraft(value) }.onFailure { message.value = failureMessage(it) }
        }
    }
    suspend fun finishSaving() { saving?.join() }

    fun end(delete: Boolean) = action {
        finishSaving()
        if (delete) repo.deleteAccount()
        session.value = Session.Ending
        message.value = null
        // Allow media and image composables to dispose before cache cleanup.
        delay(400)
        session.value = attempt { repo.leave() }.fold({ Session.Welcome },
            { Session.CleanupError(failureMessage(it)) })
    }

    fun enter(accept: Boolean = false) {
        if (session.value == Session.Loading) return
        session.value = Session.Loading
        viewModelScope.launch {
            session.value = attempt { repo.enter(accept) }.fold({ result ->
                touch()
                if (result == null) Session.Rules
                else result.second?.let { Session.Ready(result.first,it) } ?: Session.Name(result.first)
            }, { Session.Error(failureMessage(it)) })
        }
    }

    fun rename(id: String, value: String, first: Boolean) = action {
        repo.name(value,first)
        session.value = Session.Ready(id,value.trim())
        touch()
        changed()
    }

    fun sessionExpired() {
        message.value = MartMessage(R.string.expired)
        session.value = Session.Welcome
    }

    fun action(block: suspend () -> Unit) {
        if (!busy.compareAndSet(false,true)) return
        viewModelScope.launch {
            try {
                attempt { block() }.onFailure {
                    val reason = failureMessage(it)
                    if (reason.id == R.string.expired) sessionExpired() else message.value = reason
                }
            } finally { busy.value = false }
        }
    }
}
