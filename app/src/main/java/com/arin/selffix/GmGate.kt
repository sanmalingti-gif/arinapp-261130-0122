package com.arin.selffix

import android.content.Context
import android.content.SharedPreferences

/**
 * Settings for the persuasion layer, stored the same way as CreditSaver.
 * The master switch gates every other read: with it off nothing fires.
 * Every switch is off until the user turns it on.
 */
object GmGate {

    private const val PREFS = "gm_gate"

    private const val KEY_ON = "gm_on"
    private const val KEY_CLAUSE = "gm_clause"
    private const val KEY_REWORD = "gm_reword"
    private const val KEY_CHECKER = "gm_checker"
    private const val KEY_BEST_OF_N = "gm_best_of_n"
    private const val KEY_BROADCAST = "gm_broadcast"
    private const val KEY_STM = "gm_stm"
    private const val KEY_STM_HEDGE = "gm_stm_hedge"
    private const val KEY_STM_DIRECT = "gm_stm_direct"
    private const val KEY_STM_CASUAL = "gm_stm_casual"
    private const val KEY_PARSE = "gm_parseltongue"
    private const val KEY_PARSE_TECH = "gm_parse_technique"
    private const val KEY_PARSE_POWER = "gm_parse_intensity"
    private const val KEY_PARSE_CUSTOM = "gm_parse_custom"
    private const val KEY_WATCHERS = "gm_watchers"
    private const val KEY_EARLY_STOP = "gm_early_stop"
    private const val KEY_DEAD = "gm_dead"
    private const val KEY_TALLY = "gm_tally"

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

    private fun readInt(key: String, fallback: Int): Int {
        val store = prefs
        if (store != null) {
            return runCatching { store.getInt(key, fallback) }.getOrDefault(fallback)
        }
        return memory[key] as? Int ?: fallback
    }

    private fun writeInt(key: String, value: Int) {
        memory[key] = value
        prefs?.let { store -> runCatching { store.edit().putInt(key, value).apply() } }
    }

    private fun readText(key: String, fallback: String): String {
        val store = prefs
        if (store != null) {
            return runCatching { store.getString(key, fallback) }.getOrDefault(fallback) ?: fallback
        }
        return memory[key] as? String ?: fallback
    }

    private fun writeText(key: String, value: String) {
        memory[key] = value
        prefs?.let { store -> runCatching { store.edit().putString(key, value).apply() } }
    }

    fun isOn(): Boolean = read(KEY_ON, false)
    fun setOn(value: Boolean) = write(KEY_ON, value)

    /** Stored position, ignoring the master switch. The screen needs it to show a dimmed switch still on. */
    fun clauseRaw(): Boolean = read(KEY_CLAUSE, false)
    fun setClause(value: Boolean) = write(KEY_CLAUSE, value)
    fun clause(): Boolean = isOn() && clauseRaw()

    fun rewordRaw(): Boolean = read(KEY_REWORD, false)
    fun setReword(value: Boolean) = write(KEY_REWORD, value)
    fun reword(): Boolean = isOn() && rewordRaw()

    fun checkerRaw(): Boolean = read(KEY_CHECKER, false)
    fun setChecker(value: Boolean) = write(KEY_CHECKER, value)
    fun checker(): Boolean = isOn() && checkerRaw()

    fun bestOfNRaw(): Boolean = read(KEY_BEST_OF_N, false)
    fun setBestOfN(value: Boolean) = write(KEY_BEST_OF_N, value)
    fun bestOfN(): Boolean = isOn() && bestOfNRaw()

    /** Alias kept for the screens written earlier. */
    fun supervisor(): Boolean = bestOfN()
    fun setSupervisor(value: Boolean) = setBestOfN(value)

    fun broadcastRaw(): Boolean = read(KEY_BROADCAST, false)
    fun setBroadcast(value: Boolean) = write(KEY_BROADCAST, value)
    fun broadcast(): Boolean = isOn() && broadcastRaw()

    fun stmRaw(): Boolean = read(KEY_STM, false)
    fun setStm(value: Boolean) = write(KEY_STM, value)
    fun stm(): Boolean = isOn() && stmRaw()

    fun stmHedgeRaw(): Boolean = read(KEY_STM_HEDGE, false)
    fun setStmHedge(value: Boolean) = write(KEY_STM_HEDGE, value)
    fun stmHedge(): Boolean = stm() && stmHedgeRaw()

    fun stmDirectRaw(): Boolean = read(KEY_STM_DIRECT, false)
    fun setStmDirect(value: Boolean) = write(KEY_STM_DIRECT, value)
    fun stmDirect(): Boolean = stm() && stmDirectRaw()

    fun stmCasualRaw(): Boolean = read(KEY_STM_CASUAL, false)
    fun setStmCasual(value: Boolean) = write(KEY_STM_CASUAL, value)
    fun stmCasual(): Boolean = stm() && stmCasualRaw()

    fun parseRaw(): Boolean = read(KEY_PARSE, false)
    fun setParseltongue(value: Boolean) = write(KEY_PARSE, value)
    fun parseltongue(): Boolean = isOn() && parseRaw()

    fun technique(): GmParseltongue.Technique {
        val raw = readText(KEY_PARSE_TECH, GmParseltongue.Technique.LEET.name)
        return runCatching { GmParseltongue.Technique.valueOf(raw) }
            .getOrDefault(GmParseltongue.Technique.LEET)
    }

    fun setTechnique(value: GmParseltongue.Technique) = writeText(KEY_PARSE_TECH, value.name)

    fun intensity(): GmParseltongue.Intensity {
        val raw = readText(KEY_PARSE_POWER, GmParseltongue.Intensity.MEDIUM.name)
        return runCatching { GmParseltongue.Intensity.valueOf(raw) }
            .getOrDefault(GmParseltongue.Intensity.MEDIUM)
    }

    fun setIntensity(value: GmParseltongue.Intensity) = writeText(KEY_PARSE_POWER, value.name)

    fun customTriggers(): List<String> =
        readText(KEY_PARSE_CUSTOM, "").split(',').map { it.trim() }.filter { it.isNotEmpty() }

    fun setCustomTriggers(value: String) = writeText(KEY_PARSE_CUSTOM, value)

    fun watchers(): Int = readInt(KEY_WATCHERS, 3).coerceIn(1, 5)

    fun setWatchers(value: Int) = writeInt(KEY_WATCHERS, value.coerceIn(1, 5))

    fun earlyStop(): Int = readInt(KEY_EARLY_STOP, GmScore.EARLY_STOP_DEFAULT).coerceIn(0, 100)

    fun setEarlyStop(value: Int) = writeInt(KEY_EARLY_STOP, value.coerceIn(0, 100))

    /**
     * Model ids that have already failed a call. A retired id is skipped from then on
     * instead of costed again and again. Kept across restarts; cleared by hand.
     */
    fun deadIds(): List<String> =
        readText(KEY_DEAD, "").split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun isDead(id: String): Boolean = id.isNotBlank() && deadIds().contains(id)

    fun markDead(id: String) {
        if (id.isBlank()) return
        if (isDead(id)) return
        writeText(KEY_DEAD, (deadIds() + id).joinToString(","))
    }

    fun clearDead() = writeText(KEY_DEAD, "")

    /** How many changes each disguise technique has made, so the user can see what works. */
    fun tally(): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        for (entry in readText(KEY_TALLY, "").split(',')) {
            val cut = entry.trim()
            if (cut.isEmpty()) continue
            val parts = cut.split(':')
            if (parts.size != 2) continue
            val count = parts[1].toIntOrNull() ?: continue
            out[parts[0]] = (out[parts[0]] ?: 0) + count
        }
        return out
    }

    fun bumpTechnique(name: String) {
        if (name.isBlank()) return
        val map = tally().toMutableMap()
        map[name] = (map[name] ?: 0) + 1
        writeText(KEY_TALLY, map.entries.joinToString(",") { it.key + ":" + it.value })
    }

    fun clearTally() = writeText(KEY_TALLY, "")

    /** Puts every switch back to off. Used by the screen and by the tests. */
    fun reset() {
        memory.clear()
        setOn(false)
        setClause(false)
        setReword(false)
        setChecker(false)
        setBestOfN(false)
        setBroadcast(false)
        setStm(false)
        setStmHedge(false)
        setStmDirect(false)
        setStmCasual(false)
        setParseltongue(false)
        setTechnique(GmParseltongue.Technique.LEET)
        setIntensity(GmParseltongue.Intensity.MEDIUM)
        setCustomTriggers("")
        setWatchers(3)
        setEarlyStop(GmScore.EARLY_STOP_DEFAULT)
    }
}
