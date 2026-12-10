package com.example.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

data class AppPermissionStatus(
    val cameraGranted: Boolean = false,
    val callPhoneGranted: Boolean = false,
    val readPhoneStateGranted: Boolean = false,
    val receiveSmsGranted: Boolean = false,
    val readSmsGranted: Boolean = false,
    val notificationsGranted: Boolean = true
) {
    val allCorePaymentPermissionsGranted: Boolean
        get() = cameraGranted && callPhoneGranted && readPhoneStateGranted && receiveSmsGranted
}

object PermissionHelper {
    fun requiredSetupPermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_SMS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return list.toTypedArray()
    }

    fun checkStatus(context: Context): AppPermissionStatus {
        return AppPermissionStatus(
            cameraGranted = has(context, Manifest.permission.CAMERA),
            callPhoneGranted = has(context, Manifest.permission.CALL_PHONE),
            readPhoneStateGranted = has(context, Manifest.permission.READ_PHONE_STATE),
            receiveSmsGranted = has(context, Manifest.permission.RECEIVE_SMS),
            readSmsGranted = has(context, Manifest.permission.READ_SMS),
            notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                has(context, Manifest.permission.POST_NOTIFICATIONS)
            } else {
                true
            }
        )
    }

    fun has(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
}
