package com.example.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.audio.CallStateMonitor
import com.example.data.ClockPreferencesRepository
import com.example.model.ChimeQuarter
import com.example.model.ScheduleMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Calendar

class ChimeAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val repo = ClockPreferencesRepository(appContext)
                val settings = repo.getCurrentSettings()
                val now = Calendar.getInstance()

                // Snap slightly early/late alarm wake-ups (within 90s) to the nearest quarter-hour
                val snapped = snapToNearestQuarterIfClose(now)
                val quarter = ChimeQuarter.fromMinute(snapped.get(Calendar.MINUTE))

                if (quarter != null &&
                    ScheduleMath.shouldChimeAt(settings, snapped) &&
                    !CallStateMonitor.isCallActive(appContext)
                ) {
                    val epochMinute = snapped.timeInMillis / 60_000L
                    if (repo.claimQuarterEpochMinute(epochMinute)) {
                        val hour24 = snapped.get(Calendar.HOUR_OF_DAY)
                        val hour12 = when {
                            hour24 == 0 -> 12
                            hour24 > 12 -> hour24 - 12
                            else -> hour24
                        }
                        val serviceIntent = ChimePlaybackService.buildPlayIntent(
                            context = appContext,
                            quarter = quarter,
                            hour12 = hour12
                        )
                        try {
                            ContextCompat.startForegroundService(appContext, serviceIntent)
                        } catch (_: Exception) {
                            // If background start is blocked on restricted OEM states, skip cleanly
                        }
                    }
                }

                // Always schedule the next quarter-hour chime
                ChimeAlarmScheduler.syncSchedule(appContext, settings)
                ChimeQuickSettingsTileService.requestTileUpdate(appContext)
            } finally {
                pendingResult.finish()
                scope.cancel()
            }
        }
    }

    private fun snapToNearestQuarterIfClose(now: Calendar): Calendar {
        val copy = (now.clone() as Calendar).apply {
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val minute = copy.get(Calendar.MINUTE)
        val remainder = minute % 15
        when {
            remainder == 14 -> copy.add(Calendar.MINUTE, 1)
            remainder == 1 -> copy.add(Calendar.MINUTE, -1)
        }
        return copy
    }
}
