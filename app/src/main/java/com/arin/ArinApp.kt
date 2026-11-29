package com.arin

import android.app.Application
import android.content.Context
import com.arin.data.AppContainer

/**
 * Holds the one container for the whole app, created once at launch.
 */
class ArinApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Shorthand used by the screens to reach the container. */
fun Context.container(): AppContainer = (applicationContext as ArinApp).container
