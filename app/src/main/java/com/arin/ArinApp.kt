package com.arin

import android.app.Application
import android.content.Context
import android.util.Log
import com.arin.data.AppContainer
import com.arin.selftest.SelfTest

/**
 * Holds the one container for the whole app, created once at launch, then runs the
 * built-in checks off the main thread. The checks put every switch back as they found it.
 */
class ArinApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Thread {
            val outcomes = runCatching { SelfTest.run() }.getOrDefault(emptyList())
            val failed = outcomes.count { !it.passed }
            Log.i(TAG, outcomes.size.toString() + " check(s), " + failed + " failed")
            for (outcome in outcomes) {
                if (!outcome.passed) Log.w(TAG, outcome.name + ": " + outcome.detail)
            }
        }.start()
    }

    private companion object {
        const val TAG = "SelfTest"
    }
}

/** Shorthand used by the screens to reach the container. */
fun Context.container(): AppContainer = (applicationContext as ArinApp).container
