package com.example.ui.screens

import android.Manifest
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.UpiPaymentPayload
import com.example.domain.UpiUriParser
import com.example.platform.PermissionHelper
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrScannerScreen(
    onQrParsed: (UpiPaymentPayload) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(PermissionHelper.has(context, Manifest.permission.CAMERA))
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Point camera at any UPI QR code") }
    var showManualVpaDialog by remember { mutableStateOf(false) }
    var manualVpaInput by remember { mutableStateOf("") }
    var manualVpaError by remember { mutableStateOf<String?>(null) }

    val handledScan = remember { AtomicBoolean(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val inputImage = InputImage.fromFilePath(context, uri)
                barcodeScanner.process(inputImage)
                    .addOnSuccessListener { barcodes ->
                        val raw = barcodes.firstNotNullOfOrNull { it.rawValue }
                        val parsed = raw?.let { UpiUriParser.parse(it) }
                        if (parsed != null) {
                            if (handledScan.compareAndSet(false, true)) {
                                onQrParsed(parsed)
                            }
                        } else {
                            statusMessage = "No valid UPI QR found in that image."
                        }
                    }
                    .addOnFailureListener {
                        statusMessage = "Could not read QR from selected image."
                    }
            } catch (_: Exception) {
                statusMessage = "Unable to open selected image."
            }
        }
    }

    val cameraController = remember {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                cameraController.clearImageAnalysisAnalyzer()
                barcodeScanner.close()
            } catch (_: Exception) { }
        }
    }

    LaunchedEffect(hasCameraPermission) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Scan UPI QR (*99#)",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    if (hasCameraPermission) {
                        IconButton(
                            onClick = {
                                torchEnabled = !torchEnabled
                                cameraController.enableTorch(torchEnabled)
                            },
                            modifier = Modifier.testTag("torch_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                                contentDescription = if (torchEnabled) "Turn off torch" else "Turn on torch",
                                tint = Color.White
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black.copy(alpha = 0.65f)
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (hasCameraPermission) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            controller = cameraController
                            cameraController.bindToLifecycle(lifecycleOwner)
                            val executor = ContextCompat.getMainExecutor(ctx)
                            cameraController.setImageAnalysisAnalyzer(
                                executor,
                                MlKitAnalyzer(
                                    listOf(barcodeScanner),
                                    CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
                                    executor
                                ) { result ->
                                    val barcodes = result?.getValue(barcodeScanner).orEmpty()
                                    for (barcode in barcodes) {
                                        val raw = barcode.rawValue ?: continue
                                        val parsed = UpiUriParser.parse(raw)
                                        if (parsed != null) {
                                            if (handledScan.compareAndSet(false, true)) {
                                                onQrParsed(parsed)
                                            }
                                            break
                                        } else {
                                            statusMessage = "QR detected, but it is not a UPI payment QR."
                                        }
                                    }
                                }
                            )
                        }
                    },
                    onRelease = {
                        try {
                            cameraController.clearImageAnalysisAnalyzer()
                        } catch (e: Exception) {
                            Log.w("QrScanner", "Error releasing analyzer", e)
                        }
                    }
                )

                // Dark vignette + emerald corner reticle
                val accentColor = MaterialTheme.colorScheme.primary
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val boxSize = size.minDimension * 0.64f
                    val left = (size.width - boxSize) / 2f
                    val top = (size.height - boxSize) / 2.3f
                    val corner = 24.dp.toPx()

                    drawRect(color = Color.Black.copy(alpha = 0.52f))
                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = Offset(left, top),
                        size = Size(boxSize, boxSize),
                        cornerRadius = CornerRadius(corner, corner),
                        blendMode = BlendMode.Clear
                    )

                    val stroke = 4.dp.toPx()
                    val bracketLen = 36.dp.toPx()

                    // Top-left bracket
                    drawLine(accentColor, Offset(left, top + bracketLen), Offset(left, top), stroke, StrokeCap.Round)
                    drawLine(accentColor, Offset(left, top), Offset(left + bracketLen, top), stroke, StrokeCap.Round)
                    // Top-right bracket
                    drawLine(accentColor, Offset(left + boxSize - bracketLen, top), Offset(left + boxSize, top), stroke, StrokeCap.Round)
                    drawLine(accentColor, Offset(left + boxSize, top), Offset(left + boxSize, top + bracketLen), stroke, StrokeCap.Round)
                    // Bottom-left bracket
                    drawLine(accentColor, Offset(left, top + boxSize - bracketLen), Offset(left, top + boxSize), stroke, StrokeCap.Round)
                    drawLine(accentColor, Offset(left, top + boxSize), Offset(left + bracketLen, top + boxSize), stroke, StrokeCap.Round)
                    // Bottom-right bracket
                    drawLine(accentColor, Offset(left + boxSize - bracketLen, top + boxSize), Offset(left + boxSize, top + boxSize), stroke, StrokeCap.Round)
                    drawLine(accentColor, Offset(left + boxSize, top + boxSize - bracketLen), Offset(left + boxSize, top + boxSize), stroke, StrokeCap.Round)
                }
            } else {
                // Camera permission denied state
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Camera Permission Required",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Allow camera access to scan merchant UPI QR codes, or pick a QR image from your gallery.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                    ) {
                        Text("Allow Camera")
                    }
                }
            }

            // Bottom Action Controls (Gallery Photo Picker + Manual VPA)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_qr_image_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("From Gallery", color = Color.White)
                    }

                    Button(
                        onClick = { showManualVpaDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("manual_vpa_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Type UPI ID")
                    }
                }
            }
        }
    }

    if (showManualVpaDialog) {
        AlertDialog(
            onDismissRequest = { showManualVpaDialog = false },
            title = { Text("Enter UPI ID for *99#", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter a merchant or recipient UPI ID (e.g. shopname@okaxis).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = manualVpaInput,
                        onValueChange = {
                            manualVpaInput = it
                            manualVpaError = null
                        },
                        label = { Text("UPI ID (VPA)") },
                        singleLine = true,
                        isError = manualVpaError != null,
                        supportingText = manualVpaError?.let { err -> { Text(err) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = UpiUriParser.parse(manualVpaInput.trim())
                        if (parsed != null) {
                            showManualVpaDialog = false
                            onQrParsed(parsed)
                        } else {
                            manualVpaError = "Enter a valid UPI ID like name@bank"
                        }
                    }
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualVpaDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
