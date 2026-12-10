package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.OfflinePayApp
import com.example.data.local.PaymentMethod
import com.example.data.local.PaymentStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.UserSetupPrefs
import com.example.domain.IndianBanks
import com.example.platform.AppPermissionStatus
import com.example.platform.CallGuideNotificationHelper
import com.example.platform.LiveCallState
import com.example.platform.PermissionHelper
import com.example.platform.SimManager
import com.example.platform.SimSlotInfo
import com.example.platform.SmsInboxScanner
import com.example.platform.UssdDispatchResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UssdSessionUiState(
    val transactionId: Long? = null,
    val isLaunching: Boolean = false,
    val sessionStarted: Boolean = false,
    val carrierResponse: String? = null,
    val infoMessage: String? = null,
    val errorMessage: String? = null,
    val currentGuidedStep: Int = 0
)

data class CallGuideUiState(
    val liveCallState: LiveCallState = LiveCallState.IDLE,
    val elapsedSeconds: Int = 0,
    val completedSteps: Set<Int> = emptySet(),
    val activeStepIndex: Int = 0,
    val smsScanNotice: String? = null
)

data class BalanceDialogState(
    val isVisible: Boolean = false,
    val isLoading: Boolean = false,
    val title: String = "Balance Check (*99*3#)",
    val message: String = ""
)

class OfflinePayViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as OfflinePayApp
    private val prefsRepo = app.preferencesRepository
    private val txRepo = app.transactionRepository

    val setupPrefs: StateFlow<UserSetupPrefs?> = prefsRepo.userPrefs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    val allTransactions: StateFlow<List<TransactionEntity>> = txRepo.allTransactions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _permissionStatus = MutableStateFlow(PermissionHelper.checkStatus(application))
    val permissionStatus: StateFlow<AppPermissionStatus> = _permissionStatus.asStateFlow()

    private val _activeSims = MutableStateFlow<List<SimSlotInfo>>(emptyList())
    val activeSims: StateFlow<List<SimSlotInfo>> = _activeSims.asStateFlow()

    private val _ussdState = MutableStateFlow(UssdSessionUiState())
    val ussdState: StateFlow<UssdSessionUiState> = _ussdState.asStateFlow()

    private val _callGuideState = MutableStateFlow(CallGuideUiState())
    val callGuideState: StateFlow<CallGuideUiState> = _callGuideState.asStateFlow()

    private val _balanceDialog = MutableStateFlow(BalanceDialogState())
    val balanceDialog: StateFlow<BalanceDialogState> = _balanceDialog.asStateFlow()

    private var callObserverJob: Job? = null
    private var timerJob: Job? = null

    init {
        refreshDeviceState()
    }

    fun refreshDeviceState() {
        val context = getApplication<Application>()
        _permissionStatus.value = PermissionHelper.checkStatus(context)
        _activeSims.value = SimManager.getActiveSims(context)
    }

    fun saveSetup(
        bankCode: String,
        bankName: String,
        ifscPrefix: String,
        simSlot: SimSlotInfo?,
        manualSimSlotIndex: Int,
        ivrNumber: String,
        language: String
    ) {
        viewModelScope.launch {
            val subId = simSlot?.subscriptionId ?: -1
            val slotIdx = simSlot?.slotIndex ?: manualSimSlotIndex
            val label = simSlot?.label ?: "SIM ${manualSimSlotIndex + 1}"
            prefsRepo.saveSetup(
                bankCode = bankCode,
                bankName = bankName,
                ifscPrefix = ifscPrefix.uppercase().take(4),
                simSubscriptionId = subId,
                simSlotIndex = slotIdx,
                simLabel = label,
                ivrNumber = ivrNumber,
                language = language,
                markCompleted = true
            )
        }
    }

    fun observeTransaction(id: Long) = txRepo.observeById(id)

    fun resetUssdSession() {
        _ussdState.value = UssdSessionUiState()
    }

    fun setUssdGuidedStep(step: Int) {
        _ussdState.update { it.copy(currentGuidedStep = step) }
    }

    fun startUssdPayment(
        payeeAddress: String,
        payeeName: String,
        amountInr: String,
        note: String?,
        preferInteractiveDialer: Boolean = false
    ) {
        val context = getApplication<Application>()
        val prefs = setupPrefs.value ?: UserSetupPrefs()

        viewModelScope.launch {
            val existingId = _ussdState.value.transactionId
            val txId = existingId ?: txRepo.createTransaction(
                payeeName = payeeName,
                payeeAddress = payeeAddress,
                payeePhone = null,
                amountInr = amountInr,
                note = note,
                method = PaymentMethod.USSD_99,
                bankName = prefs.selectedBankName,
                simLabel = prefs.selectedSimLabel,
                ivrOrUssdTarget = "*99#",
                initialStatus = PaymentStatus.IN_PROGRESS
            )

            _ussdState.update {
                it.copy(
                    transactionId = txId,
                    isLaunching = true,
                    errorMessage = null,
                    infoMessage = "Connecting to *99# on ${prefs.selectedSimLabel}..."
                )
            }

            SimManager.sendUssdOrDial(
                context = context,
                ussdCode = "*99#",
                subscriptionId = prefs.selectedSimSubscriptionId,
                preferInteractiveDialer = preferInteractiveDialer
            ) { result ->
                viewModelScope.launch {
                    when (result) {
                        is UssdDispatchResult.ResponseReceived -> {
                            txRepo.markStatus(txId, PaymentStatus.PENDING_SMS)
                            _ussdState.update {
                                it.copy(
                                    isLaunching = false,
                                    sessionStarted = true,
                                    carrierResponse = result.message,
                                    infoMessage = "Carrier USSD menu received. Follow the steps below and enter your UPI PIN.",
                                    currentGuidedStep = 1
                                )
                            }
                        }
                        is UssdDispatchResult.OpenedSystemDialer -> {
                            txRepo.markStatus(txId, PaymentStatus.PENDING_SMS)
                            _ussdState.update {
                                it.copy(
                                    isLaunching = false,
                                    sessionStarted = true,
                                    infoMessage = result.message,
                                    currentGuidedStep = 1
                                )
                            }
                        }
                        is UssdDispatchResult.Error -> {
                            _ussdState.update {
                                it.copy(
                                    isLaunching = false,
                                    sessionStarted = true,
                                    errorMessage = result.reason
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun start123PayCallPayment(
        payeeName: String,
        payeeAddress: String,
        payeePhone: String?,
        amountInr: String,
        note: String?,
        ivrNumber: String,
        onCreated: (Long) -> Unit
    ) {
        val context = getApplication<Application>()
        val prefs = setupPrefs.value ?: UserSetupPrefs()

        viewModelScope.launch {
            prefsRepo.updatePreferredIvr(ivrNumber)
            val txId = txRepo.createTransaction(
                payeeName = payeeName,
                payeeAddress = payeeAddress,
                payeePhone = payeePhone,
                amountInr = amountInr,
                note = note,
                method = PaymentMethod.IVR_123PAY,
                bankName = prefs.selectedBankName,
                simLabel = prefs.selectedSimLabel,
                ivrOrUssdTarget = ivrNumber,
                initialStatus = PaymentStatus.PENDING_SMS
            )

            _callGuideState.value = CallGuideUiState(
                liveCallState = LiveCallState.DIALING_OR_RINGING,
                elapsedSeconds = 0,
                completedSteps = emptySet(),
                activeStepIndex = 0
            )

            CallGuideNotificationHelper.showLiveCallGuide(
                context = context,
                payeeName = payeeName,
                payeeNumberOrVpa = payeePhone ?: payeeAddress,
                amountInr = amountInr,
                ivrNumber = ivrNumber
            )

            startCallStateObservation()
            SimManager.placeIvrCall(
                context = context,
                phoneNumber = ivrNumber,
                subscriptionId = prefs.selectedSimSubscriptionId
            )
            onCreated(txId)
        }
    }

    fun redial123Pay(tx: TransactionEntity) {
        val context = getApplication<Application>()
        val prefs = setupPrefs.value ?: UserSetupPrefs()
        CallGuideNotificationHelper.showLiveCallGuide(
            context = context,
            payeeName = tx.payeeName,
            payeeNumberOrVpa = tx.payeePhone ?: tx.payeeAddress,
            amountInr = tx.amountInr,
            ivrNumber = tx.ivrOrUssdTarget
        )
        startCallStateObservation()
        SimManager.placeIvrCall(
            context = context,
            phoneNumber = tx.ivrOrUssdTarget,
            subscriptionId = prefs.selectedSimSubscriptionId
        )
    }

    fun startCallStateObservation() {
        val context = getApplication<Application>()
        callObserverJob?.cancel()
        timerJob?.cancel()

        callObserverJob = viewModelScope.launch {
            SimManager.observeCallState(context).collect { state ->
                _callGuideState.update { it.copy(liveCallState = state) }
                if (state == LiveCallState.ACTIVE_CALL) {
                    startElapsedTimer()
                } else if (state == LiveCallState.ENDED) {
                    timerJob?.cancel()
                    scanInboxForConfirmation()
                }
            }
        }
    }

    private fun startElapsedTimer() {
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _callGuideState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }

    fun toggleCallStep(stepIndex: Int) {
        _callGuideState.update { current ->
            val updated = current.completedSteps.toMutableSet()
            if (updated.contains(stepIndex)) {
                updated.remove(stepIndex)
            } else {
                updated.add(stepIndex)
            }
            val nextActive = (0..4).firstOrNull { !updated.contains(it) } ?: 4
            current.copy(completedSteps = updated, activeStepIndex = nextActive)
        }
    }

    fun stopCallGuideTracking() {
        callObserverJob?.cancel()
        timerJob?.cancel()
        CallGuideNotificationHelper.dismissLiveCallGuide(getApplication())
    }

    fun scanInboxForConfirmation() {
        val context = getApplication<Application>()
        viewModelScope.launch {
            val matched = SmsInboxScanner.scanRecentBankConfirmations(
                context = context,
                repository = txRepo,
                lookbackMinutes = 20L
            )
            if (matched != null) {
                val confirmed = matched.status == PaymentStatus.CONFIRMED.name
                _callGuideState.update {
                    it.copy(
                        smsScanNotice = if (confirmed) {
                            "Bank SMS matched! ₹${matched.amountInr} confirmed."
                        } else {
                            "Bank SMS indicates payment failed."
                        }
                    )
                }
                CallGuideNotificationHelper.dismissLiveCallGuide(context)
            } else {
                _callGuideState.update {
                    it.copy(smsScanNotice = "No new bank confirmation SMS found yet. Listening automatically...")
                }
            }
        }
    }

    fun markTransactionManually(id: Long, confirmed: Boolean) {
        viewModelScope.launch {
            txRepo.markStatus(
                id = id,
                status = if (confirmed) PaymentStatus.CONFIRMED else PaymentStatus.FAILED,
                smsBody = if (confirmed) "Manually confirmed by user" else "Manually marked failed by user"
            )
            CallGuideNotificationHelper.dismissLiveCallGuide(getApplication())
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            txRepo.deleteById(id)
        }
    }

    fun launchQuickBalanceCheck() {
        val context = getApplication<Application>()
        val prefs = setupPrefs.value ?: UserSetupPrefs()
        _balanceDialog.value = BalanceDialogState(
            isVisible = true,
            isLoading = true,
            title = "Balance Check (*99*3#)",
            message = "Sending *99*3# on ${prefs.selectedSimLabel}..."
        )
        SimManager.sendUssdOrDial(
            context = context,
            ussdCode = "*99*3#",
            subscriptionId = prefs.selectedSimSubscriptionId,
            preferInteractiveDialer = false
        ) { result ->
            val msg = when (result) {
                is UssdDispatchResult.ResponseReceived -> result.message
                is UssdDispatchResult.OpenedSystemDialer ->
                    "Dialer opened for *99*3#. Enter your UPI PIN in the carrier prompt to view your bank balance."
                is UssdDispatchResult.Error -> result.reason
            }
            _balanceDialog.value = BalanceDialogState(
                isVisible = true,
                isLoading = false,
                title = "Balance Check (*99*3#)",
                message = msg
            )
        }
    }

    fun launchFirstTimeUssdSetup() {
        val context = getApplication<Application>()
        val prefs = setupPrefs.value ?: UserSetupPrefs()
        SimManager.sendUssdOrDial(
            context = context,
            ussdCode = "*99#",
            subscriptionId = prefs.selectedSimSubscriptionId,
            preferInteractiveDialer = true
        ) { }
    }

    fun launchFirstTime123PaySetup(ivrNumber: String = IndianBanks.ivrNumbers.first().dialNumber) {
        val context = getApplication<Application>()
        val prefs = setupPrefs.value ?: UserSetupPrefs()
        SimManager.placeIvrCall(
            context = context,
            phoneNumber = ivrNumber,
            subscriptionId = prefs.selectedSimSubscriptionId
        )
    }

    fun dismissBalanceDialog() {
        _balanceDialog.update { it.copy(isVisible = false) }
    }

    override fun onCleared() {
        super.onCleared()
        callObserverJob?.cancel()
        timerJob?.cancel()
    }
}
