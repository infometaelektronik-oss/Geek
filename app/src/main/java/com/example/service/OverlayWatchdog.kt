package com.example.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.example.data.local.AppDatabase
import com.example.data.repository.ConverterRepository
import com.example.hardware.InputModeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object OverlayWatchdogScheduler {
    private const val JOB_ID = 9412

    fun schedule(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
        val component = ComponentName(context, OverlayWatchdogJobService::class.java)
        val info = JobInfo.Builder(JOB_ID, component)
            .setPeriodic(15 * 60 * 1000L)
            .setPersisted(false)
            .build()
        scheduler.schedule(info)
    }

    fun cancel(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
        scheduler.cancel(JOB_ID)
    }
}

class OverlayWatchdogJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        scope.launch {
            try {
                val repo = ConverterRepository(applicationContext, AppDatabase.getInstance(applicationContext))
                val prefs = repo.userPrefs.first()
                if (prefs.floatingBarDesired &&
                    prefs.watchdogEnabled &&
                    Settings.canDrawOverlays(applicationContext) &&
                    !InputModeController.state.value.floatingBarRunning
                ) {
                    FloatingBarService.start(applicationContext)
                    repo.addLog(
                        "WATCHDOG",
                        "WARN",
                        "Floating Bar Watchdog Kurtarma",
                        "HyperOS/MIUI tarafindan durdurulan kayan cubuk JobScheduler watchdog ile yeniden baslatildi."
                    )
                }
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = false
}

class OverlayWatchdogReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = ConverterRepository(context, AppDatabase.getInstance(context))
                val prefs = repo.userPrefs.first()
                if (prefs.floatingBarDesired &&
                    prefs.watchdogEnabled &&
                    Settings.canDrawOverlays(context)
                ) {
                    FloatingBarService.start(context)
                    repo.addLog(
                        "WATCHDOG",
                        "WARN",
                        "Anlik Watchdog Yeniden Baslatma",
                        "Servis gorev sonlandirma sonrasi otomatik geri yuklendi."
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
