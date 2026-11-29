package com.arin

import com.arin.llm.Prompt

/**
 * Plain-Kotlin smoke check of the instruction builder. The real JUnit suite is in
 * app/src/test/java/com/arin/PromptTest.kt.
 */
object PromptSmoke {

    fun base(): String = Prompt.BASE

    fun styles(): String = Prompt.STYLE
}
