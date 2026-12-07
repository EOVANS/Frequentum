package com.trilink.app

import android.app.Application
import com.trilink.app.core.CoreLoader
import com.trilink.app.platform.applyDeviceLauncherIcon

class TriLinkApplication : Application() {
    internal val radioTaskModels = RadioTaskModels()

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        applyDeviceLauncherIcon()
        CoreLoader.load()
        container = AppContainer(this)
        container.initialize()
    }
}
