package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
data class SetupRoute(val isFirstRun: Boolean = false)

@Serializable
object QrScannerRoute

@Serializable
data class UssdPaymentRoute(
    val payeeAddress: String,
    val payeeName: String,
    val amountInr: String? = null,
    val note: String? = null,
    val isAmountLocked: Boolean = false
)

@Serializable
object ContactPayRoute

@Serializable
data class CallGuideRoute(val transactionId: Long)

@Serializable
object HistoryRoute
