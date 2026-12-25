package com.example.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

data class PermissionStatus(
    val bluetoothGranted: Boolean,
    val notificationGranted: Boolean
)

object PermissionHelper {

    fun bluetoothPermissions(): List<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            listOf(Manifest.permission.BLUETOOTH)
        }
    }

    fun notificationPermissions(): List<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listOf(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            emptyList()
        }
    }

    fun allRequiredPermissions(): Array<String> {
        return (bluetoothPermissions() + notificationPermissions()).distinct().toTypedArray()
    }

    fun checkStatus(context: Context): PermissionStatus {
        val btGranted = bluetoothPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
        val notifPerms = notificationPermissions()
        val notifGranted = notifPerms.isEmpty() || notifPerms.all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
        return PermissionStatus(
            bluetoothGranted = btGranted,
            notificationGranted = notifGranted
        )
    }
}
