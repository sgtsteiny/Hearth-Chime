package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WatchLater
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.BuildConfig
import com.example.R
import com.example.background.ChimeQuickSettingsTileService
import com.example.data.GitHubUpdateChecker
import com.example.data.GitHubUpdateState
import com.example.ui.screens.AppearanceScreen
import com.example.ui.screens.ChangelogScreen
import com.example.ui.screens.ChimeStudioScreen
import com.example.ui.screens.ClockScreen
import com.example.ui.screens.NightstandOverlay
import com.example.ui.screens.ScheduleScreen
import com.example.ui.theme.HearthTheme
import kotlinx.coroutines.launch

private const val ROUTE_CLOCK = "clock"
private const val ROUTE_CHIMES = "chimes"
private const val ROUTE_SCHEDULE = "schedule"
private const val ROUTE_APPEARANCE = "appearance"
private const val ROUTE_CHANGELOG = "changelog"

private data class DrawerDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val section: String
)

private val DRAWER_DESTINATIONS = listOf(
    DrawerDestination(
        route = ROUTE_CLOCK,
        labelRes = R.string.nav_clock,
        selectedIcon = Icons.Filled.WatchLater,
        unselectedIcon = Icons.Outlined.WatchLater,
        testTag = "drawer_nav_clock",
        section = "primary"
    ),
    DrawerDestination(
        route = ROUTE_CHIMES,
        labelRes = R.string.nav_chimes,
        selectedIcon = Icons.Filled.MusicNote,
        unselectedIcon = Icons.Outlined.MusicNote,
        testTag = "drawer_nav_chimes",
        section = "settings"
    ),
    DrawerDestination(
        route = ROUTE_SCHEDULE,
        labelRes = R.string.nav_schedule,
        selectedIcon = Icons.Filled.Schedule,
        unselectedIcon = Icons.Outlined.Schedule,
        testTag = "drawer_nav_schedule",
        section = "settings"
    ),
    DrawerDestination(
        route = ROUTE_APPEARANCE,
        labelRes = R.string.nav_appearance,
        selectedIcon = Icons.Filled.Palette,
        unselectedIcon = Icons.Outlined.Palette,
        testTag = "drawer_nav_appearance",
        section = "settings"
    ),
    DrawerDestination(
        route = ROUTE_CHANGELOG,
        labelRes = R.string.nav_changelog,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "drawer_nav_changelog",
        section = "about"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HearthChimeApp(
    viewModel: ClockViewModel,
    onRequestExactAlarms: () -> Unit,
    onRequestNotifications: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = HearthTheme.palette
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route ?: ROUTE_CLOCK
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val onNavigateToRoute: (String) -> Unit = { route ->
        coroutineScope.launch {
            if (drawerState.isOpen) drawerState.close()
        }
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val onAddQuickTile: () -> Unit = {
        val launched = ChimeQuickSettingsTileService.requestPinQuickTile(context) { message ->
            coroutineScope.launch {
                snackbarHostState.showSnackbar(message)
            }
        }
        if (!launched) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    "Open your Quick Settings drop-down, tap Edit, and drag Hearth Chime in."
                )
            }
        }
    }

    val onOpenGitHubUrl: (String) -> Unit = { rawUrl ->
        val safeUrl = GitHubUpdateChecker.sanitizeReleaseUrl(rawUrl)
        try {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
        } catch (_: Exception) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Open $safeUrl in your browser to view releases.")
            }
        }
    }

    // Close open modal drawer before popping navigation backstack
    BackHandler(enabled = drawerState.isOpen && !state.isNightstandMode) {
        coroutineScope.launch { drawerState.close() }
    }

    val activeTab = DRAWER_DESTINATIONS.firstOrNull { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    } ?: DRAWER_DESTINATIONS.first()

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val usePermanentDrawer = maxWidth >= 840.dp

            val drawerBody: @Composable () -> Unit = {
                DrawerMenuContent(
                    state = state,
                    activeRoute = activeTab.route,
                    onSelectRoute = onNavigateToRoute
                )
            }

            val mainScaffold: @Composable () -> Unit = {
                Scaffold(
                    containerColor = palette.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = palette.background,
                                titleContentColor = palette.accentBright,
                                navigationIconContentColor = palette.accentBright
                            ),
                            navigationIcon = {
                                if (!usePermanentDrawer) {
                                    IconButton(
                                        onClick = {
                                            coroutineScope.launch { drawerState.open() }
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("open_drawer_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Menu,
                                            contentDescription = stringResource(R.string.cd_open_drawer)
                                        )
                                    }
                                }
                            },
                            title = {
                                Text(
                                    text = if (activeTab.route == ROUTE_CLOCK) {
                                        stringResource(R.string.app_name)
                                    } else {
                                        stringResource(activeTab.labelRes)
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = palette.accentBright
                                )
                            },
                            actions = {
                                if (activeTab.route == ROUTE_CLOCK) {
                                    Surface(
                                        onClick = { onNavigateToRoute(ROUTE_CHIMES) },
                                        color = palette.surface.copy(alpha = 0.9f),
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(1.dp, palette.hairline),
                                        modifier = Modifier
                                            .padding(end = 12.dp)
                                            .testTag("topbar_melody_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.MusicNote,
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = state.settings.selectedMelody.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_CLOCK,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        composable(ROUTE_CLOCK) {
                            ClockScreen(
                                state = state,
                                onPreviewOrStop = viewModel::previewCurrentQuarterOrStop,
                                onOpenNightstand = { viewModel.setNightstandMode(true) },
                                onToggleMute = viewModel::toggleQuickMute,
                                onToggleTickTock = {
                                    viewModel.setTickTockEnabled(!state.settings.tickTockEnabled)
                                },
                                onRequestExactAlarms = onRequestExactAlarms,
                                onRequestNotifications = onRequestNotifications
                            )
                        }
                        composable(ROUTE_CHIMES) {
                            ChimeStudioScreen(
                                state = state,
                                onSelectMelody = { viewModel.selectMelody(it, audition = true) },
                                onSelectVoiceStyle = { viewModel.selectChimeVoiceStyle(it, audition = true) },
                                onStrikeRod = viewModel::strikeSingleRod,
                                onPreviewQuarter = { viewModel.previewQuarter(it, strikeCount = 4) },
                                onStopPreview = viewModel::stopPreview,
                                onPitchChange = viewModel::setPitchSemitones,
                                onPitchChangeFinished = viewModel::playTuningReference,
                                onTempoChange = viewModel::setChimeTempo,
                                onTempoChangeFinished = viewModel::previewTempoChange,
                                onVolumePreview = viewModel::previewLiveVolume,
                                onVolumeCommit = { viewModel.commitVolume(it, previewIfIdle = true) },
                                onChimeBoostChange = viewModel::setChimeBoostEnabled,
                                onSelectAcoustics = viewModel::setAcoustics,
                                onTickTockEnabledChange = viewModel::setTickTockEnabled,
                                onSelectTickTockStyle = viewModel::selectTickTockStyle,
                                onTickTockVolumeChange = viewModel::setTickTockVolume,
                                onTickTockInNightstandChange = viewModel::setTickTockInNightstand,
                                onQuarterChimesChange = viewModel::setPlayQuarterChimes,
                                onHalfHourChange = viewModel::setPlayHalfHourChime,
                                onHourMelodyChange = viewModel::setPlayHourMelody,
                                onHourStrikesChange = viewModel::setPlayHourStrikes
                            )
                        }
                        composable(ROUTE_SCHEDULE) {
                            ScheduleScreen(
                                state = state,
                                onChimesEnabledChange = viewModel::setChimesEnabled,
                                onSilentScheduleEnabledChange = viewModel::setSilentScheduleEnabled,
                                onSilentStartMinutesChange = viewModel::setSilentStartMinutes,
                                onSilentEndMinutesChange = viewModel::setSilentEndMinutes,
                                onToggleSilentDay = viewModel::toggleSilentDay,
                                onSelectNightstandStyle = viewModel::setNightstandStyle,
                                onSelectNightstandOrientation = viewModel::setNightstandOrientation,
                                onNightstandBrightnessChange = viewModel::setNightstandBrightness,
                                onNightstandShowSecondsChange = viewModel::setNightstandShowSeconds,
                                onOpenNightstand = { viewModel.setNightstandMode(true) },
                                onAddQuickTile = onAddQuickTile,
                                onRequestExactAlarms = onRequestExactAlarms,
                                onRequestNotifications = onRequestNotifications
                            )
                        }
                        composable(ROUTE_APPEARANCE) {
                            AppearanceScreen(
                                state = state,
                                onSelectTheme = viewModel::setAppTheme,
                                onSelectFontStyle = viewModel::setFontStyle
                            )
                        }
                        composable(ROUTE_CHANGELOG) {
                            ChangelogScreen(
                                updateState = state.githubUpdate,
                                lastCheckedMillis = state.lastUpdateCheckMillis,
                                onAutoCheckForUpdates = { viewModel.checkForGitHubUpdates(force = false) },
                                onCheckForUpdates = { viewModel.checkForGitHubUpdates(force = true) },
                                onOpenGitHubUrl = onOpenGitHubUrl
                            )
                        }
                    }
                }
            }

            if (usePermanentDrawer) {
                PermanentNavigationDrawer(
                    drawerContent = {
                        PermanentDrawerSheet(
                            drawerContainerColor = palette.surfaceDeep,
                            drawerContentColor = palette.textPrimary,
                            modifier = Modifier.width(292.dp)
                        ) {
                            drawerBody()
                        }
                    },
                    content = mainScaffold
                )
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = !state.isNightstandMode,
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerContainerColor = palette.surfaceDeep,
                            drawerContentColor = palette.textPrimary,
                            modifier = Modifier.width(300.dp)
                        ) {
                            drawerBody()
                        }
                    },
                    content = mainScaffold
                )
            }
        }

        // Full-Screen Ultra-Low Power Minimal AOD Nightstand Overlay
        AnimatedVisibility(
            visible = state.isNightstandMode,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            NightstandOverlay(
                state = state,
                onSelectStyle = viewModel::setNightstandStyle,
                onSelectOrientation = viewModel::setNightstandOrientation,
                onBrightnessChange = viewModel::setNightstandBrightness,
                onToggleMute = viewModel::toggleQuickMute,
                onToggleTickTock = viewModel::setNightstandTickTockActive,
                onToggleSeconds = {
                    viewModel.setNightstandShowSeconds(!state.settings.nightstandShowSeconds)
                },
                onExit = { viewModel.setNightstandMode(false) }
            )
        }
    }
}

@Composable
private fun DrawerMenuContent(
    state: ClockUiState,
    activeRoute: String,
    onSelectRoute: (String) -> Unit
) {
    val palette = HearthTheme.palette
    val settings = state.settings
    val itemColors = NavigationDrawerItemDefaults.colors(
        selectedContainerColor = palette.accent.copy(alpha = 0.22f),
        selectedIconColor = palette.accentBright,
        selectedTextColor = palette.accentBright,
        unselectedContainerColor = palette.surfaceDeep,
        unselectedIconColor = palette.textMuted,
        unselectedTextColor = palette.textPrimary
    )

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Brand Header inside Drawer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = palette.accentBright
            )
            Text(
                text = "${settings.selectedMelody.displayName} · ${settings.appTheme.displayName}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Primary Destination: Clock
        DRAWER_DESTINATIONS.filter { it.section == "primary" }.forEach { item ->
            val selected = activeRoute == item.route
            NavigationDrawerItem(
                selected = selected,
                onClick = { onSelectRoute(item.route) },
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = null
                    )
                },
                label = { Text(stringResource(item.labelRes)) },
                colors = itemColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag(item.testTag)
            )
        }

        HorizontalDivider(
            color = palette.hairline,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)
        )
        Text(
            text = "SETTINGS",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
        )

        DRAWER_DESTINATIONS.filter { it.section == "settings" }.forEach { item ->
            val selected = activeRoute == item.route
            NavigationDrawerItem(
                selected = selected,
                onClick = { onSelectRoute(item.route) },
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = null
                    )
                },
                label = { Text(stringResource(item.labelRes)) },
                colors = itemColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag(item.testTag)
            )
        }

        HorizontalDivider(
            color = palette.hairline,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)
        )
        Text(
            text = "UPDATES",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
        )

        DRAWER_DESTINATIONS.filter { it.section == "about" }.forEach { item ->
            val selected = activeRoute == item.route
            NavigationDrawerItem(
                selected = selected,
                onClick = { onSelectRoute(item.route) },
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = null
                    )
                },
                label = { Text(stringResource(item.labelRes)) },
                badge = {
                    val availableUpdate = state.githubUpdate as? GitHubUpdateState.UpdateAvailable
                    Surface(
                        color = if (availableUpdate != null) palette.accent else palette.accent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (availableUpdate != null) {
                                "New v${availableUpdate.latestVersion}"
                            } else {
                                "v${BuildConfig.VERSION_NAME}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (availableUpdate != null) palette.onAccent else palette.accentBright,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                },
                colors = itemColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag(item.testTag)
            )
        }

        Spacer(modifier = Modifier.weight(1f, fill = false))
        Spacer(modifier = Modifier.height(16.dp))
    }
}
