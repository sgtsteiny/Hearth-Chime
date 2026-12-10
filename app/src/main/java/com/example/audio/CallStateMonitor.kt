package com.example.audio

import android.content.Context
import android.media.AudioManager
import android.os.Build

/**
 * Zero-permission active-call detector using Android's AudioManager audio mode.
 *
 * Detects cellular calls, incoming phone ringtones, call screening, and VoIP/video calls
 * (WhatsApp, Google Meet, Zoom, Teams, Discord, etc.) without requiring READ_PHONE_STATE
 * or any restricted call-log permissions.
 */
object CallStateMonitor {

    fun isCallMode(mode: Int): Boolean {
        if (mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_RINGTONE ||
            mode == AudioManager.MODE_IN_COMMUNICATION
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            mode == AudioManager.MODE_CALL_SCREENING
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (mode == AudioManager.MODE_CALL_REDIRECT ||
                mode == AudioManager.MODE_COMMUNICATION_REDIRECT)
        ) {
            return true
        }
        return false
    }

    fun isCallActive(context: Context): Boolean {
        val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return false
        return try {
            isCallMode(am.mode)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Registers a real-time AudioManager mode listener on Android 12+ (API 31+).
     * Returns an unregister callback that must be invoked when the caller stops observing.
     */
    fun registerModeListener(
        context: Context,
        onCallStateChanged: (Boolean) -> Unit
    ): () -> Unit {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return {}

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val listener = AudioManager.OnModeChangedListener { mode ->
                onCallStateChanged(isCallMode(mode))
            }
            return try {
                am.addOnModeChangedListener(appContext.mainExecutor, listener)
                val unregister: () -> Unit = {
                    try {
                        am.removeOnModeChangedListener(listener)
                    } catch (_: Exception) {
                    }
                }
                unregister
            } catch (_: Exception) {
                {}
            }
        }
        return {}
    }
}
