package com.arin.data

import android.content.Context
import android.content.SharedPreferences
import com.arin.llm.Providers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Everything the user typed in Settings. The Custom API address, key and model are kept verbatim. */
data class AppSettings(
    val keys: Map<String, String> = emptyMap(),
    val models: Map<String, String> = emptyMap(),
    val customUrl: String = "",
    val customKey: String = "",
    val customModel: String = "",
    val activeProvider: String = "openai"
)

/**
 * Small stored-settings wrapper over the same preferences file the manager reads,
 * so a key typed here is the key the manager uses.
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    private fun load(): AppSettings {
        val keys = LinkedHashMap<String, String>()
        val models = LinkedHashMap<String, String>()
        for (id in Providers.REMOTE_IDS + Providers.CUSTOM_ID) {
            keys[id] = prefs.getString("api_key_$id", "").orEmpty()
            models[id] = prefs.getString("model_$id", "").orEmpty()
        }
        val active = prefs.getString("active_provider", "openai").orEmpty()
        return AppSettings(
            keys = keys,
            models = models,
            customUrl = prefs.getString("custom_api_url", "").orEmpty(),
            customKey = prefs.getString("custom_api_key", "").orEmpty(),
            customModel = prefs.getString("custom_api_model", "").orEmpty(),
            activeProvider = active.ifBlank { "openai" }
        )
    }

    private fun reload() {
        _state.value = load()
    }

    fun setKey(id: String, value: String) {
        prefs.edit().putString("api_key_$id", value).apply()
        reload()
    }

    fun setModel(id: String, value: String) {
        prefs.edit().putString("model_$id", value).apply()
        reload()
    }

    fun setCustomUrl(value: String) {
        prefs.edit().putString("custom_api_url", value).apply()
        reload()
    }

    fun setCustomKey(value: String) {
        prefs.edit().putString("custom_api_key", value).apply()
        reload()
    }

    fun setCustomModel(value: String) {
        prefs.edit().putString("custom_api_model", value).apply()
        reload()
    }

    fun setActive(id: String) {
        prefs.edit().putString("active_provider", id).apply()
        reload()
    }

    companion object {
        private const val FILE = "arin_settings"
    }
}
