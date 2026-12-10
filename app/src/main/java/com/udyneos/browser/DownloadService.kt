package com.udyneos.browser

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper

/** Keeps the process alive and shows progress while any download is active. */
class DownloadService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW))
        startForeground(NOTIF_ID, build("Starting download", 0, true), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (!running) {
            running = true
            handler.post(tick)
        }
        return START_NOT_STICKY
    }

    private val tick = object : Runnable {
        override fun run() {
            val active = try {
                Engine.core.downloadList().filter { it.status == "running" || it.status == "queued" }
            } catch (_: Exception) {
                emptyList()
            }
            if (active.isEmpty()) {
                running = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return
            }
            val total = active.sumOf { it.totalBytes.toLong() }
            val done = active.sumOf { it.downloadedBytes.toLong() }
            val speed = active.sumOf { it.speedBps.toLong() }
            val pct = if (total > 0) (done * 100 / total).toInt() else 0
            val text = "${active.size} active · ${Downloads.formatBytes(speed)}/s"
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, build(text, pct, total <= 0))
            handler.postDelayed(this, 1000)
        }
    }

    private fun build(text: String, pct: Int, indeterminate: Boolean): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).putExtra("screen", "downloads"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Udyneos downloads")
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(open)
            .setProgress(100, pct, indeterminate)
            .build()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "downloads"
        private const val NOTIF_ID = 7

        fun ensureRunning(ctx: Context) {
            try {
                ctx.startForegroundService(Intent(ctx, DownloadService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
