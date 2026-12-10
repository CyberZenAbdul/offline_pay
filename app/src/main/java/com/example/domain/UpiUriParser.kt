package com.example.domain

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class UpiPaymentPayload(
    val rawQr: String,
    val payeeAddress: String,
    val payeeName: String,
    val amountInr: String?,
    val note: String?,
    val transactionRef: String?,
    val merchantCode: String?,
    val isAmountLocked: Boolean
)

object UpiUriParser {
    private val vpaRegex = Regex("^[a-zA-Z0-9._\\-]{2,256}@[a-zA-Z0-9.\\-]{2,64}$")
    private val phoneRegex = Regex("^(?:\\+91|91|0)?([6-9]\\d{9})$")

    fun parse(rawInput: String): UpiPaymentPayload? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        // Standard UPI URI: upi://pay?pa=...&pn=...&am=...&tn=...&tr=...&cu=INR
        if (trimmed.startsWith("upi://", ignoreCase = true)) {
            val queryStart = trimmed.indexOf('?')
            if (queryStart < 0 || queryStart == trimmed.lastIndex) return null
            val query = trimmed.substring(queryStart + 1)
            val params = parseQueryParams(query)

            val pa = params["pa"]?.trim().orEmpty()
            if (pa.isEmpty() || !isValidVpa(pa)) return null

            val pn = params["pn"]?.trim()?.takeIf { it.isNotEmpty() }
                ?: deriveNameFromVpa(pa)
            val rawAmount = params["am"]?.trim()?.takeIf { it.isNotEmpty() }
            val normalizedAmount = rawAmount?.let { normalizeAmount(it) }
            val note = params["tn"]?.trim()?.takeIf { it.isNotEmpty() }
            val tr = params["tr"]?.trim()?.takeIf { it.isNotEmpty() }
            val mc = params["mc"]?.trim()?.takeIf { it.isNotEmpty() }

            return UpiPaymentPayload(
                rawQr = trimmed,
                payeeAddress = pa,
                payeeName = pn,
                amountInr = normalizedAmount,
                note = note,
                transactionRef = tr,
                merchantCode = mc,
                isAmountLocked = normalizedAmount != null
            )
        }

        // Bare UPI ID / VPA scanned from text QR
        if (isValidVpa(trimmed)) {
            return UpiPaymentPayload(
                rawQr = trimmed,
                payeeAddress = trimmed,
                payeeName = deriveNameFromVpa(trimmed),
                amountInr = null,
                note = null,
                transactionRef = null,
                merchantCode = null,
                isAmountLocked = false
            )
        }

        return null
    }

    fun isValidVpa(vpa: String): Boolean = vpaRegex.matches(vpa.trim())

    fun normalizeIndianMobile(input: String): String? {
        val cleaned = input.replace(Regex("[\\s\\-()]"), "")
        val match = phoneRegex.matchEntire(cleaned) ?: return null
        return match.groupValues[1]
    }

    fun normalizeAmount(input: String): String? {
        val cleaned = input.replace(",", "").replace("₹", "").trim()
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (parsed <= 0.0 || parsed > 100000.0) return null
        return if (parsed % 1.0 == 0.0) {
            parsed.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", parsed)
        }
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val idx = pair.indexOf('=')
            val key = if (idx >= 0) pair.substring(0, idx) else pair
            val rawVal = if (idx >= 0 && idx < pair.lastIndex) pair.substring(idx + 1) else ""
            val decodedKey = urlDecode(key).lowercase()
            val decodedVal = urlDecode(rawVal)
            if (decodedKey.isNotEmpty()) {
                result[decodedKey] = decodedVal
            }
        }
        return result
    }

    private fun urlDecode(value: String): String {
        return try {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            value
        }
    }

    private fun deriveNameFromVpa(vpa: String): String {
        val handle = vpa.substringBefore('@')
            .replace('.', ' ')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
        if (handle.isEmpty()) return vpa
        return handle.split(Regex("\\s+"))
            .joinToString(" ") { part ->
                part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
    }
}
