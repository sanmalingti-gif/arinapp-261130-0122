package com.arin.selffix

import android.content.Context
import android.content.SharedPreferences

/**
 * The neighbour of GmGate, using the same stored-settings pattern.
 */
object CreditSaver {

    private const val PREFS = "credit_saver"
    private const val KEY_ON = "cs_on"
    private const val KEY_CHECK = "cs_check"

    private var prefs: SharedPreferences? = null
    private val memory = HashMap<String, Any>()

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        }
    }

    private fun read(key: String, fallback: Boolean): Boolean {
        val store = prefs
        if (store != null) {
            return runCatching { store.getBoolean(key, fallback) }.getOrDefault(fallback)
        }
        return memory[key] as? Boolean ?: fallback
    }

    private fun write(key: String, value: Boolean) {
        memory[key] = value
        prefs?.let { store -> runCatching { store.edit().putBoolean(key, value).apply() } }
    }

    fun isOn(): Boolean = read(KEY_ON, false)
    fun setOn(value: Boolean) = write(KEY_ON, value)

    fun checkRefusals(): Boolean = isOn() && read(KEY_CHECK, true)
    fun setCheckRefusals(value: Boolean) = write(KEY_CHECK, value)
}
