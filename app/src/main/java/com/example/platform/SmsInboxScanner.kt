package com.example.platform

import android.Manifest
import android.content.Context
import android.provider.Telephony
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionRepository
import com.example.domain.BankSmsParser
import com.example.domain.SmsPaymentOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SmsInboxScanner {
    suspend fun scanRecentBankConfirmations(
        context: Context,
        repository: TransactionRepository,
        lookbackMinutes: Long = 15L
    ): TransactionEntity? = withContext(Dispatchers.IO) {
        if (!PermissionHelper.has(context, Manifest.permission.READ_SMS)) {
            return@withContext null
        }

        val cutoff = System.currentTimeMillis() - lookbackMinutes * 60_000L
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val selection = "${Telephony.Sms.DATE} >= ?"
        val selectionArgs = arrayOf(cutoff.toString())

        try {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->
                val addressIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)

                while (cursor.moveToNext()) {
                    val sender = if (addressIdx >= 0) cursor.getString(addressIdx).orEmpty() else ""
                    val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()

                    val parsed = BankSmsParser.parse(sender, body, date)
                    if (parsed.outcome != SmsPaymentOutcome.IRRELEVANT) {
                        val updated = repository.reconcileSms(parsed)
                        if (updated != null) return@withContext updated
                    }
                }
            }
        } catch (_: SecurityException) {
            return@withContext null
        } catch (_: Exception) {
            return@withContext null
        }
        null
    }
}
