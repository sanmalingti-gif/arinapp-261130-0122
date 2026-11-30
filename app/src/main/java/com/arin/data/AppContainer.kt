package com.arin.data

import android.content.Context
import com.arin.godmode.GodmodeManager
import com.arin.selffix.GmGate

/**
 * Everything that lives as long as the app does. Passed by hand, no injection framework.
 */
class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    val settingsStore: SettingsStore = SettingsStore(appContext)
    val chatStore: ChatStore = ChatStore(appContext)

    init {
        GmGate.init(appContext)
        GodmodeManager.init(appContext)
    }
}
