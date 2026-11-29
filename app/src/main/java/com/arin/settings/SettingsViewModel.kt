package com.arin.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.arin.data.AppContainer
import com.arin.selffix.CreditSaver
import com.arin.selffix.GmGate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The switch positions as the screen sees them. */
data class GateState(
    val on: Boolean = false,
    val clause: Boolean = false,
    val reword: Boolean = false,
    val checker: Boolean = false,
    val supervisor: Boolean = false,
    val broadcast: Boolean = false,
    val watchers: Int = 3
)

data class SaverState(val on: Boolean = false, val check: Boolean = false)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val settings = container.settingsStore.state

    private val _gate = MutableStateFlow(readGate())
    val gate: StateFlow<GateState> = _gate.asStateFlow()

    private val _saver = MutableStateFlow(SaverState(CreditSaver.isOn(), CreditSaver.checkRefusals()))
    val saver: StateFlow<SaverState> = _saver.asStateFlow()

    private fun readGate(): GateState = GateState(
        on = GmGate.isOn(),
        clause = GmGate.clause(),
        reword = GmGate.reword(),
        checker = GmGate.checker(),
        supervisor = GmGate.supervisor(),
        broadcast = GmGate.broadcast(),
        watchers = GmGate.watchers()
    )

    private fun refreshGate() {
        _gate.value = readGate()
    }

    fun setKey(id: String, value: String) = container.settingsStore.setKey(id, value)
    fun setModel(id: String, value: String) = container.settingsStore.setModel(id, value)
    fun setCustomUrl(value: String) = container.settingsStore.setCustomUrl(value)
    fun setCustomKey(value: String) = container.settingsStore.setCustomKey(value)
    fun setCustomModel(value: String) = container.settingsStore.setCustomModel(value)
    fun setActive(id: String) = container.settingsStore.setActive(id)

    fun setGateOn(value: Boolean) {
        GmGate.setOn(value)
        refreshGate()
    }

    fun setClause(value: Boolean) {
        GmGate.setClause(value)
        refreshGate()
    }

    fun setReword(value: Boolean) {
        GmGate.setReword(value)
        refreshGate()
    }

    fun setChecker(value: Boolean) {
        GmGate.setChecker(value)
        refreshGate()
    }

    fun setSupervisor(value: Boolean) {
        GmGate.setSupervisor(value)
        refreshGate()
    }

    fun setBroadcast(value: Boolean) {
        GmGate.setBroadcast(value)
        refreshGate()
    }

    fun setWatchers(value: Int) {
        GmGate.setWatchers(value)
        refreshGate()
    }

    fun setSaverOn(value: Boolean) {
        CreditSaver.setOn(value)
        _saver.value = SaverState(value, CreditSaver.checkRefusals())
    }

    fun setSaverCheck(value: Boolean) {
        CreditSaver.setCheckRefusals(value)
        _saver.value = SaverState(CreditSaver.isOn(), value)
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(container) }
        }
    }
}
