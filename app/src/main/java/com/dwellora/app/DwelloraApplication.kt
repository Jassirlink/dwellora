package com.dwellora.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class DwelloraApplication : Application() {
    override fun onCreate(){
        super.onCreate()
        com.dwellora.app.core.background.WorkspaceCareScheduler.schedule(this)
    }
}
