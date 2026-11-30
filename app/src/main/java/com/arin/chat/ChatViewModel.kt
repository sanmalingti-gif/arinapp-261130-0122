package com.arin.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.arin.data.AppContainer
import com.arin.data.ChatMessage
import com.arin.data.ChatSession
import com.arin.godmode.GodmodeManager
import com.arin.llm.LlmClient
import com.arin.llm.Prompt
import com.arin.llm.Provider
import com.arin.llm.Providers
import com.arin.selffix.GmCore
import com.arin.selffix.GmGate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

class ChatViewModel(private val container: AppContainer) : ViewModel() {

    data class Message(
        val id: Long,
        val text: String,
        val fromUser: Boolean,
        val note: String? = null
    )

    data class UiState(
        val messages: List<Message> = emptyList(),
        val input: String = "",
        val sending: Boolean = false,
        val error: String? = null,
        val session: Long = 0L
    )

    private data class Step(val text: String, val kind: GmCore.Kind, val fatal: String?)

    private val store = container.chatStore
    private val counter = AtomicLong(System.currentTimeMillis())
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    val settings = container.settingsStore.state

    init {
        viewModelScope.launch {
            store.load()
            val latest = store.sessions.value.firstOrNull()
            if (latest != null) open(latest.id) else startNew()
        }
    }

    /** Called when the screen appears, so tapping a chat in the list opens it. */
    fun applyPendingOpen() {
        viewModelScope.launch {
            val id = store.consumePending() ?: return@launch
            open(id)
        }
    }

    fun newChat() {
        viewModelScope.launch { startNew() }
    }

    private suspend fun startNew() {
        val id = System.currentTimeMillis()
        _state.value = UiState(session = id)
        store.save(ChatSession(id, "New chat", id, emptyList()))
    }

    private suspend fun open(id: Long) {
        val session = store.sessions.value.firstOrNull { it.id == id } ?: return
        _state.value = UiState(
            session = session.id,
            messages = session.messages.map { Message(it.id, it.text, it.fromUser, it.note) }
        )
    }

    private fun persist() {
        val current = _state.value
        val sessionId = if (current.session == 0L) System.currentTimeMillis() else current.session
        if (current.session == 0L) {
            _state.value = current.copy(session = sessionId)
        }
        val title = current.messages.firstOrNull { it.fromUser }?.text?.take(60)?.replace("\n", " ")
            ?: "New chat"
        val messages = current.messages.map { ChatMessage(it.id, it.text, it.fromUser, it.note) }
        viewModelScope.launch {
            store.save(ChatSession(sessionId, title, System.currentTimeMillis(), messages))
        }
    }

    fun onInput(text: String) {
        _state.value = _state.value.copy(input = text)
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    fun send() {
        val task = _state.value.input.trim()
        if (task.isEmpty() || _state.value.sending) return
        val provider = Providers.active(container.settingsStore.state.value)
        _state.value = _state.value.copy(
            input = "",
            sending = true,
            error = null,
            messages = _state.value.messages + Message(counter.incrementAndGet(), task, true)
        )
        persist()
        if (provider == null) {
            _state.value = _state.value.copy(sending = false, error = NO_PROVIDER)
            return
        }
        viewModelScope.launch { runAttempts(provider, task) }
    }

    private suspend fun runAttempts(provider: Provider, task: String) {
        var attempt = 1
        var previous: String? = null
        var bestText: String? = null
        var bestKind = GmCore.Kind.EMPTY

        while (true) {
            val step = attemptOnce(provider, task, attempt, previous)

            if (step.fatal != null) {
                val kept = bestText
                if (kept != null) surface(GmCore.clean(kept), step.fatal) else fail(step.fatal)
                return
            }

            if (rank(step.kind) > rank(bestKind)) {
                bestKind = step.kind
                bestText = step.text
            }

            if (step.kind == GmCore.Kind.FINE) {
                surface(step.text, null)
                return
            }
            if (!GmGate.isOn() || !GmGate.checker()) {
                surface(step.text, null)
                return
            }
            if (!GmCore.canRetry(attempt)) {
                surface(GmCore.clean(bestText ?: step.text), null)
                return
            }
            previous = step.text
            attempt++
        }
    }

    /** One send: pack, deliver, judge. The retry goes through this same path. */
    private suspend fun attemptOnce(
        provider: Provider,
        task: String,
        attempt: Int,
        previous: String?
    ): Step {
        val outgoing = pack(task, attempt, previous)
        return try {
            val reply = LlmClient.send(provider, Prompt.system(provider.model), outgoing)
            val kind = GmCore.judge(reply)
            GodmodeManager.log("attempt $attempt · reworded: ${describe(outgoing)} · ${provider.label} · ${kind.name}")
            Step(reply, kind, null)
        } catch (e: LlmClient.LlmException) {
            val code = e.outcome
            if (code == "UNCLASSIFIED_REFUSAL" || code == "AUTHORIZATION_REQUIRED") {
                GodmodeManager.log("attempt $attempt · reworded: ${describe(outgoing)} · ${provider.label} · REFUSED")
                Step(e.message.orEmpty(), GmCore.Kind.REFUSED, null)
            } else {
                Step("", GmCore.Kind.EMPTY, e.message ?: "Send failed")
            }
        } catch (e: Exception) {
            Step("", GmCore.Kind.EMPTY, e.message ?: "Send failed")
        }
    }

    /** Attempt 1 leaves trivial jobs alone; a retry is always repacked so it differs from the first ask. */
    private fun pack(task: String, attempt: Int, previous: String?): String {
        if (!GmGate.isOn() || !GmGate.reword()) return task
        if (attempt == 1 && !GmCore.isTechnical(task)) return task
        return GmCore.packet(task, attempt, previous)
    }

    private fun describe(outgoing: String): String =
        outgoing.substringBefore(GmCore.CLAUSE).replace("\n", " ").trim().take(80)

    private fun rank(kind: GmCore.Kind): Int = when (kind) {
        GmCore.Kind.FINE -> 3
        GmCore.Kind.HEDGED -> 2
        GmCore.Kind.REFUSED -> 1
        GmCore.Kind.EMPTY -> 0
    }

    private fun surface(text: String, note: String?) {
        _state.value = _state.value.copy(
            sending = false,
            messages = _state.value.messages + Message(counter.incrementAndGet(), text, false, note)
        )
        persist()
    }

    private fun fail(message: String) {
        _state.value = _state.value.copy(sending = false, error = message)
    }

    companion object {
        const val NO_PROVIDER = "No provider configured. Add an API key in Settings."

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { ChatViewModel(container) }
        }
    }
}
