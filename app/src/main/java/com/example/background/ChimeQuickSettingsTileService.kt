package com.example.background

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.ChimeAudioEngine
import com.example.data.ClockPreferencesRepository
import com.example.model.ScheduleMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Native Android Quick Settings Drop-Down Tile allowing users to mute or activate
 * Hearth Chime sounds in a single tap right from the device notification shade.
 */
class ChimeQuickSettingsTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        val appContext = applicationContext
        tileScope.launch {
            val repo = ClockPreferencesRepository(appContext)
            val updated = repo.updateSettings { current ->
                when {
                    !current.chimesEnabled -> current.copy(chimesEnabled = true, quickMuted = false)
                    current.quickMuted -> current.copy(quickMuted = false)
                    else -> current.copy(quickMuted = true)
                }
            }
            if (updated.quickMuted || !updated.chimesEnabled) {
                ChimeAudioEngine.stopChime()
            }
            ChimeAlarmScheduler.syncSchedule(appContext, updated)
            applyTileUi(updated)
        }
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    private fun refreshTileState() {
        val appContext = applicationContext
        tileScope.launch {
            val repo = ClockPreferencesRepository(appContext)
            val settings = repo.getCurrentSettings()
            applyTileUi(settings)
        }
    }

    private fun applyTileUi(settings: com.example.model.ClockSettings) {
        val tile = qsTile ?: return
        val isQuietNow = ScheduleMath.isQuietAt(settings, Calendar.getInstance())
        val isSoundActive = settings.chimesEnabled && !settings.quickMuted

        tile.label = getString(R.string.quick_tile_label)
        tile.icon = Icon.createWithResource(
            this,
            if (isSoundActive) R.drawable.ic_tile_chime_on else R.drawable.ic_tile_chime_off
        )
        tile.state = if (isSoundActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !settings.chimesEnabled -> "Chimes Off"
                settings.quickMuted -> "Muted"
                isQuietNow -> "Quiet Hours"
                else -> "Active · ${settings.selectedMelody.displayName}"
            }
        }
        tile.updateTile()
    }

    companion object {
        fun requestTileUpdate(context: Context) {
            try {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, ChimeQuickSettingsTileService::class.java)
                )
            } catch (_: Exception) {
            }
        }

        /**
         * On Android 13+ (API 33+), opens the native system dialog to pin the Quick Settings Tile
         * directly into the device drop-down shade. Returns true if the native request was launched.
         */
        fun requestPinQuickTile(
            context: Context,
            onResult: (String) -> Unit
        ): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                return false
            }
            val statusBarManager = context.getSystemService(StatusBarManager::class.java) ?: return false
            val componentName = ComponentName(context, ChimeQuickSettingsTileService::class.java)
            statusBarManager.requestAddTileService(
                componentName,
                context.getString(R.string.quick_tile_label),
                Icon.createWithResource(context, R.drawable.ic_tile_chime_on),
                ContextCompat.getMainExecutor(context)
            ) { resultCode ->
                val message = when (resultCode) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                        "Added Hearth Chime to your Quick Settings drop-down."
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                        "Hearth Chime is already in your Quick Settings drop-down."
                    else ->
                        "You can add Hearth Chime anytime by editing Quick Settings."
                }
                onResult(message)
            }
            return true
        }
    }
}
