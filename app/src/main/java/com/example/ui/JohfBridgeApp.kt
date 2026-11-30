package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.AdbAndFirmwareScreen
import com.example.ui.screens.AiAndSupportScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.KeymapAndRecoilScreen
import com.example.ui.screens.PowerDiagnosticsScreen
import kotlinx.coroutines.launch

private enum class AppDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    DASHBOARD("dashboard", "Ana Panel", Icons.Default.Dashboard, "nav_dashboard"),
    KEYMAP("keymap", "Tus & Sekmeme", Icons.Default.Gamepad, "nav_keymap"),
    AI_SUPPORT("ai_support", "AI & Destek", Icons.Default.AutoAwesome, "nav_ai_support"),
    ADB_FIRMWARE("adb_firmware", "ADB & Yazilim", Icons.Default.Terminal, "nav_adb_firmware"),
    POWER("power", "Guc & Sarj", Icons.Default.Bolt, "nav_power")
}

@Composable
fun JohfBridgeApp(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppDestination.DASHBOARD.route

    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val activeMappings by viewModel.activeMappings.collectAsStateWithLifecycle()
    val activeRecoils by viewModel.activeRecoils.collectAsStateWithLifecycle()
    val firmwarePackages by viewModel.firmwarePackages.collectAsStateWithLifecycle()
    val diagnosticLogs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    val inputModeState by viewModel.inputModeState.collectAsStateWithLifecycle()
    val powerTelemetry by viewModel.powerTelemetry.collectAsStateWithLifecycle()
    val systemDiagnostics by viewModel.systemDiagnostics.collectAsStateWithLifecycle()
    val hardwareScan by viewModel.hardwareScan.collectAsStateWithLifecycle()
    val lastInspection by viewModel.lastInspection.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val aiChatState by viewModel.aiChatState.collectAsStateWithLifecycle()
    val aiTuningState by viewModel.aiTuningState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppDestination.entries.forEach { dest ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = AppDestination.DASHBOARD.route
                    ) {
                        composable(AppDestination.DASHBOARD.route) {
                            DashboardScreen(
                                inputModeState = inputModeState,
                                diagnostics = systemDiagnostics,
                                userPrefs = userPrefs,
                                onToggleF5Mode = { viewModel.toggleF5InputMode("Panel F5") },
                                onToggleFloatingBar = viewModel::setFloatingBarEnabled,
                                onToggleWatchdog = viewModel::setWatchdogEnabled,
                                onToggleMiPad144Hz = viewModel::setMiPad144HzSync,
                                onToggleNoRecoil = viewModel::setNoRecoilGlobal,
                                onRefreshDiagnostics = viewModel::refreshSystemDiagnostics,
                                onNavigateToKeymap = { navigateTo(AppDestination.KEYMAP.route) }
                            )
                        }

                        composable(AppDestination.KEYMAP.route) {
                            KeymapAndRecoilScreen(
                                profiles = profiles,
                                activeProfileId = userPrefs.activeProfileId,
                                mappings = activeMappings,
                                recoils = activeRecoils,
                                onSelectProfile = viewModel::selectProfile,
                                onCreateProfile = viewModel::createNewProfile,
                                onUpdateProfile = viewModel::updateProfileTuning,
                                onUpdateMapping = viewModel::updateKeyMapping,
                                onAddMapping = viewModel::addKeyMapping,
                                onDeleteMapping = viewModel::deleteKeyMapping,
                                onResetMappings = viewModel::resetActiveMappings,
                                onUpdateRecoil = viewModel::updateRecoilProfile,
                                onAddRecoil = viewModel::addRecoilProfile,
                                onDeleteRecoil = viewModel::deleteRecoilProfile
                            )
                        }

                        composable(AppDestination.AI_SUPPORT.route) {
                            AiAndSupportScreen(
                                diagnostics = systemDiagnostics,
                                logs = diagnosticLogs,
                                aiChatState = aiChatState,
                                aiTuningState = aiTuningState,
                                onAskAi = viewModel::askAiAssistant,
                                onGenerateAiTuning = viewModel::generateAiGameTuning,
                                onApplyAiTuning = viewModel::applyAiTuningToProfile,
                                onBuildBackupJson = viewModel::buildSupportExportJson,
                                onImportBackupUri = viewModel::importBackupUri,
                                onClearLogs = viewModel::clearDiagnosticLogs,
                                onNotify = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(AppDestination.ADB_FIRMWARE.route) {
                            AdbAndFirmwareScreen(
                                firmwarePackages = firmwarePackages,
                                lastInspection = lastInspection,
                                hardwareScan = hardwareScan,
                                onInspectLocalFile = viewModel::inspectLocalPackageUri,
                                onActivateFirmware = viewModel::activateStagedFirmware,
                                onRollbackV12 = viewModel::rollbackFirmwareToV12,
                                onRefreshHardwareScan = viewModel::refreshSystemDiagnostics,
                                onReadUsbDescriptor = viewModel::readUsbDescriptor,
                                onRecordLog = viewModel::recordLog,
                                onNotify = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(AppDestination.POWER.route) {
                            PowerDiagnosticsScreen(
                                telemetry = powerTelemetry,
                                onRecordPowerDiagnostic = viewModel::recordLog,
                                onNotify = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
