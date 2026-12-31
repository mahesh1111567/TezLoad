package com.tezload.app.downloader

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.tezload.app.MainActivity
import com.tezload.app.R
import com.tezload.app.TezLoadApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DownloadForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val engine by lazy { (application as TezLoadApp).downloadEngine }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForegroundCompat(buildNotification(emptyList()))

        scope.launch {
            engine.tasks.collectLatest { tasks ->
                val active = tasks.filter {
                    it.status == DownloadStatus.DOWNLOADING ||
                        it.status == DownloadStatus.CONNECTING ||
                        it.status == DownloadStatus.MERGING ||
                        it.status == DownloadStatus.QUEUED
                }
                if (active.isEmpty()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    val nm = getSystemService(NotificationManager::class.java)
                    nm.notify(NOTIF_ID, buildNotification(active))
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE_ALL) {
            engine.pauseAll()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(active: List<DownloadTask>): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DownloadForegroundService::class.java).apply { action = ACTION_PAUSE_ALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val totalSpeed = active.sumOf { it.speedBytesPerSec }
        val primary = active.firstOrNull { it.status == DownloadStatus.DOWNLOADING } ?: active.firstOrNull()

        val title = when {
            active.isEmpty() -> "TezLoad Downloader Taiyar Hai"
            active.size == 1 -> primary?.fileName ?: "Download chal raha hai"
            else -> "${active.size} files download ho rahi hain"
        }

        val text = if (primary != null) {
            val pct = (primary.progress * 100).toInt()
            "${Formatters.formatSpeed(totalSpeed)} • $pct% • ${Formatters.formatBytes(primary.downloadedBytes)}"
        } else {
            "Queue process ho rahi hai..."
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(active.isNotEmpty())
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, "Sab Roko (Pause)", pauseIntent)

        if (primary != null && primary.totalBytes > 0L) {
            builder.setProgress(100, (primary.progress * 100).toInt(), false)
        } else if (active.isNotEmpty()) {
            builder.setProgress(100, 0, true)
        }

        return builder.build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_downloads),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "tezload_downloads"
        private const val NOTIF_ID = 4201
        private const val ACTION_PAUSE_ALL = "com.tezload.app.ACTION_PAUSE_ALL"

        fun startOrUpdate(context: Context) {
            val intent = Intent(context, DownloadForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
