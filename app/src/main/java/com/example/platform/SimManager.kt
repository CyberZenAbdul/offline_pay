package com.example.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class SimSlotInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val carrierName: String,
    val displayName: String,
    val phoneNumberHint: String?
) {
    val label: String
        get() = "SIM ${slotIndex + 1} • $carrierName"
}

enum class LiveCallState {
    IDLE,
    DIALING_OR_RINGING,
    ACTIVE_CALL,
    ENDED
}

sealed class UssdDispatchResult {
    data class ResponseReceived(val message: String) : UssdDispatchResult()
    data class OpenedSystemDialer(val message: String) : UssdDispatchResult()
    data class Error(val reason: String, val failureCode: Int? = null) : UssdDispatchResult()
}

object SimManager {

    @SuppressLint("MissingPermission")
    fun getActiveSims(context: Context): List<SimSlotInfo> {
        if (!PermissionHelper.has(context, Manifest.permission.READ_PHONE_STATE)) {
            return emptyList()
        }
        return try {
            val subscriptionManager =
                context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
                    ?: return emptyList()
            val list: List<SubscriptionInfo> = subscriptionManager.activeSubscriptionInfoList.orEmpty()
            list.sortedBy { it.simSlotIndex }.map { info ->
                val carrier = info.carrierName?.toString()?.takeIf { it.isNotBlank() }
                    ?: info.displayName?.toString()?.takeIf { it.isNotBlank() }
                    ?: "SIM ${info.simSlotIndex + 1}"
                val number = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    subscriptionManager.getPhoneNumber(info.subscriptionId).takeIf { it.isNotBlank() }
                } else {
                    @Suppress("DEPRECATION")
                    info.number?.takeIf { it.isNotBlank() }
                }
                SimSlotInfo(
                    subscriptionId = info.subscriptionId,
                    slotIndex = info.simSlotIndex,
                    carrierName = carrier,
                    displayName = info.displayName?.toString().orEmpty().ifBlank { carrier },
                    phoneNumberHint = number
                )
            }
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun resolvePhoneAccountHandle(context: Context, subscriptionId: Int): PhoneAccountHandle? {
        if (subscriptionId < 0 || !PermissionHelper.has(context, Manifest.permission.READ_PHONE_STATE)) {
            return null
        }
        return try {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                ?: return null
            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                ?: return null
            val accounts = telecomManager.callCapablePhoneAccounts
            if (accounts.isEmpty()) return null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                for (handle in accounts) {
                    val subId = telephonyManager.getSubscriptionId(handle)
                    if (subId == subscriptionId) return handle
                }
            }
            accounts.firstOrNull { it.id.contains(subscriptionId.toString()) }
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun sendUssdOrDial(
        context: Context,
        ussdCode: String,
        subscriptionId: Int,
        preferInteractiveDialer: Boolean = false,
        onResult: (UssdDispatchResult) -> Unit
    ) {
        val encoded = ussdCode.replace("#", Uri.encode("#"))
        val hasCallPermission = PermissionHelper.has(context, Manifest.permission.CALL_PHONE)

        if (!preferInteractiveDialer && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasCallPermission) {
            try {
                val baseTm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                val targetTm = if (subscriptionId >= 0 && baseTm != null) {
                    baseTm.createForSubscriptionId(subscriptionId)
                } else {
                    baseTm
                }

                if (targetTm != null) {
                    targetTm.sendUssdRequest(
                        ussdCode,
                        object : TelephonyManager.UssdResponseCallback() {
                            override fun onReceiveUssdResponse(
                                telephonyManager: TelephonyManager,
                                request: String,
                                response: CharSequence
                            ) {
                                onResult(UssdDispatchResult.ResponseReceived(response.toString()))
                            }

                            override fun onReceiveUssdResponseFailed(
                                telephonyManager: TelephonyManager,
                                request: String,
                                failureCode: Int
                            ) {
                                // Many Indian carriers / dual-SIM devices require interactive dialer USSD UI
                                val launched = launchDialerOrCall(context, "tel:$encoded", subscriptionId, hasCallPermission)
                                if (launched) {
                                    onResult(
                                        UssdDispatchResult.OpenedSystemDialer(
                                            "Opened phone dialer for $ussdCode because carrier USSD requires interactive prompts."
                                        )
                                    )
                                } else {
                                    onResult(
                                        UssdDispatchResult.Error(
                                            "USSD request failed (code $failureCode). Please dial $ussdCode from your phone dialer.",
                                            failureCode
                                        )
                                    )
                                }
                            }
                        },
                        Handler(Looper.getMainLooper())
                    )
                    return
                }
            } catch (_: SecurityException) {
                // Fall back to dialer below
            } catch (_: Exception) {
                // Fall back to dialer below
            }
        }

        val launched = launchDialerOrCall(context, "tel:$encoded", subscriptionId, hasCallPermission)
        if (launched) {
            val msg = if (hasCallPermission) {
                "Launched *99# USSD call on your selected SIM."
            } else {
                "Opened phone dialer with $ussdCode. Tap Call on your bank-registered SIM."
            }
            onResult(UssdDispatchResult.OpenedSystemDialer(msg))
        } else {
            onResult(UssdDispatchResult.Error("No phone dialer app is available on this device."))
        }
    }

    fun placeIvrCall(
        context: Context,
        phoneNumber: String,
        subscriptionId: Int
    ): Boolean {
        val hasCallPermission = PermissionHelper.has(context, Manifest.permission.CALL_PHONE)
        val cleanNumber = phoneNumber.filter { it.isDigit() || it == '+' }
        return launchDialerOrCall(context, "tel:$cleanNumber", subscriptionId, hasCallPermission)
    }

    @SuppressLint("MissingPermission")
    private fun launchDialerOrCall(
        context: Context,
        telUri: String,
        subscriptionId: Int,
        hasCallPermission: Boolean
    ): Boolean {
        val uri = Uri.parse(telUri)
        val action = if (hasCallPermission) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (subscriptionId >= 0) {
                val handle = resolvePhoneAccountHandle(context, subscriptionId)
                if (handle != null) {
                    putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
                }
            }
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: SecurityException) {
            // Fallback to ACTION_DIAL if ACTION_CALL is blocked
            try {
                val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(dialIntent)
                true
            } catch (_: Exception) {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun observeCallState(context: Context): Flow<LiveCallState> = callbackFlow {
        if (!PermissionHelper.has(context, Manifest.permission.READ_PHONE_STATE)) {
            trySend(LiveCallState.IDLE)
            awaitClose { }
            return@callbackFlow
        }

        val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        if (telephonyManager == null) {
            trySend(LiveCallState.IDLE)
            awaitClose { }
            return@callbackFlow
        }

        var hadActiveCall = false

        fun mapState(state: Int): LiveCallState {
            return when (state) {
                TelephonyManager.CALL_STATE_OFFHOOK -> {
                    hadActiveCall = true
                    LiveCallState.ACTIVE_CALL
                }
                TelephonyManager.CALL_STATE_RINGING -> LiveCallState.DIALING_OR_RINGING
                else -> if (hadActiveCall) LiveCallState.ENDED else LiveCallState.IDLE
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    trySend(mapState(state))
                }
            }
            try {
                telephonyManager.registerTelephonyCallback(context.mainExecutor, callback)
            } catch (_: Exception) {
                trySend(LiveCallState.IDLE)
            }
            awaitClose {
                try {
                    telephonyManager.unregisterTelephonyCallback(callback)
                } catch (_: Exception) { }
            }
        } else {
            @Suppress("DEPRECATION")
            val listener = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    trySend(mapState(state))
                }
            }
            @Suppress("DEPRECATION")
            try {
                telephonyManager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
            } catch (_: Exception) {
                trySend(LiveCallState.IDLE)
            }
            awaitClose {
                @Suppress("DEPRECATION")
                try {
                    telephonyManager.listen(listener, PhoneStateListener.LISTEN_NONE)
                } catch (_: Exception) { }
            }
        }
    }
}
