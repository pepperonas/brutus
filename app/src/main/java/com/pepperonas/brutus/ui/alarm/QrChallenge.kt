@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.pepperonas.brutus.ui.alarm

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.pepperonas.brutus.R
import com.pepperonas.brutus.ui.theme.rememberReducedMotion
import com.pepperonas.brutus.util.rememberBrutusHaptics
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

@Composable
fun QrChallenge(
    expectedQrData: String,
    onComplete: () -> Unit,
    /** No camera (permission denied, camera failed): the alarm swaps in math instead of trapping the user. */
    onUseMathInstead: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = rememberBrutusHaptics()
    val reducedMotion = rememberReducedMotion()
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var scannedWrong by remember { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }
    var streaming by remember { mutableStateOf(false) }

    // Auto-reset wrong-QR highlight after 2.5 s so the viewfinder settles back calmly.
    LaunchedEffect(scannedWrong) {
        if (scannedWrong) {
            haptics.reject()
            delay(2500L)
            scannedWrong = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
        )
    }
    val cameraProviderRef = remember { arrayOfNulls<ProcessCameraProvider>(1) }
    val completed = remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose {
            cameraProviderRef[0]?.unbindAll()
            analysisExecutor.shutdown()
            scanner.close()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.qr_title),
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.qr_instruction),
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.7f),
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (hasCameraPermission && !cameraFailed) {
            val borderColor by animateColorAsState(
                targetValue = if (scannedWrong) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.tertiary,
                animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.defaultEffectsSpec(),
                label = "qrBorder",
            )
            // Subtle scanning beam drawn in drawWithContent (zero recomposition; static/hidden when reduced motion).
            val scanFraction = if (streaming && !reducedMotion) {
                rememberInfiniteTransition(label = "qrScanLine").animateFloat(
                    initialValue = 0.12f,
                    targetValue = 0.88f,
                    animationSpec = infiniteRepeatable(
                        tween(1800, easing = FastOutSlowInEasing),
                        RepeatMode.Reverse,
                    ),
                    label = "scanY",
                )
            } else null

            Box(
                modifier = Modifier
                    .size(280.dp)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .border(3.dp, borderColor, MaterialTheme.shapes.extraLarge)
                    .drawWithContent {
                        drawContent()
                        val frac = scanFraction?.value
                        if (frac != null) {
                            val y = size.height * frac
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    listOf(Color.Transparent, borderColor.copy(alpha = 0.85f), Color.Transparent)
                                ),
                                start = Offset(16.dp.toPx(), y),
                                end = Offset(size.width - 16.dp.toPx(), y),
                                strokeWidth = 2.5.dp.toPx(),
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

                        cameraProviderFuture.addListener({
                            val cameraProvider = cameraProviderFuture.get()
                            cameraProviderRef[0] = cameraProvider

                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            previewView.previewStreamState.observe(lifecycleOwner) { state ->
                                streaming = state == PreviewView.StreamState.STREAMING
                            }

                            val imageAnalysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { analysis ->
                                    analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                        @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
                                        val mediaImage = imageProxy.image
                                        if (mediaImage != null && !completed.value) {
                                            val inputImage = InputImage.fromMediaImage(
                                                mediaImage,
                                                imageProxy.imageInfo.rotationDegrees,
                                            )
                                            scanner.process(inputImage)
                                                .addOnSuccessListener { barcodes ->
                                                    for (barcode in barcodes) {
                                                        val value = barcode.rawValue ?: continue
                                                        if (value == expectedQrData) {
                                                            if (!completed.value) {
                                                                completed.value = true
                                                                onComplete()
                                                            }
                                                            return@addOnSuccessListener
                                                        } else {
                                                            scannedWrong = true
                                                        }
                                                    }
                                                }
                                                .addOnCompleteListener {
                                                    imageProxy.close()
                                                }
                                        } else {
                                            imageProxy.close()
                                        }
                                    }
                                }

                            try {
                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    imageAnalysis,
                                )
                            } catch (e: Exception) {
                                Log.e("QrChallenge", "Camera bind failed", e)
                                cameraFailed = true
                            }
                        }, ContextCompat.getMainExecutor(ctx))

                        previewView
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = !streaming,
                    exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
                ) {
                    LoadingIndicator(color = MaterialTheme.colorScheme.tertiary)
                }
            }

            AnimatedVisibility(
                visible = scannedWrong,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                Text(
                    text = stringResource(R.string.qr_wrong),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.08f), MaterialTheme.shapes.extraLarge)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(
                        if (cameraFailed) R.string.qr_camera_failed else R.string.qr_permission_required
                    ),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                if (!cameraFailed) {
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.qr_allow_camera)) }
                }
                FilledTonalButton(
                    onClick = onUseMathInstead,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.qr_use_math_instead)) }
            }
        }
    }
}
