package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.components.FiestaBackgroundLayer
import com.example.ui.screens.DriveScreen
import com.example.ui.screens.DtcScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveDataScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.FiestaObdTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val viewModel: MainViewModel = viewModel()
            val appearance by viewModel.appearance.collectAsStateWithLifecycle()
            var isFullscreenCockpit by rememberSaveable { mutableStateOf(false) }
            val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()

            LaunchedEffect(appearance.keepScreenOn) {
                if (appearance.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LaunchedEffect(isFullscreenCockpit, selectedTab) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                val hideBars = isFullscreenCockpit && selectedTab == AppTab.DRIVE
                if (hideBars) {
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }

            FiestaObdTheme {
                FiestaObdApp(
                    viewModel = viewModel,
                    isFullscreen = isFullscreenCockpit,
                    onToggleFullscreen = { isFullscreenCockpit = !isFullscreenCockpit },
                    onExitFullscreen = { isFullscreenCockpit = false }
                )
            }
        }
    }
}

private data class NavTabItem(
    val tab: AppTab,
    val labelRes: Int,
    val contentDescRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navItems = listOf(
    NavTabItem(
        tab = AppTab.DRIVE,
        labelRes = R.string.nav_drive,
        contentDescRes = R.string.cd_tab_drive,
        selectedIcon = Icons.Filled.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_tab_drive"
    ),
    NavTabItem(
        tab = AppTab.LIVE,
        labelRes = R.string.nav_live,
        contentDescRes = R.string.cd_tab_live,
        selectedIcon = Icons.Filled.Sensors,
        unselectedIcon = Icons.Outlined.Sensors,
        testTag = "nav_tab_live"
    ),
    NavTabItem(
        tab = AppTab.DTC,
        labelRes = R.string.nav_dtc,
        contentDescRes = R.string.cd_tab_dtc,
        selectedIcon = Icons.Filled.ReportProblem,
        unselectedIcon = Icons.Outlined.ReportProblem,
        testTag = "nav_tab_dtc"
    ),
    NavTabItem(
        tab = AppTab.HISTORY,
        labelRes = R.string.nav_history,
        contentDescRes = R.string.cd_tab_history,
        selectedIcon = Icons.Filled.LocalGasStation,
        unselectedIcon = Icons.Outlined.LocalGasStation,
        testTag = "nav_tab_history"
    ),
    NavTabItem(
        tab = AppTab.SETTINGS,
        labelRes = R.string.nav_settings,
        contentDescRes = R.string.cd_tab_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FiestaObdApp(
    viewModel: MainViewModel,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit
) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val backgroundBitmap by viewModel.backgroundBitmap.collectAsStateWithLifecycle()
    val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
    val photoError by viewModel.photoError.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val savedConnection by viewModel.savedConnection.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
    val bluetoothEnabled by viewModel.isBluetoothEnabled.collectAsStateWithLifecycle()
    val realTrips by viewModel.realTripMeters.collectAsStateWithLifecycle()
    val simTrips by viewModel.simTripMeters.collectAsStateWithLifecycle()
    val realDays by viewModel.realDailySummaries.collectAsStateWithLifecycle()
    val simDays by viewModel.simDailySummaries.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val exportMessage by viewModel.exportMessage.collectAsStateWithLifecycle()
    val realDtcs by viewModel.realDtcs.collectAsStateWithLifecycle()
    val simDtcs by viewModel.simDtcs.collectAsStateWithLifecycle()
    val dtcBusy by viewModel.dtcBusy.collectAsStateWithLifecycle()
    val dtcMessage by viewModel.dtcMessage.collectAsStateWithLifecycle()
    val simIgnitionOnly by viewModel.simIgnitionOnly.collectAsStateWithLifecycle()
    val dashboardConfig by viewModel.dashboardConfig.collectAsStateWithLifecycle()
    val activeAlerts by viewModel.activeAlerts.collectAsStateWithLifecycle()
    val metricHistory by viewModel.metricHistory.collectAsStateWithLifecycle()
    val fuelSettings by viewModel.fuelSettings.collectAsStateWithLifecycle()
    val realFillUps by viewModel.realFillUps.collectAsStateWithLifecycle()
    val simFillUps by viewModel.simFillUps.collectAsStateWithLifecycle()
    val errorLogCount by viewModel.errorLogCount.collectAsStateWithLifecycle()
    val maskVinInLog by viewModel.maskVinInLog.collectAsStateWithLifecycle()
    val customPidConfig by viewModel.customPidConfig.collectAsStateWithLifecycle()
    val experimentalReadouts by viewModel.experimentalReadouts.collectAsStateWithLifecycle()
    val quickProbeResult by viewModel.quickProbeResult.collectAsStateWithLifecycle()
    val experimentalBusy by viewModel.experimentalBusy.collectAsStateWithLifecycle()
    val experimentalMessage by viewModel.experimentalMessage.collectAsStateWithLifecycle()

    BackHandler(enabled = selectedTab != AppTab.DRIVE || isFullscreen) {
        if (isFullscreen && selectedTab == AppTab.DRIVE) {
            onExitFullscreen()
        } else {
            viewModel.selectTab(AppTab.DRIVE)
        }
    }

    val isDriveTab = selectedTab == AppTab.DRIVE
    val hideBottomBar = isDriveTab && isFullscreen

    val topTitleRes = when (selectedTab) {
        AppTab.DRIVE -> R.string.app_name
        AppTab.LIVE -> R.string.live_title
        AppTab.DTC -> R.string.dtc_title
        AppTab.HISTORY -> R.string.history_title
        AppTab.SETTINGS -> R.string.settings_title
    }

    FiestaBackgroundLayer(
        settings = appearance,
        backgroundBitmap = backgroundBitmap
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                if (!isDriveTab) {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(topTitleRes),
                                style = MaterialTheme.typography.headlineSmall
                            )
                        },
                        actions = {
                            Surface(
                                modifier = Modifier.padding(end = 12.dp),
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(
                                    alpha = (appearance.barOpacity + 0.1f).coerceIn(0.35f, 1f)
                                )
                            ) {
                                Text(
                                    text = stringResource(R.string.status_stage1_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                                alpha = appearance.barOpacity
                            ),
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            },
            bottomBar = {
                if (!hideBottomBar) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                            alpha = appearance.barOpacity
                        ),
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navItems.forEach { item ->
                            val isSelected = selectedTab == item.tab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.contentDescRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (isDriveTab) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    DriveScreen(
                        settings = appearance,
                        dashboardConfig = dashboardConfig,
                        connectionState = connectionState,
                        telemetry = telemetry,
                        activeAlerts = activeAlerts,
                        metricHistory = metricHistory,
                        isFullscreen = isFullscreen,
                        onToggleFullscreen = onToggleFullscreen,
                        onOpenAppearance = {
                            onExitFullscreen()
                            viewModel.selectTab(AppTab.SETTINGS)
                        },
                        onSelectPage = viewModel::selectDashboardPage,
                        onSaveSlot = viewModel::saveDashboardSlot,
                        onMoveSlot = viewModel::moveDashboardSlot,
                        onResetPage = viewModel::resetDashboardPage
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 840.dp)
                    ) {
                        when (selectedTab) {
                            AppTab.LIVE -> LiveDataScreen(
                                settings = appearance,
                                connectionState = connectionState,
                                telemetry = telemetry,
                                customPidConfig = customPidConfig,
                                experimentalReadouts = experimentalReadouts,
                                quickProbeResult = quickProbeResult,
                                experimentalBusy = experimentalBusy,
                                experimentalMessage = experimentalMessage,
                                onToggleExperimental = viewModel::setExperimentalModeEnabled,
                                onSaveCustomPid = viewModel::saveCustomPid,
                                onDeleteCustomPid = viewModel::deleteCustomPid,
                                onToggleCustomPid = viewModel::toggleCustomPid,
                                onLoadStandardExamples = viewModel::loadStandardExperimentalExamples,
                                onProbeAllCustomPids = viewModel::probeAllCustomPids,
                                onProbeSingleCustomPid = viewModel::probeSingleCustomPid,
                                onQuickProbe = viewModel::quickProbeCommand,
                                onDismissExperimentalMessage = viewModel::clearExperimentalMessage
                            )
                            AppTab.DTC -> DtcScreen(
                                settings = appearance,
                                connectionState = connectionState,
                                telemetry = telemetry,
                                realDtcs = realDtcs,
                                simDtcs = simDtcs,
                                isBusy = dtcBusy,
                                statusMessage = dtcMessage,
                                simIgnitionOnly = simIgnitionOnly,
                                onScanDtcs = viewModel::scanDtcs,
                                onClearDtcs = viewModel::clearDtcsSafely,
                                onSetSimIgnitionOnly = viewModel::setSimulatorIgnitionOnly,
                                onDismissMessage = viewModel::clearDtcMessage
                            )
                            AppTab.HISTORY -> HistoryScreen(
                                settings = appearance,
                                connectionState = connectionState,
                                telemetry = telemetry,
                                realTrips = realTrips,
                                simTrips = simTrips,
                                realDailySummaries = realDays,
                                simDailySummaries = simDays,
                                fuelSettings = fuelSettings,
                                realFillUps = realFillUps,
                                simFillUps = simFillUps,
                                storageStats = storageStats,
                                exportMessage = exportMessage,
                                errorLogCount = errorLogCount,
                                maskVinInLog = maskVinInLog,
                                onCreateTripMeter = viewModel::createTripMeter,
                                onStopTripMeter = viewModel::stopTripMeter,
                                onActivateTripMeter = viewModel::activateTripMeter,
                                onResetTripMeter = viewModel::resetTripMeter,
                                onDeleteTripMeter = viewModel::deleteTripMeter,
                                onAddFillUp = viewModel::addFuelFillUp,
                                onDeleteFillUp = viewModel::deleteFuelFillUp,
                                onTankCapacityChange = viewModel::setTankCapacity,
                                onCalibrationFactorChange = viewModel::setCalibrationFactor,
                                onFuelPriceChange = viewModel::setFuelPrice,
                                onExportZip = viewModel::exportZipToUri,
                                onExportJson = viewModel::exportJsonToUri,
                                onShareZip = viewModel::buildShareZipIntent,
                                onMaskVinChange = viewModel::setMaskVinInLog,
                                onRestoreJson = viewModel::restoreBackupFromUri,
                                onExportErrorLog = viewModel::exportErrorLogToUri,
                                onCleanupSamples = viewModel::cleanupOldSamples,
                                onClearErrorLogs = viewModel::clearErrorLogs,
                                onClearExportMessage = viewModel::clearExportMessage
                            )
                            AppTab.SETTINGS -> SettingsScreen(
                                settings = appearance,
                                permissionStatus = permissionStatus,
                                photoError = photoError,
                                connectionState = connectionState,
                                savedConnection = savedConnection,
                                telemetry = telemetry,
                                pairedDevices = pairedDevices,
                                bluetoothEnabled = bluetoothEnabled,
                                onRefreshDevices = viewModel::refreshBluetoothDevices,
                                onConnectDevice = viewModel::connectToBluetoothDevice,
                                onStartSimulator = viewModel::startSimulator,
                                onDisconnectObd = viewModel::disconnectObd,
                                onAutoConnectChange = viewModel::setAutoConnect,
                                onCardOpacityChange = viewModel::setCardOpacity,
                                onBarOpacityChange = viewModel::setBarOpacity,
                                onBackgroundDimChange = viewModel::setBackgroundDim,
                                onNightModeChange = viewModel::setNightMode,
                                onKeepScreenOnChange = viewModel::setKeepScreenOn,
                                onPhotoSelected = viewModel::saveBackgroundPhoto,
                                onClearPhoto = viewModel::clearBackgroundPhoto,
                                onResetAppearance = viewModel::resetAppearance,
                                onPermissionsUpdated = viewModel::refreshPermissions,
                                alerts = dashboardConfig.alerts,
                                onUpdateAlerts = viewModel::updateAlertSettings
                            )
                            AppTab.DRIVE -> Unit
                        }
                    }
                }
            }
        }
    }
}
