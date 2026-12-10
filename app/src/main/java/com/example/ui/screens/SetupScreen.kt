package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.UserSetupPrefs
import com.example.domain.IndianBanks
import com.example.platform.AppPermissionStatus
import com.example.platform.PermissionHelper
import com.example.platform.SimSlotInfo
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusConfirmed
import com.example.ui.theme.StatusConfirmedBg
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingBg

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(
    isFirstRun: Boolean,
    prefs: UserSetupPrefs,
    activeSims: List<SimSlotInfo>,
    permissionStatus: AppPermissionStatus,
    onRefreshPermissionsAndSims: () -> Unit,
    onSaveSetup: (
        bankCode: String,
        bankName: String,
        ifscPrefix: String,
        simSlot: SimSlotInfo?,
        manualSimSlotIndex: Int,
        ivrNumber: String,
        language: String
    ) -> Unit,
    onTestUssdRegistration: () -> Unit,
    onTest123PayRegistration: (String) -> Unit,
    onBack: () -> Unit
) {
    var selectedBankCode by remember(prefs.selectedBankCode) { mutableStateOf(prefs.selectedBankCode) }
    var customBankName by remember(prefs.selectedBankName) { mutableStateOf(prefs.selectedBankName) }
    var customIfsc by remember(prefs.selectedBankIfscPrefix) { mutableStateOf(prefs.selectedBankIfscPrefix) }
    var bankSearch by remember { mutableStateOf("") }

    var selectedSimId by remember(prefs.selectedSimSubscriptionId) { mutableIntStateOf(prefs.selectedSimSubscriptionId) }
    var manualSimSlotIndex by remember(prefs.selectedSimSlotIndex) { mutableIntStateOf(prefs.selectedSimSlotIndex) }
    var selectedIvrNumber by remember(prefs.preferredIvrNumber) { mutableStateOf(prefs.preferredIvrNumber) }
    var selectedLanguage by remember(prefs.preferredLanguage) { mutableStateOf(prefs.preferredLanguage) }

    val multiPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshPermissionsAndSims()
    }

    LaunchedEffect(activeSims) {
        if (activeSims.isNotEmpty() && activeSims.none { it.subscriptionId == selectedSimId }) {
            selectedSimId = activeSims.first().subscriptionId
            manualSimSlotIndex = activeSims.first().slotIndex
        }
    }

    val filteredBanks = remember(bankSearch) {
        if (bankSearch.isBlank()) IndianBanks.allBanks
        else IndianBanks.allBanks.filter {
            it.name.contains(bankSearch, ignoreCase = true) ||
                it.shortName.contains(bankSearch, ignoreCase = true) ||
                it.ifscPrefix.contains(bankSearch, ignoreCase = true)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isFirstRun) "Set Up OfflinePay" else "Bank, SIM & Permissions",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    if (!isFirstRun) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Image(
                                painter = painterResource(id = R.drawable.img_offline_hero),
                                contentDescription = "Offline UPI payments banner",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(146.dp),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(146.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.20f),
                                                Color.Black.copy(alpha = 0.72f)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = "Pay Without Internet",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Select your bank-linked SIM & permissions once. Everything stays on your phone.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }

                // SECTION 1: PERMISSIONS
                item {
                    SectionCard(
                        stepNumber = "1",
                        title = "Device Permissions",
                        subtitle = "Needed for QR camera, *99# / 123Pay calls, SIM detection & bank SMS confirmation."
                    ) {
                        PermissionRowItem(
                            icon = Icons.Filled.CameraAlt,
                            title = "Camera",
                            description = "Scan merchant UPI QR codes",
                            granted = permissionStatus.cameraGranted
                        )
                        PermissionRowItem(
                            icon = Icons.Filled.Call,
                            title = "Place Phone Calls",
                            description = "Dial *99# USSD and UPI 123Pay IVR",
                            granted = permissionStatus.callPhoneGranted
                        )
                        PermissionRowItem(
                            icon = Icons.Filled.PhoneAndroid,
                            title = "Phone & SIM State",
                            description = "Detect dual SIMs & track active 123Pay call",
                            granted = permissionStatus.readPhoneStateGranted
                        )
                        PermissionRowItem(
                            icon = Icons.Filled.Sms,
                            title = "Bank Confirmation SMS",
                            description = "Auto-detect debit confirmation & UTR offline",
                            granted = permissionStatus.receiveSmsGranted && permissionStatus.readSmsGranted
                        )
                        PermissionRowItem(
                            icon = Icons.Filled.Notifications,
                            title = "Call Guide Notifications",
                            description = "Keep 123Pay steps visible during calls",
                            granted = permissionStatus.notificationsGranted
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        if (!permissionStatus.allCorePaymentPermissionsGranted || !permissionStatus.notificationsGranted) {
                            Button(
                                onClick = {
                                    multiPermissionLauncher.launch(PermissionHelper.requiredSetupPermissions())
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grant_permissions_button")
                            ) {
                                Text("Grant Offline Payment Permissions")
                            }
                        } else {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = StatusConfirmedBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = StatusConfirmed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "All offline payment permissions are ready",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = StatusConfirmed
                                    )
                                }
                            }
                        }
                    }
                }

                // SECTION 2: SIM SELECTION
                item {
                    SectionCard(
                        stepNumber = "2",
                        title = "Choose Bank-Registered SIM",
                        subtitle = "UPI *99# and 123Pay only work from the SIM linked to your bank account."
                    ) {
                        if (activeSims.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                activeSims.forEach { sim ->
                                    val isSelected = sim.subscriptionId == selectedSimId
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.small)
                                            .clickable {
                                                selectedSimId = sim.subscriptionId
                                                manualSimSlotIndex = sim.slotIndex
                                            }
                                            .testTag("sim_option_${sim.slotIndex}"),
                                        shape = MaterialTheme.shapes.small,
                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.SimCard,
                                                contentDescription = null,
                                                tint = if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = sim.label,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (!sim.phoneNumberHint.isNullOrBlank()) {
                                                    Text(
                                                        text = sim.phoneNumberHint,
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            fontFamily = JetBrainsMonoFamily
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = if (permissionStatus.readPhoneStateGranted) {
                                    "No active SIM detected right now. Choose your preferred SIM slot:"
                                } else {
                                    "Grant Phone permission above to auto-detect SIM names, or choose SIM slot manually:"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(0, 1).forEach { slot ->
                                    FilterChip(
                                        selected = manualSimSlotIndex == slot,
                                        onClick = {
                                            manualSimSlotIndex = slot
                                            selectedSimId = -1
                                        },
                                        label = { Text("SIM ${slot + 1}") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.SimCard,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        modifier = Modifier.testTag("manual_sim_${slot}")
                                    )
                                }
                            }
                        }
                    }
                }

                // SECTION 3: BANK SELECTION
                item {
                    SectionCard(
                        stepNumber = "3",
                        title = "Select Your Bank",
                        subtitle = "Used for SMS confirmation matching and first-time *99# IFSC registration."
                    ) {
                        OutlinedTextField(
                            value = bankSearch,
                            onValueChange = { bankSearch = it },
                            placeholder = { Text("Search bank or IFSC (e.g. SBI, HDFC, UTIB)") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredBanks.forEach { bank ->
                                val selected = selectedBankCode == bank.code
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedBankCode = bank.code
                                        customBankName = bank.name
                                        customIfsc = bank.ifscPrefix
                                    },
                                    label = { Text("${bank.shortName} (${bank.ifscPrefix})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("bank_chip_${bank.code}")
                                )
                            }
                            FilterChip(
                                selected = selectedBankCode == "CUSTOM",
                                onClick = {
                                    selectedBankCode = "CUSTOM"
                                    if (IndianBanks.findByCode(prefs.selectedBankCode) != null) {
                                        customBankName = ""
                                        customIfsc = ""
                                    }
                                },
                                label = { Text("Other Bank") }
                            )
                        }

                        if (selectedBankCode == "CUSTOM") {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = customBankName,
                                onValueChange = { customBankName = it },
                                label = { Text("Bank Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = customIfsc,
                                onValueChange = { customIfsc = it.uppercase().take(4) },
                                label = { Text("First 4 letters of IFSC (e.g. SBIN)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // SECTION 4: FIRST-TIME REGISTRATION HELP & LANGUAGE
                item {
                    SectionCard(
                        stepNumber = "4",
                        title = "Language & First-Time Activation",
                        subtitle = "If you have never used *99# or 123Pay before, link your debit card & set your UPI PIN once."
                    ) {
                        Text(
                            text = "Preferred USSD / IVR Language",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IndianBanks.ussdLanguages.take(6).forEach { lang ->
                                FilterChip(
                                    selected = selectedLanguage == lang,
                                    onClick = { selectedLanguage = lang },
                                    label = { Text(lang) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Default 123Pay Voice Number",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        IndianBanks.ivrNumbers.forEach { ivr ->
                            val selected = selectedIvrNumber == ivr.dialNumber
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { selectedIvrNumber = ivr.dialNumber },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = if (selected) MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${ivr.displayNumber} • ${ivr.label}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = ivr.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onTestUssdRegistration,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Dialpad, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Dial *99# Setup")
                            }
                            OutlinedButton(
                                onClick = { onTest123PayRegistration(selectedIvrNumber) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Call 123Pay")
                            }
                        }
                    }
                }

                // SAVE BUTTON
                item {
                    val chosenSim = activeSims.firstOrNull { it.subscriptionId == selectedSimId }
                    Button(
                        onClick = {
                            onSaveSetup(
                                selectedBankCode,
                                customBankName.ifBlank { "My Bank" },
                                customIfsc.ifBlank { "UPI" },
                                chosenSim,
                                manualSimSlotIndex,
                                selectedIvrNumber,
                                selectedLanguage
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("save_setup_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Filled.AccountBalance, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isFirstRun) "Save & Start Paying Offline" else "Save Changes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    stepNumber: String,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stepNumber,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun PermissionRowItem(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = if (granted) StatusConfirmedBg else StatusPendingBg
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                    contentDescription = if (granted) "Granted" else "Needed",
                    tint = if (granted) StatusConfirmed else StatusPending,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (granted) "Ready" else "Needed",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (granted) StatusConfirmed else StatusPending
                )
            }
        }
    }
}
