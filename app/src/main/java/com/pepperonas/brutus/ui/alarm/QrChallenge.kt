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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import androidx.compose.ui.res.stringResource
import com.pepperonas.brutus.R

@Composable
fun QrChallenge(
    expectedQrData: String,
    onComplete: () -> Unit,
    /** No camera (permission denied, camera failed): the alarm swaps in math instead of trapping the user. */
    onUseMathInstead: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var scannedWrong by remember { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }
    // Until the camera delivers frames the preview is black; the expressive loading indicator
    // says "starting the camera" instead of looking broken.
    var streaming by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Owned by the composition so they can be shut down when the challenge
    // leaves the screen — otherwise the camera keeps streaming until the
    // hosting activity dies.
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
        )
    }
    val cameraProviderRef = remember { arrayOfNulls<ProcessCameraProvider>(1) }
    // Multiple frames can be in flight when the right code is scanned; make
    // sure onComplete fires exactly once (a double-fire would skip the next
    // challenge in the sequence).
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
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.qr_title),
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.qr_instruction),
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.7f)
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (hasCameraPermission && !cameraFailed) {
            // Target frame: expressive squircle, wrong scans flash the border
            // toward error before it settles back.
            val borderColor by androidx.compose.animation.animateColorAsState(
                targetValue = if (scannedWrong) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.tertiary,
                animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                label = "qrBorder"
            )
            Box(
                modifier = Modifier
                    .size(280.dp)
                    .border(3.dp, borderColor, MaterialTheme.shapes.extraLarge),
                contentAlignment = Alignment.Center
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
                                                imageProxy.imageInfo.rotationDegrees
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
                                    imageAnalysis
                                )
                            } catch (e: Exception) {
                                Log.e("QrChallenge", "Camera bind failed", e)
                                cameraFailed = true
                            }
                        }, ContextCompat.getMainExecutor(ctx))

                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = !streaming,
                    exit = androidx.compose.animation.fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
                ) {
                    androidx.compose.material3.LoadingIndicator(color = MaterialTheme.colorScheme.tertiary)
                }
            }

            if (scannedWrong) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.qr_wrong),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
            // Without a camera the alarm must still be solvable: the user may grant the permission
            // now, or solve math problems in the QR code's place. Back is blocked while ringing, so a
            // bare message here would leave only force-stopping the app.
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
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                if (!cameraFailed) {
                    androidx.compose.material3.Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.qr_allow_camera)) }
                }
                androidx.compose.material3.FilledTonalButton(
                    onClick = onUseMathInstead,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.qr_use_math_instead)) }
            }
        }
    }
}
