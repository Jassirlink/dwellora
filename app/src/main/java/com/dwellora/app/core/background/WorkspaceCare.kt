package com.dwellora.app.core.background

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.dwellora.app.MainActivity
import com.dwellora.app.R
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.core.media.AssetGarbageCollector
import com.dwellora.app.core.preferences.UserPreferencesRepository
import com.dwellora.app.feature.build.data.WorkspaceCodec
import com.dwellora.app.feature.build.domain.*
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Deferrable local work. Android controls delivery time; no exact-alarm or network access. */
object WorkspaceCareScheduler {
    fun schedule(context:Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("workspace-daily-care",ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<WorkspaceCareWorker>(24,TimeUnit.HOURS).build())
        checkSoon(context)
    }
    fun checkSoon(context:Context) {
        WorkManager.getInstance(context).enqueueUniqueWork("workspace-care-now",ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<WorkspaceCareWorker>().build())
    }
}

@EntryPoint @InstallIn(SingletonComponent::class)
interface WorkspaceCareEntryPoint {
    fun collector():AssetGarbageCollector
    fun notifications():MaintenanceNotifications
}

class WorkspaceCareWorker(context:Context,parameters:WorkerParameters):CoroutineWorker(context,parameters) {
    override suspend fun doWork():Result {
        val entry=EntryPointAccessors.fromApplication(applicationContext,WorkspaceCareEntryPoint::class.java)
        var failed=false
        try{entry.collector().collect()}catch(cancelled:CancellationException){throw cancelled}catch(_:Exception){failed=true}
        try{entry.notifications().check()}catch(cancelled:CancellationException){throw cancelled}catch(_:Exception){failed=true}
        return if(!failed)Result.success()else if(runAttemptCount<3)Result.retry()else Result.failure()
    }
}

@Singleton
class MaintenanceNotifications @Inject constructor(@ApplicationContext private val context:Context,
    private val database:DwelloraDatabase,private val preferences:UserPreferencesRepository) {
    fun cancel(){NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)}
    suspend fun check() {
        if(!preferences.preferences.first().maintenanceNotifications){cancel();return}
        if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return
        val manager=NotificationManagerCompat.from(context)
        if(!manager.areNotificationsEnabled())return
        if(Build.VERSION.SDK_INT>=26) {
            val system=context.getSystemService(NotificationManager::class.java)
            system.createNotificationChannel(NotificationChannel(CHANNEL,"Home maintenance",NotificationManager.IMPORTANCE_DEFAULT).apply{
                description="Daily reminders for due home maintenance. Delivery may be delayed by Android."
                lockscreenVisibility=NotificationCompat.VISIBILITY_PRIVATE
            })
            if(system.getNotificationChannel(CHANNEL)?.importance==NotificationManager.IMPORTANCE_NONE)return
        }
        val records=database.workspaceDao().maintenanceItems().map{MaintenanceDueRecord(it.projectId,WorkspaceCodec.decode<MaintenanceItem>(it.payload))}
        val today=LocalDate.now().toEpochDay()
        val hasDue=records.any{it.item.completedEpochDay==null && it.item.dueEpochDay<=today}
        if(!hasDue){cancel();return}
        val digest=MaintenanceReminderPolicy.digest(records,today,preferences.notifiedDay.first())?:return
        val intent=Intent(context,MainActivity::class.java).apply{
            action=ACTION_MAINTENANCE
            putExtra(EXTRA_PROJECT,digest.projectId)
            flags=Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending=PendingIntent.getActivity(context,NOTIFICATION_ID,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification=NotificationCompat.Builder(context,CHANNEL)
            .setSmallIcon(R.drawable.ic_maintenance_notification)
            .setContentTitle("Your home needs a little care")
            .setContentText("${digest.count} maintenance ${if(digest.count==1)"item is" else "items are"} due. Open Dwellora to review.")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setContentIntent(pending).setAutoCancel(true)
            .setOnlyAlertOnce(true).build()
        try {manager.notify(NOTIFICATION_ID,notification);preferences.markRemindersNotified(today)}
        catch(_:SecurityException){ /* Permission can be revoked between the check and notify. */ }
    }
    companion object {
        private const val CHANNEL="home-maintenance"
        private const val NOTIFICATION_ID=3401
        const val ACTION_MAINTENANCE="com.dwellora.app.OPEN_MAINTENANCE"
        const val EXTRA_PROJECT="maintenance_project_id"
    }
}
