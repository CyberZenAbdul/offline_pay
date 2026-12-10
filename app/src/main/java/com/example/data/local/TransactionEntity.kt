package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class PaymentMethod {
    USSD_99,
    IVR_123PAY
}

enum class PaymentStatus {
    IN_PROGRESS,
    PENDING_SMS,
    CONFIRMED,
    FAILED
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val payeeName: String,
    val payeeAddress: String,
    val payeePhone: String?,
    val amountInr: String,
    val note: String?,
    val paymentMethod: String,
    val status: String,
    val bankName: String,
    val simLabel: String,
    val ivrOrUssdTarget: String,
    val utrNumber: String? = null,
    val smsBody: String? = null,
    val smsSender: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
