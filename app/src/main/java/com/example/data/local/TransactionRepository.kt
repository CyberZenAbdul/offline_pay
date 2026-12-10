package com.example.data.local

import com.example.domain.BankSmsParser
import com.example.domain.ParsedBankSms
import com.example.domain.SmsPaymentOutcome
import kotlinx.coroutines.flow.Flow

class TransactionRepository(private val dao: TransactionDao) {
    val allTransactions: Flow<List<TransactionEntity>> = dao.observeAll()

    fun observeRecent(limit: Int = 5): Flow<List<TransactionEntity>> = dao.observeRecent(limit)

    fun observeById(id: Long): Flow<TransactionEntity?> = dao.observeById(id)

    suspend fun getById(id: Long): TransactionEntity? = dao.getById(id)

    suspend fun createTransaction(
        payeeName: String,
        payeeAddress: String,
        payeePhone: String?,
        amountInr: String,
        note: String?,
        method: PaymentMethod,
        bankName: String,
        simLabel: String,
        ivrOrUssdTarget: String,
        initialStatus: PaymentStatus = PaymentStatus.IN_PROGRESS
    ): Long {
        val now = System.currentTimeMillis()
        val entity = TransactionEntity(
            payeeName = payeeName.ifBlank { payeeAddress },
            payeeAddress = payeeAddress,
            payeePhone = payeePhone,
            amountInr = amountInr,
            note = note?.takeIf { it.isNotBlank() },
            paymentMethod = method.name,
            status = initialStatus.name,
            bankName = bankName,
            simLabel = simLabel,
            ivrOrUssdTarget = ivrOrUssdTarget,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        return dao.insert(entity)
    }

    suspend fun markStatus(
        id: Long,
        status: PaymentStatus,
        utrNumber: String? = null,
        smsBody: String? = null,
        smsSender: String? = null
    ) {
        val existing = dao.getById(id) ?: return
        dao.update(
            existing.copy(
                status = status.name,
                utrNumber = utrNumber ?: existing.utrNumber,
                smsBody = smsBody ?: existing.smsBody,
                smsSender = smsSender ?: existing.smsSender,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    /**
     * Matches an incoming or recently received bank SMS against active/pending offline payments.
     * Returns the updated TransactionEntity if matched, or null.
     */
    suspend fun reconcileSms(parsed: ParsedBankSms): TransactionEntity? {
        if (parsed.outcome == SmsPaymentOutcome.IRRELEVANT) return null
        val thirtyMinutesAgo = System.currentTimeMillis() - 30L * 60L * 1000L
        val pendingList = dao.getRecentPending(thirtyMinutesAgo)
        if (pendingList.isEmpty()) return null

        val match = pendingList.firstOrNull { tx ->
            parsed.timestampMillis >= (tx.createdAtMillis - 60_000L) &&
                BankSmsParser.matchesAmount(parsed.amount, tx.amountInr)
        } ?: pendingList.firstOrNull { tx ->
            parsed.timestampMillis >= (tx.createdAtMillis - 60_000L)
        } ?: return null

        val newStatus = when (parsed.outcome) {
            SmsPaymentOutcome.CONFIRMED_DEBIT -> PaymentStatus.CONFIRMED
            SmsPaymentOutcome.FAILED -> PaymentStatus.FAILED
            SmsPaymentOutcome.IRRELEVANT -> return null
        }

        val updated = match.copy(
            status = newStatus.name,
            utrNumber = parsed.utrNumber ?: match.utrNumber,
            smsBody = parsed.rawBody,
            smsSender = parsed.sender,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.update(updated)
        return updated
    }
}
