package com.example.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.ClockPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = ClockPreferencesRepository(appContext)
                val settings = repo.getCurrentSettings()
                ChimeAlarmScheduler.syncSchedule(appContext, settings)
                ChimeQuickSettingsTileService.requestTileUpdate(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
