package com.dwellora.app

import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.dwellora.app.core.background.MaintenanceNotifications
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.dwellora.app.app.DwelloraApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var maintenanceTarget by mutableStateOf<MaintenanceTarget?>(null)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        acceptNotification(intent)
        setContent { DwelloraApp(maintenanceTarget=maintenanceTarget,onMaintenanceOpened={maintenanceTarget=null}) }
    }
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);acceptNotification(intent)}
    private fun acceptNotification(intent:Intent?) {
        if(intent?.action!=MaintenanceNotifications.ACTION_MAINTENANCE)return
        val project=intent.getStringExtra(MaintenanceNotifications.EXTRA_PROJECT)?.takeIf{Regex("[a-zA-Z0-9_-]{1,100}").matches(it)}
        maintenanceTarget=MaintenanceTarget(project,System.nanoTime())
    }
}
data class MaintenanceTarget(val projectId:String?,val request:Long)
