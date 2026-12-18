package com.vendsar.venos

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

internal class NavigationRecoveryJob : JobService() {
    private var waitingForRecovery: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        if (!NavigationService.canScheduleRecovery(this)) {
            getSystemService(JobScheduler::class.java).cancel(params.jobId)
            return false
        }
        val recovery = NavigationService.recoverIfNeeded(this, "Pemeriksaan latar")
        if (recovery == null) {
            Log.i(Tag, "Pemeriksaan latar: layanan terhubung")
            return false
        }
        waitingForRecovery = CoroutineScope(Dispatchers.Main).launch {
            recovery.join()
            waitingForRecovery = null
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        waitingForRecovery?.cancel()
        waitingForRecovery = null
        return NavigationService.canScheduleRecovery(this) && NavigationService.connected == null
    }

    companion object {
        private const val Id = 33
        private const val DisconnectionId = 34
        private const val Tag = "VenOSNavRecovery"
        private val interval = TimeUnit.MINUTES.toMillis(15)

        fun updateSchedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            val scheduled = scheduler.getPendingJob(Id)
            if (!NavigationService.canScheduleRecovery(context)) {
                if (scheduled != null) scheduler.cancel(Id)
                scheduler.cancel(DisconnectionId)
                return
            }
            if (scheduled == null) {
                // The system can launch this after the VenOS process has exited.
                val request = JobInfo.Builder(Id, ComponentName(context, NavigationRecoveryJob::class.java))
                    .setPeriodic(interval)
                    .build()
                if (scheduler.schedule(request) != JobScheduler.RESULT_SUCCESS) {
                    Log.w(Tag, "Pemeriksaan latar gagal dijadwalkan")
                }
            }
        }

        fun scheduleAfterDisconnection(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            val service = ComponentName(context, NavigationRecoveryJob::class.java)
            if (Build.VERSION.SDK_INT >= 31) {
                val request = JobInfo.Builder(DisconnectionId, service).setExpedited(true).build()
                if (scheduler.schedule(request) == JobScheduler.RESULT_SUCCESS) return
            }
            val request = JobInfo.Builder(DisconnectionId, service).build()
            if (scheduler.schedule(request) != JobScheduler.RESULT_SUCCESS) {
                Log.w(Tag, "Pemulihan setelah koneksi putus gagal dijadwalkan")
            }
        }
    }
}
