package com.example.background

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
import com.example.MainActivity
import com.example.R
import com.example.audio.CallStateMonitor
import com.example.audio.ChimeAudioEngine
import com.example.data.ClockPreferencesRepository
import com.example.model.ChimeQuarter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Short-lived mediaPlayback foreground service that plays a scheduled grandfather clock chime
 * even when the screen is off, then immediately stops itself once the final bell fades out.
 */
class ChimePlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var playJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            ChimeAudioEngine.stopChime()
            stopSelf()
            return START_NOT_STICKY
        }

        val quarterName = intent?.getStringExtra(EXTRA_QUARTER) ?: ChimeQuarter.ON_THE_HOUR.name
        val quarter = ChimeQuarter.entries.firstOrNull { it.name == quarterName } ?: ChimeQuarter.ON_THE_HOUR
        val hour12 = intent?.getIntExtra(EXTRA_HOUR_12, 12) ?: 12

        ensureNotificationChannel()
        val notification = buildNotification(
            subtitle = if (quarter == ChimeQuarter.ON_THE_HOUR) {
                "$hour12 o'clock chime ringing..."
            } else {
                "${quarter.displayLabel} chime ringing..."
            }
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        playJob?.cancel()
        playJob = serviceScope.launch {
            try {
                val repo = ClockPreferencesRepository(applicationContext)
                val settings = repo.getCurrentSettings()
                if (!settings.quickMuted &&
                    settings.chimesEnabled &&
                    !CallStateMonitor.isCallActive(applicationContext)
                ) {
                    ChimeAudioEngine.playChimeBlocking(
                        context = applicationContext,
                        settings = settings,
                        quarter = quarter,
                        hour12 = hour12
                    )
                }
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        playJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.chime_notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.chime_notification_channel_desc)
                    setSound(null, null)
                    enableVibration(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(subtitle: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ChimePlaybackService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_chime_on)
            .setContentTitle(getString(R.string.chime_notification_title))
            .setContentText(subtitle)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.chime_notification_stop), stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "hearth_chime_playback"
        private const val NOTIFICATION_ID = 4101
        private const val ACTION_STOP = "com.example.action.STOP_CHIME"
        private const val EXTRA_QUARTER = "extra_quarter"
        private const val EXTRA_HOUR_12 = "extra_hour_12"

        fun buildPlayIntent(context: Context, quarter: ChimeQuarter, hour12: Int): Intent =
            Intent(context, ChimePlaybackService::class.java).apply {
                putExtra(EXTRA_QUARTER, quarter.name)
                putExtra(EXTRA_HOUR_12, hour12)
            }
    }
}
