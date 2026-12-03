package com.trilink.app

import android.app.Application
import com.trilink.app.core.CoreLoader

class TriLinkApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        CoreLoader.load()
        container = AppContainer(this)
        container.initialize()
    }
}
