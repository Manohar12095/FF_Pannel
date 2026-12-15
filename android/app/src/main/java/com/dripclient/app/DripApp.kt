package com.dripclient.app

import android.app.Application

class DripApp : Application() {

    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.startBackgroundWork()
    }
}
