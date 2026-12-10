package com.example.platform

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R

object CallGuideNotificationHelper {
    private const val CHANNEL_CALL_GUIDE = "offline_call_guide"
    private const val CHANNEL_SMS_CONFIRM = "offline_sms_confirm"
    private const val NOTIF_ID_CALL_GUIDE = 1001
    private const val NOTIF_ID_SMS_CONFIRM = 1002

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val callChannel = NotificationChannel(
                CHANNEL_CALL_GUIDE,
                "123Pay Live Call Guide",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Shows recipient number, amount, and IVR steps while on a UPI 123Pay call"
            }
            val smsChannel = NotificationChannel(
                CHANNEL_SMS_CONFIRM,
                "Bank SMS Confirmations",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifies when an offline UPI payment confirmation SMS arrives"
            }
            manager.createNotificationChannel(callChannel)
            manager.createNotificationChannel(smsChannel)
        }
    }

    @SuppressLint("MissingPermission")
    fun showLiveCallGuide(
        context: Context,
        payeeName: String,
        payeeNumberOrVpa: String,
        amountInr: String,
        ivrNumber: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PermissionHelper.has(context, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            return
        }
        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            101,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stepsSummary = "1. Language • 2. Press 1 (Transfer) • 3. Enter $payeeNumberOrVpa • 4. Amount ₹$amountInr • 5. Enter UPI PIN"
        val notification = NotificationCompat.Builder(context, CHANNEL_CALL_GUIDE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("UPI 123Pay Guide • ₹$amountInr to $payeeName")
            .setContentText("Recipient: $payeeNumberOrVpa • Dialed $ivrNumber")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Pay $payeeName ($payeeNumberOrVpa) • ₹$amountInr\n$stepsSummary\nTap to reopen full on-screen guide.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_CALL_GUIDE, notification)
        } catch (_: SecurityException) { }
    }

    fun dismissLiveCallGuide(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(NOTIF_ID_CALL_GUIDE)
        } catch (_: Exception) { }
    }

    @SuppressLint("MissingPermission")
    fun showPaymentResultNotification(
        context: Context,
        confirmed: Boolean,
        payeeName: String,
        amountInr: String,
        utrNumber: String?
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PermissionHelper.has(context, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            return
        }
        ensureChannels(context)
        dismissLiveCallGuide(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            102,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (confirmed) "Payment Confirmed • ₹$amountInr" else "Payment Failed • ₹$amountInr"
        val body = if (confirmed) {
            "Paid to $payeeName" + (utrNumber?.let { " • UTR: $it" } ?: "")
        } else {
            "Bank SMS reported failure for $payeeName. No funds debited."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_SMS_CONFIRM)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_SMS_CONFIRM, notification)
        } catch (_: SecurityException) { }
    }
}
