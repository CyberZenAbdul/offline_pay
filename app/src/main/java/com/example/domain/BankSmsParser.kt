package com.example.domain

enum class SmsPaymentOutcome {
    CONFIRMED_DEBIT,
    FAILED,
    IRRELEVANT
}

data class ParsedBankSms(
    val sender: String,
    val rawBody: String,
    val outcome: SmsPaymentOutcome,
    val amount: Double?,
    val utrNumber: String?,
    val bankHint: String?,
    val payeeHint: String?,
    val timestampMillis: Long
)

object BankSmsParser {
    private val amountRegex = Regex(
        """(?:RS\.?|INR|₹)\s*([0-9,]+(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val utrRegex = Regex(
        """(?:UPI\s*REF(?:\s*NO)?|REF\s*NO|REFNO|REF|UTR|RRN|TXN\s*ID|TRAN\s*ID)[:\s#\-]*([A-Z0-9]{8,22})""",
        RegexOption.IGNORE_CASE
    )
    private val standalone12DigitRefRegex = Regex("""\b(\d{12})\b""")
    private val payeeVpaRegex = Regex("""\b([a-zA-Z0-9._\-]{2,}@[a-zA-Z0-9.\-]{2,})\b""")
    private val transferToRegex = Regex(
        """(?:trf\s+to|transferred\s+to|paid\s+to|to\s+vpa|to)\s+([A-Za-z0-9@._\-\s]{3,32})""",
        RegexOption.IGNORE_CASE
    )

    private val failureKeywords = listOf(
        "failed",
        "declined",
        "unsuccessful",
        "could not be processed",
        "insufficient balance",
        "insufficient funds",
        "invalid pin",
        "wrong pin",
        "timed out",
        "reversed",
        "not completed"
    )

    private val debitSuccessKeywords = listOf(
        "debited",
        "amt sent",
        "amount sent",
        "sent rs",
        "sent inr",
        "sent ₹",
        "sent via upi",
        "paid via upi",
        "money sent",
        "upi txn",
        "upi/",
        "trf to",
        "transferred",
        "debited by",
        "withdrawn",
        "paid rs",
        "paid inr"
    )

    private val bankSignals = listOf(
        "upi", "a/c", "acct", "account", "bank", "debited", "utr", "ref no", "ifsc",
        "sbi", "hdfc", "icici", "axis", "kotak", "pnb", "bob", "canara", "union", "idfc", "indus", "yes"
    )

    fun parse(sender: String, body: String, timestampMillis: Long = System.currentTimeMillis()): ParsedBankSms {
        val normalizedBody = body.trim()
        val lower = normalizedBody.lowercase()
        val upperSender = sender.uppercase()

        val matchedBank = IndianBanks.allBanks.firstOrNull { bank ->
            bank.smsSenderTokens.any { token -> upperSender.contains(token) } ||
                lower.contains(bank.shortName.lowercase())
        }?.shortName

        val looksLikeBankSms = matchedBank != null ||
            bankSignals.count { lower.contains(it) } >= 2 ||
            (lower.contains("upi") && (lower.contains("rs") || lower.contains("inr") || lower.contains("₹")))

        if (!looksLikeBankSms) {
            return ParsedBankSms(
                sender = sender,
                rawBody = normalizedBody,
                outcome = SmsPaymentOutcome.IRRELEVANT,
                amount = null,
                utrNumber = null,
                bankHint = null,
                payeeHint = null,
                timestampMillis = timestampMillis
            )
        }

        // Ignore OTP messages so verification codes aren't misread as payment confirmations
        if (lower.contains("otp") || lower.contains("one time password") || lower.contains("do not share")) {
            return ParsedBankSms(
                sender = sender,
                rawBody = normalizedBody,
                outcome = SmsPaymentOutcome.IRRELEVANT,
                amount = null,
                utrNumber = null,
                bankHint = matchedBank,
                payeeHint = null,
                timestampMillis = timestampMillis
            )
        }

        val amount = amountRegex.find(normalizedBody)
            ?.groupValues?.getOrNull(1)
            ?.replace(",", "")
            ?.toDoubleOrNull()

        val utr = utrRegex.find(normalizedBody)?.groupValues?.getOrNull(1)
            ?: standalone12DigitRefRegex.find(normalizedBody)?.groupValues?.getOrNull(1)

        val payeeHint = payeeVpaRegex.find(normalizedBody)?.groupValues?.getOrNull(1)
            ?: transferToRegex.find(normalizedBody)?.groupValues?.getOrNull(1)?.trim()

        val isFailure = failureKeywords.any { lower.contains(it) }
        if (isFailure) {
            return ParsedBankSms(
                sender = sender,
                rawBody = normalizedBody,
                outcome = SmsPaymentOutcome.FAILED,
                amount = amount,
                utrNumber = utr,
                bankHint = matchedBank,
                payeeHint = payeeHint,
                timestampMillis = timestampMillis
            )
        }

        // Distinguish outgoing UPI debit vs incoming credit-only alert
        val isCreditOnly = (lower.contains("credited") && !lower.contains("debited")) ||
            lower.contains("received from")
        if (isCreditOnly) {
            return ParsedBankSms(
                sender = sender,
                rawBody = normalizedBody,
                outcome = SmsPaymentOutcome.IRRELEVANT,
                amount = amount,
                utrNumber = utr,
                bankHint = matchedBank,
                payeeHint = payeeHint,
                timestampMillis = timestampMillis
            )
        }

        val isDebitSuccess = debitSuccessKeywords.any { lower.contains(it) } &&
            (amount != null || utr != null || lower.contains("upi"))

        return ParsedBankSms(
            sender = sender,
            rawBody = normalizedBody,
            outcome = if (isDebitSuccess) SmsPaymentOutcome.CONFIRMED_DEBIT else SmsPaymentOutcome.IRRELEVANT,
            amount = amount,
            utrNumber = utr,
            bankHint = matchedBank,
            payeeHint = payeeHint,
            timestampMillis = timestampMillis
        )
    }

    fun matchesAmount(parsedAmount: Double?, expectedAmountInr: String): Boolean {
        if (parsedAmount == null) return true
        val expected = expectedAmountInr.replace(",", "").toDoubleOrNull() ?: return true
        return kotlin.math.abs(parsedAmount - expected) <= 0.51
    }
}
