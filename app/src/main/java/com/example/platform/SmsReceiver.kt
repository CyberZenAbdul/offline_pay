package com.example.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.OfflinePayApp
import com.example.data.local.PaymentStatus
import com.example.domain.BankSmsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val pendingResult = goAsync()
        val app = context.applicationContext as? OfflinePayApp
        if (app == null) {
            pendingResult.finish()
            return
        }

        val groupedBySender = linkedMapOf<String, StringBuilder>()
        var latestTimestamp = System.currentTimeMillis()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: "BANK"
            val body = sms.displayMessageBody ?: sms.messageBody ?: ""
            latestTimestamp = maxOf(latestTimestamp, sms.timestampMillis)
            groupedBySender.getOrPut(sender) { StringBuilder() }.append(body)
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                for ((sender, bodyBuilder) in groupedBySender) {
                    val parsed = BankSmsParser.parse(
                        sender = sender,
                        body = bodyBuilder.toString(),
                        timestampMillis = latestTimestamp
                    )
                    val updated = app.transactionRepository.reconcileSms(parsed)
                    if (updated != null) {
                        val confirmed = updated.status == PaymentStatus.CONFIRMED.name
                        CallGuideNotificationHelper.showPaymentResultNotification(
                            context = context,
                            confirmed = confirmed,
                            payeeName = updated.payeeName,
                            amountInr = updated.amountInr,
                            utrNumber = updated.utrNumber
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
