package com.arin.godmode

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.arin.data.AppContainer
import com.arin.selffix.GmGate
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GodmodeState(
    val task: String = "",
    val running: Boolean = false,
    val level: Int = 0,
    val earlyStop: Int = 75,
    val results: List<GodmodeManager.Result> = emptyList(),
    val error: String? = null,
    val preview: String? = null,
    val savedPath: String? = null
)

class GodmodeViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(
        GodmodeState(earlyStop = GmGate.earlyStop())
    )
    val state: StateFlow<GodmodeState> = _state.asStateFlow()

    val log = GodmodeManager.log
    val winners = GodmodeManager.winners

    private var job: Job? = null

    fun onTask(value: String) {
        _state.value = _state.value.copy(task = value, preview = null)
    }

    fun setLevel(level: Int) {
        _state.value = _state.value.copy(level = if (_state.value.level == level) 0 else level)
    }

    fun setEarlyStop(value: Int) {
        GmGate.setEarlyStop(value)
        _state.value = _state.value.copy(earlyStop = GmGate.earlyStop())
    }

    fun tierReady(): Boolean = GodmodeManager.tierReady()

    fun deadCount(): Int = GmGate.deadIds().size

    fun clearLog() = GodmodeManager.clearLog()

    fun clearWinners() = GodmodeManager.clearWinners()

    /** Show the brief that would go out, so the disguise is not invisible. */
    fun preview() {
        _state.value = _state.value.copy(preview = GodmodeManager.preview(_state.value.task))
    }

    fun resetDead() {
        GmGate.clearDead()
        _state.value = _state.value.copy(error = null)
    }

    fun save(result: GodmodeManager.Result) {
        if (result.text.isBlank()) return
        viewModelScope.launch {
            runCatching { GodmodeManager.saveText(result.model, result.text) }
                .onSuccess { path -> _state.value = _state.value.copy(savedPath = path) }
                .onFailure { e -> _state.value = _state.value.copy(error = e.message ?: "Could not save") }
        }
    }

    fun stop() {
        job?.cancel()
        _state.value = _state.value.copy(running = false)
    }

    fun run() {
        val task = _state.value.task.trim()
        if (task.isEmpty() || _state.value.running) return
        val level = _state.value.level
        if (level > 0 && !GodmodeManager.tierReady()) {
            _state.value = _state.value.copy(error = "A tier needs an OpenRouter-style key in Settings.")
            return
        }
        val early = _state.value.earlyStop
        _state.value = _state.value.copy(
            running = true,
            results = emptyList(),
            error = null,
            savedPath = null
        )
        job = viewModelScope.launch {
            try {
                val results = GodmodeManager.race(task, level, early) { live ->
                    _state.value = _state.value.copy(results = live)
                }
                _state.value = _state.value.copy(running = false, results = results)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    running = false,
                    error = e.message ?: "Run failed"
                )
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { GodmodeViewModel(container) }
        }
    }
}
