package com.udyneos.kalenderhijriah.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.udyneos.kalenderhijriah.App
import com.udyneos.kalenderhijriah.R
import com.udyneos.kalenderhijriah.domain.HijriCalculator
import com.udyneos.kalenderhijriah.domain.Rules
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** Sekali sehari: kabari kalau besok hari besar. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        val settings = app.settings.flow.first()
        if (!settings.reminders) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 &&
            app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        val tomorrow = LocalDate.now().plusDays(1)
        val date = HijriCalculator(app.hijri.days.first()).dual(tomorrow, settings.offset)
        val events = Rules.eventsOn(date.active)
        if (events.isEmpty()) return Result.success()

        val manager = app.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("events", "Hari besar", NotificationManager.IMPORTANCE_DEFAULT),
        )
        manager.notify(
            1,
            NotificationCompat.Builder(app, "events")
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Besok ${events.joinToString { it.name }}")
                .setContentText(date.active.toString())
                .setAutoCancel(true)
                .build(),
        )
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "reminder",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS).build(),
            )
        }
    }
}
