package com.trilink.app

import android.app.Application
import com.trilink.app.core.CoreLoader

class TriLinkApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CoreLoader.load()
    }
}
