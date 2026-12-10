package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.screens.CallGuideScreen
import com.example.ui.screens.ContactPayScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.QrScannerScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.UssdPaymentScreen
import com.example.ui.viewmodel.OfflinePayViewModel

@Composable
fun OfflinePayNavHost(viewModel: OfflinePayViewModel) {
    val prefsNullable by viewModel.setupPrefs.collectAsStateWithLifecycle()
    val prefs = prefsNullable
    if (prefs == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val startDestination: Any = remember(prefs.setupCompleted) {
        if (prefs.setupCompleted) HomeRoute else SetupRoute(isFirstRun = true)
    }
    val navController = rememberNavController()

    val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
    val activeSims by viewModel.activeSims.collectAsStateWithLifecycle()
    val transactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val ussdState by viewModel.ussdState.collectAsStateWithLifecycle()
    val callGuideState by viewModel.callGuideState.collectAsStateWithLifecycle()
    val balanceDialog by viewModel.balanceDialog.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable<SetupRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<SetupRoute>()
            SetupScreen(
                isFirstRun = route.isFirstRun,
                prefs = prefs,
                activeSims = activeSims,
                permissionStatus = permissionStatus,
                onRefreshPermissionsAndSims = { viewModel.refreshDeviceState() },
                onSaveSetup = { bankCode, bankName, ifsc, simSlot, manualSlot, ivrNumber, language ->
                    viewModel.saveSetup(
                        bankCode = bankCode,
                        bankName = bankName,
                        ifscPrefix = ifsc,
                        simSlot = simSlot,
                        manualSimSlotIndex = manualSlot,
                        ivrNumber = ivrNumber,
                        language = language
                    )
                    if (route.isFirstRun) {
                        navController.navigate(HomeRoute) {
                            popUpTo<SetupRoute> { inclusive = true }
                        }
                    } else {
                        navController.popBackStack()
                    }
                },
                onTestUssdRegistration = { viewModel.launchFirstTimeUssdSetup() },
                onTest123PayRegistration = { ivr -> viewModel.launchFirstTime123PaySetup(ivr) },
                onBack = { navController.popBackStack() }
            )
        }

        composable<HomeRoute> {
            HomeScreen(
                prefs = prefs,
                permissionStatus = permissionStatus,
                recentTransactions = transactions,
                balanceDialog = balanceDialog,
                onScanQrClick = { navController.navigate(QrScannerRoute) },
                onPayContactClick = { navController.navigate(ContactPayRoute) },
                onOpenSetup = { navController.navigate(SetupRoute(isFirstRun = false)) },
                onOpenHistory = { navController.navigate(HistoryRoute) },
                onCheckBalanceClick = { viewModel.launchQuickBalanceCheck() },
                onDismissBalanceDialog = { viewModel.dismissBalanceDialog() },
                onCheckSmsInbox = { viewModel.scanInboxForConfirmation() },
                onReopenCallGuide = { txId ->
                    navController.navigate(CallGuideRoute(transactionId = txId))
                },
                onMarkConfirmed = { id -> viewModel.markTransactionManually(id, true) },
                onMarkFailed = { id -> viewModel.markTransactionManually(id, false) },
                onDeleteTransaction = { id -> viewModel.deleteTransaction(id) }
            )
        }

        composable<QrScannerRoute> {
            QrScannerScreen(
                onQrParsed = { payload ->
                    viewModel.resetUssdSession()
                    navController.navigate(
                        UssdPaymentRoute(
                            payeeAddress = payload.payeeAddress,
                            payeeName = payload.payeeName,
                            amountInr = payload.amountInr,
                            note = payload.note,
                            isAmountLocked = payload.isAmountLocked
                        )
                    ) {
                        popUpTo<QrScannerRoute> { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable<UssdPaymentRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<UssdPaymentRoute>()
            val activeTxFlow = remember(ussdState.transactionId) {
                ussdState.transactionId?.let { viewModel.observeTransaction(it) }
            }
            val activeTx = activeTxFlow?.collectAsStateWithLifecycle(initialValue = null)?.value

            UssdPaymentScreen(
                payeeAddress = route.payeeAddress,
                payeeName = route.payeeName,
                initialAmountInr = route.amountInr,
                initialNote = route.note,
                isAmountLocked = route.isAmountLocked,
                prefs = prefs,
                ussdState = ussdState,
                activeTransaction = activeTx,
                onStartUssd = { amount, note, preferDialer ->
                    viewModel.startUssdPayment(
                        payeeAddress = route.payeeAddress,
                        payeeName = route.payeeName,
                        amountInr = amount,
                        note = note,
                        preferInteractiveDialer = preferDialer
                    )
                },
                onStepSelected = { viewModel.setUssdGuidedStep(it) },
                onScanSmsInbox = { viewModel.scanInboxForConfirmation() },
                onMarkManualResult = { id, confirmed ->
                    viewModel.markTransactionManually(id, confirmed)
                },
                onDone = {
                    viewModel.resetUssdSession()
                    navController.navigate(HomeRoute) {
                        popUpTo<HomeRoute> { inclusive = true }
                    }
                },
                onBack = {
                    viewModel.resetUssdSession()
                    navController.popBackStack()
                }
            )
        }

        composable<ContactPayRoute> {
            ContactPayScreen(
                prefs = prefs,
                recentTransactions = transactions,
                onPlace123PayCall = { payeeName, payeeAddress, payeePhone, amountInr, note, ivrNumber ->
                    viewModel.start123PayCallPayment(
                        payeeName = payeeName,
                        payeeAddress = payeeAddress,
                        payeePhone = payeePhone,
                        amountInr = amountInr,
                        note = note,
                        ivrNumber = ivrNumber
                    ) { txId ->
                        navController.navigate(CallGuideRoute(transactionId = txId)) {
                            popUpTo<ContactPayRoute> { inclusive = true }
                        }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable<CallGuideRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<CallGuideRoute>()
            val txFlow = remember(route.transactionId) {
                viewModel.observeTransaction(route.transactionId)
            }
            val transaction by txFlow.collectAsStateWithLifecycle(initialValue = null)

            CallGuideScreen(
                transaction = transaction,
                prefs = prefs,
                callGuideState = callGuideState,
                onStartObservingCall = { viewModel.startCallStateObservation() },
                onStopObservingCall = { viewModel.stopCallGuideTracking() },
                onToggleStep = { idx -> viewModel.toggleCallStep(idx) },
                onRedial = { tx -> viewModel.redial123Pay(tx) },
                onScanSmsInbox = { viewModel.scanInboxForConfirmation() },
                onMarkManualResult = { id, confirmed ->
                    viewModel.markTransactionManually(id, confirmed)
                },
                onDone = {
                    navController.navigate(HomeRoute) {
                        popUpTo<HomeRoute> { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable<HistoryRoute> {
            HistoryScreen(
                transactions = transactions,
                onScanSmsInbox = { viewModel.scanInboxForConfirmation() },
                onReopenCallGuide = { txId ->
                    navController.navigate(CallGuideRoute(transactionId = txId))
                },
                onMarkConfirmed = { id -> viewModel.markTransactionManually(id, true) },
                onMarkFailed = { id -> viewModel.markTransactionManually(id, false) },
                onDeleteTransaction = { id -> viewModel.deleteTransaction(id) },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
