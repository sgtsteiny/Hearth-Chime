package com.example

import android.Manifest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.background.ChimeAlarmScheduler
import com.example.ui.ClockViewModel
import com.example.ui.HearthChimeApp
import com.example.ui.theme.HearthChimeTheme

class MainActivity : ComponentActivity() {

    private val clockViewModel: ClockViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val state by clockViewModel.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            // Sync edge-to-edge status & navigation bar icon contrast when switching Light/Dark theme or Nightstand
            val useLightSystemBars = state.settings.appTheme.isLight && !state.isNightstandMode
            LaunchedEffect(useLightSystemBars) {
                val style = if (useLightSystemBars) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> clockViewModel.onForegroundChanged(true)
                        Lifecycle.Event.ON_PAUSE -> clockViewModel.onForegroundChanged(false)
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
                onResult = { clockViewModel.refreshPermissions() }
            )

            HearthChimeTheme(
                appTheme = state.settings.appTheme,
                fontStyle = state.settings.fontStyle
            ) {
                HearthChimeApp(
                    viewModel = clockViewModel,
                    onRequestExactAlarms = {
                        try {
                            startActivity(ChimeAlarmScheduler.buildExactAlarmSettingsIntent(this))
                        } catch (_: Exception) {
                        }
                    },
                    onRequestNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }
        }
    }
}
