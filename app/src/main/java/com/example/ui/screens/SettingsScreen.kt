package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.obd.ConnectionState
import com.example.obd.LiveTelemetry
import com.example.obd.PairedDeviceInfo
import com.example.obd.SavedConnectionSettings
import com.example.settings.AlertSettings
import com.example.settings.AppearanceSettings
import com.example.settings.PermissionHelper
import com.example.settings.PermissionStatus
import com.example.ui.components.TranslucentCard
import com.example.ui.theme.FiestaDanger
import com.example.ui.theme.FiestaHealthy
import com.example.ui.theme.FiestaWarning
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppearanceSettings,
    permissionStatus: PermissionStatus,
    photoError: Boolean,
    connectionState: ConnectionState,
    savedConnection: SavedConnectionSettings,
    telemetry: LiveTelemetry,
    pairedDevices: List<PairedDeviceInfo>,
    bluetoothEnabled: Boolean,
    onRefreshDevices: () -> Unit,
    onConnectDevice: (PairedDeviceInfo) -> Unit,
    onStartSimulator: () -> Unit,
    onDisconnectObd: () -> Unit,
    onAutoConnectChange: (Boolean) -> Unit,
    onCardOpacityChange: (Float) -> Unit,
    onBarOpacityChange: (Float) -> Unit,
    onBackgroundDimChange: (Float) -> Unit,
    onNightModeChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onPhotoSelected: (android.net.Uri) -> Unit,
    onClearPhoto: () -> Unit,
    onResetAppearance: () -> Unit,
    onPermissionsUpdated: () -> Unit,
    alerts: AlertSettings,
    onUpdateAlerts: (AlertSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    // Zero-permission Android Photo Picker (no READ_MEDIA_IMAGES / READ_EXTERNAL_STORAGE required)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> uri?.let(onPhotoSelected) }
    )

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { onPermissionsUpdated() }
    )

    val hasPhoto = settings.backgroundPhotoPath != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ConnectionCard(
            connectionState = connectionState,
            savedConnection = savedConnection,
            telemetry = telemetry,
            pairedDevices = pairedDevices,
            bluetoothGranted = permissionStatus.bluetoothGranted,
            bluetoothEnabled = bluetoothEnabled,
            cardOpacity = settings.cardOpacity,
            onRefreshDevices = onRefreshDevices,
            onConnectDevice = onConnectDevice,
            onStartSimulator = onStartSimulator,
            onDisconnect = onDisconnectObd,
            onAutoConnectChange = onAutoConnectChange
        )

        // Appearance, background photo, and transparency controls
        TranslucentCard(
            opacity = settings.cardOpacity,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.settings_section_appearance),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasPhoto) {
                    stringResource(R.string.settings_photo_active)
                } else {
                    stringResource(R.string.settings_photo_none)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (photoError) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.settings_photo_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = FiestaDanger
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_background_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasPhoto) {
                            stringResource(R.string.settings_change_photo)
                        } else {
                            stringResource(R.string.settings_pick_photo)
                        }
                    )
                }

                if (hasPhoto) {
                    OutlinedButton(
                        onClick = onClearPhoto,
                        modifier = Modifier.testTag("clear_background_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.settings_clear_photo),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Spacer(modifier = Modifier.height(12.dp))

            LabeledSlider(
                label = stringResource(R.string.settings_card_opacity),
                value = settings.cardOpacity,
                valueRange = 0f..1f,
                displayPercent = (settings.cardOpacity * 100f).roundToInt(),
                onValueChange = onCardOpacityChange,
                testTag = "card_opacity_slider"
            )

            Spacer(modifier = Modifier.height(8.dp))
            LabeledSlider(
                label = stringResource(R.string.settings_bar_opacity),
                value = settings.barOpacity,
                valueRange = 0f..1f,
                displayPercent = (settings.barOpacity * 100f).roundToInt(),
                onValueChange = onBarOpacityChange,
                testTag = "bar_opacity_slider"
            )

            Spacer(modifier = Modifier.height(8.dp))
            LabeledSlider(
                label = stringResource(R.string.settings_bg_dim),
                value = settings.backgroundDim,
                valueRange = 0f..0.85f,
                displayPercent = ((settings.backgroundDim / 0.85f) * 100f).roundToInt(),
                onValueChange = onBackgroundDimChange,
                testTag = "background_dim_slider"
            )

            Spacer(modifier = Modifier.height(8.dp))
            LabeledSwitch(
                label = stringResource(R.string.settings_night_mode),
                checked = settings.nightMode,
                onCheckedChange = onNightModeChange,
                testTag = "night_mode_switch"
            )
            LabeledSwitch(
                label = stringResource(R.string.settings_keep_screen_on),
                checked = settings.keepScreenOn,
                onCheckedChange = onKeepScreenOnChange,
                testTag = "keep_screen_on_switch"
            )

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onResetAppearance,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_appearance_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.settings_reset_appearance))
            }
        }

        AlertSettingsCard(
            alerts = alerts,
            cardOpacity = settings.cardOpacity,
            onUpdateAlerts = onUpdateAlerts
        )

        // Permissions section
        TranslucentCard(
            opacity = settings.cardOpacity,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.settings_section_permissions),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            PermissionRow(
                label = stringResource(R.string.settings_perm_bluetooth),
                granted = permissionStatus.bluetoothGranted
            )
            Spacer(modifier = Modifier.height(6.dp))
            PermissionRow(
                label = stringResource(R.string.settings_perm_notifications),
                granted = permissionStatus.notificationGranted
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.settings_perm_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.settings_miui_battery_tip),
                style = MaterialTheme.typography.bodySmall,
                color = FiestaWarning
            )
            if (!permissionStatus.bluetoothGranted || !permissionStatus.notificationGranted) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        val perms = PermissionHelper.allRequiredPermissions()
                        if (perms.isNotEmpty()) {
                            permissionsLauncher.launch(perms)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("request_permissions_button")
                ) {
                    Text(text = stringResource(R.string.settings_perm_request))
                }
            }
        }

        // Offline & stage summary card
        TranslucentCard(
            opacity = settings.cardOpacity,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.settings_section_about),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.settings_about_vehicle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_about_stage),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.settings_about_privacy),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayPercent: Int,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "%$displayPercent",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun LabeledSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = if (granted) {
                stringResource(R.string.settings_perm_granted)
            } else {
                stringResource(R.string.settings_perm_denied)
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (granted) FiestaHealthy else FiestaWarning
        )
    }
}
