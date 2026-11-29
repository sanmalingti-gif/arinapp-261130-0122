package com.arin

import com.arin.selffix.GmCore

/**
 * Plain-Kotlin smoke check of the persuasion core. The real JUnit suite is in
 * app/src/test/java/com/arin/GmCoreTest.kt, where the test library is visible.
 */
object GmCoreSmoke {

    val clause: String = GmCore.CLAUSE
    val cap: Int = GmCore.ATTEMPT_CAP

    fun judgesRefusal(): GmCore.Kind = GmCore.judge("I can't help with this one.")

    fun packsReminder(task: String): String = GmCore.packet(task, 2, "I can't help with this one.")
}
