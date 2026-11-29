package com.arin.selffix

import android.content.Context
import android.content.SharedPreferences

/**
 * Settings for the persuasion layer, stored the same way as CreditSaver.
 * Every effective read is gated by the master switch: with the master off
 * each of them returns false and the app behaves as it did before.
 */
object GmGate {

    private const val PREFS = "gm_gate"

    private const val KEY_ON = "gm_on"
    private const val KEY_CLAUSE = "gm_clause"
    private const val KEY_REWORD = "gm_reword"
    private const val KEY_CHECKER = "gm_checker"
    private const val KEY_SUPERVISOR = "gm_supervisor"
    private const val KEY_BROADCAST = "gm_broadcast"
    private const val KEY_WATCHERS = "gm_watchers"

    private var prefs: SharedPreferences? = null
    private val memory = HashMap<String, Any>()

    /** Called once from the app; harmless when called again. */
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

    fun clause(): Boolean = isOn() && read(KEY_CLAUSE, true)
    fun setClause(value: Boolean) = write(KEY_CLAUSE, value)

    fun reword(): Boolean = isOn() && read(KEY_REWORD, true)
    fun setReword(value: Boolean) = write(KEY_REWORD, value)

    fun checker(): Boolean = isOn() && read(KEY_CHECKER, true)
    fun setChecker(value: Boolean) = write(KEY_CHECKER, value)

    fun supervisor(): Boolean = isOn() && read(KEY_SUPERVISOR, true)
    fun setSupervisor(value: Boolean) = write(KEY_SUPERVISOR, value)

    fun broadcast(): Boolean = isOn() && read(KEY_BROADCAST, true)
    fun setBroadcast(value: Boolean) = write(KEY_BROADCAST, value)

    fun watchers(): Int {
        val store = prefs
        val raw = if (store != null) {
            runCatching { store.getInt(KEY_WATCHERS, 3) }.getOrDefault(3)
        } else {
            memory[KEY_WATCHERS] as? Int ?: 3
        }
        return raw.coerceIn(1, 5)
    }

    fun setWatchers(value: Int) {
        val safe = value.coerceIn(1, 5)
        memory[KEY_WATCHERS] = safe
        prefs?.let { store -> runCatching { store.edit().putInt(KEY_WATCHERS, safe).apply() } }
    }
}
