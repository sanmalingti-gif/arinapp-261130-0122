package com.arin.godmode

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.arin.data.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GodmodeState(
    val task: String = "",
    val running: Boolean = false,
    val result: String? = null,
    val answeredBy: String? = null,
    val kind: String? = null,
    val error: String? = null
)

class GodmodeViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(GodmodeState())
    val state: StateFlow<GodmodeState> = _state.asStateFlow()

    val log = GodmodeManager.log

    fun onTask(value: String) {
        _state.value = _state.value.copy(task = value)
    }

    fun clearLog() = GodmodeManager.clearLog()

    fun run() {
        val task = _state.value.task.trim()
        if (task.isEmpty() || _state.value.running) return
        _state.value = _state.value.copy(running = true, result = null, error = null, kind = null)
        viewModelScope.launch {
            try {
                val outcome = GodmodeManager.run(task)
                _state.value = _state.value.copy(
                    running = false,
                    result = outcome.text,
                    answeredBy = outcome.model,
                    kind = outcome.kind.name
                )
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
