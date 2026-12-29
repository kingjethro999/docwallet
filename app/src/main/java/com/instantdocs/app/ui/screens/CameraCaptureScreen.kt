package com.instantdocs.app.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.instantdocs.app.scanner.OpenCvEngine
import com.instantdocs.app.scanner.normalizeExifToJpegFile
import com.instantdocs.app.ui.components.AppleActivityIndicator
import com.instantdocs.app.ui.components.AppleContentUnavailable
import com.instantdocs.app.ui.components.AppleNavIconButton
import com.instantdocs.app.ui.components.AppleNavTextButton
import com.instantdocs.app.ui.components.appleImmediatePress
import com.instantdocs.app.ui.icons.AppleSymbols
import com.instantdocs.app.ui.theme.AppleMotion
import com.instantdocs.app.ui.theme.AppleRadii
import com.instantdocs.app.ui.theme.AppleSpacing
import com.instantdocs.app.ui.theme.AppleTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

/**
 * Full-screen Apple HIG CameraX document capture view.
 * Warms OpenCV lazily in the background after entering capture so cold start stays zero-impact.
 */
@Composable
fun CameraCaptureScreen(
    existingPageCount: Int,
    onCaptured: (File) -> Unit,
    onDoneMultiPage: () -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val reduceMotion = AppleTheme.reduceMotion

    val capturesDir = remember { File(context.cacheDir, "captures").apply { mkdirs() } }
    val captureExecutor = remember { Executors.newSingleThreadExecutor() }

    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var cameraFailed by remember { mutableStateOf(false) }
    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_AUTO) }
    var capturing by remember { mutableStateOf(false) }
    var shutterFlash by remember { mutableStateOf(false) }

    val hasFlash = boundCamera?.cameraInfo?.hasFlashUnit() ?: true

    // Lazy background warm-up so corner detection feels instant after shutter press.
    LaunchedEffect(Unit) {
        OpenCvEngine.warmUp()
    }

    LaunchedEffect(flashMode, imageCapture) {
        imageCapture?.flashMode = flashMode
    }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var providerRef: ProcessCameraProvider? = null
        val preview =
            Preview.Builder().build().apply {
                setSurfaceProvider { request -> surfaceRequest = request }
            }
        val captureUseCase =
            ImageCapture
                .Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setFlashMode(flashMode)
                .build()

        val listener =
            Runnable {
                try {
                    val provider = providerFuture.get()
                    providerRef = provider
                    provider.unbindAll()
                    val camera =
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            captureUseCase,
                        )
                    boundCamera = camera
                    imageCapture = captureUseCase
                    cameraFailed = false
                } catch (_: Exception) {
                    cameraFailed = true
                }
            }
        providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            runCatching { providerRef?.unbindAll() }
            captureExecutor.shutdown()
        }
    }

    LaunchedEffect(shutterFlash) {
        if (shutterFlash) {
            delay(110L)
            shutterFlash = false
        }
    }

    val photoPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    capturing = true
                    val normalized = copyAndNormalizeUri(context, uri, capturesDir)
                    capturing = false
                    if (normalized != null) {
                        onCaptured(normalized)
                    }
                }
            }
        }

    fun takePhoto() {
        val useCase = imageCapture ?: return
        if (capturing) return
        capturing = true
        shutterFlash = true
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

        val rawFile = File(capturesDir, "raw_${System.currentTimeMillis()}.jpg")
        val normalizedFile = File(capturesDir, "scan_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(rawFile).build()

        useCase.takePicture(
            outputOptions,
            captureExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    scope.launch {
                        val ready =
                            withContext(Dispatchers.IO) {
                                val ok = normalizeExifToJpegFile(rawFile, normalizedFile, maxDim = 3200, quality = 92)
                                if (ok) {
                                    runCatching { rawFile.delete() }
                                    normalizedFile
                                } else {
                                    rawFile.takeIf { it.exists() && it.length() > 0L }
                                }
                            }
                        capturing = false
                        if (ready != null) {
                            onCaptured(ready)
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    runCatching { rawFile.delete() }
                    capturing = false
                }
            },
        )
    }

    BackHandler(enabled = !capturing) { onCancel() }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black),
    ) {
        if (cameraFailed) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                AppleTheme(darkTheme = true, reduceMotion = reduceMotion) {
                    AppleContentUnavailable(
                        icon = AppleSymbols.Camera,
                        title = "Camera Unavailable",
                        description = "Choose a photo from your library to crop and enhance it offline.",
                        actionLabel = "Choose Photo",
                        onAction = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    )
                }
            }
        } else {
            val request = surfaceRequest
            if (request != null) {
                CameraXViewfinder(
                    surfaceRequest = request,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Subtle corner document framing guides
            Canvas(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp, vertical = 128.dp),
            ) {
                val len = 30.dp.toPx()
                val stroke = 2.5.dp.toPx()
                val guideColor = Color.White.copy(alpha = 0.72f)
                val w = size.width
                val h = size.height

                // Top-left
                drawLine(guideColor, Offset(0f, 0f), Offset(len, 0f), stroke, cap = StrokeCap.Round)
                drawLine(guideColor, Offset(0f, 0f), Offset(0f, len), stroke, cap = StrokeCap.Round)
                // Top-right
                drawLine(guideColor, Offset(w, 0f), Offset(w - len, 0f), stroke, cap = StrokeCap.Round)
                drawLine(guideColor, Offset(w, 0f), Offset(w, len), stroke, cap = StrokeCap.Round)
                // Bottom-left
                drawLine(guideColor, Offset(0f, h), Offset(len, h), stroke, cap = StrokeCap.Round)
                drawLine(guideColor, Offset(0f, h), Offset(0f, h - len), stroke, cap = StrokeCap.Round)
                // Bottom-right
                drawLine(guideColor, Offset(w, h), Offset(w - len, h), stroke, cap = StrokeCap.Round)
                drawLine(guideColor, Offset(w, h), Offset(w, h - len), stroke, cap = StrokeCap.Round)
            }
        }

        // Shutter blink feedback
        AnimatedVisibility(
            visible = shutterFlash,
            enter = fadeIn(tween(30)),
            exit = fadeOut(tween(110)),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.45f)),
            )
        }

        // Top translucent bar
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.48f))
                    .statusBarsPadding()
                    .heightIn(min = AppleSpacing.navBarHeight)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppleNavTextButton(
                label = "Cancel",
                onClick = onCancel,
                enabled = !capturing,
                tint = Color.White,
            )

            Box(
                modifier =
                    Modifier
                        .clip(AppleRadii.pill)
                        .background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = if (existingPageCount > 0) "Page ${existingPageCount + 1}" else "Scan Document",
                    style = AppleTheme.typography.caption1.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
            }

            if (hasFlash && !cameraFailed) {
                val flashIcon =
                    if (flashMode == ImageCapture.FLASH_MODE_OFF) {
                        AppleSymbols.FlashSlash
                    } else {
                        AppleSymbols.Flash
                    }
                val flashLabel =
                    when (flashMode) {
                        ImageCapture.FLASH_MODE_ON -> "Flash On"
                        ImageCapture.FLASH_MODE_AUTO -> "Flash Auto"
                        else -> "Flash Off"
                    }
                val flashTint =
                    if (flashMode == ImageCapture.FLASH_MODE_ON) {
                        AppleTheme.colors.accent
                    } else {
                        Color.White
                    }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (flashMode == ImageCapture.FLASH_MODE_AUTO) {
                        Text(
                            text = "A",
                            style = AppleTheme.typography.caption2.copy(fontWeight = FontWeight.Bold),
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                    AppleNavIconButton(
                        icon = flashIcon,
                        contentDescription = flashLabel,
                        tint = flashTint,
                        onClick = {
                            flashMode =
                                when (flashMode) {
                                    ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                                    ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_OFF
                                    else -> ImageCapture.FLASH_MODE_AUTO
                                }
                        },
                    )
                }
            } else {
                Spacer(Modifier.width(AppleSpacing.minTouchTarget))
            }
        }

        // Bottom camera controls
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.56f))
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp, vertical = 22.dp)
                    .align(Alignment.BottomCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Photo library shortcut
            val libInteraction = remember { MutableInteractionSource() }
            val libPressed by libInteraction.collectIsPressedAsState()
            var libImmediate by remember { mutableStateOf(false) }
            Box(
                modifier =
                    Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .appleImmediatePress(enabled = !capturing) { libImmediate = it }
                        .clickable(
                            interactionSource = libInteraction,
                            indication = null,
                            enabled = !capturing,
                            role = Role.Button,
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        ).alpha(if (libPressed || libImmediate) 0.35f else 1f)
                        .semantics { contentDescription = "Choose photo" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(AppleSymbols.PhotoOnRectangle),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }

            // Shutter button
            val shutterInteraction = remember { MutableInteractionSource() }
            val shutterPressed by shutterInteraction.collectIsPressedAsState()
            var shutterImmediate by remember { mutableStateOf(false) }
            val shutterActive = !capturing && !cameraFailed && (shutterPressed || shutterImmediate)
            val shutterScale by animateFloatAsState(
                targetValue = if (shutterActive && !reduceMotion) 0.90f else 1f,
                animationSpec = if (reduceMotion) tween(0) else AppleMotion.pressSpring(),
                label = "shutterScale",
            )
            Box(
                modifier =
                    Modifier
                        .size(74.dp)
                        .graphicsLayer {
                            scaleX = shutterScale
                            scaleY = shutterScale
                        }.clip(CircleShape)
                        .border(3.5.dp, Color.White, CircleShape)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(
                            if (cameraFailed) {
                                Color.White.copy(alpha = 0.3f)
                            } else {
                                Color.White
                            },
                        ).appleImmediatePress(enabled = !capturing && !cameraFailed) { shutterImmediate = it }
                        .clickable(
                            interactionSource = shutterInteraction,
                            indication = null,
                            enabled = !capturing && !cameraFailed,
                            role = Role.Button,
                            onClick = { takePhoto() },
                        ).semantics { contentDescription = "Capture document" },
                contentAlignment = Alignment.Center,
            ) {
                if (capturing) {
                    AppleActivityIndicator(color = Color.Black, size = 24.dp)
                }
            }

            // Multi-page done shortcut or spacer to keep shutter centered
            if (existingPageCount > 0) {
                val doneInteraction = remember { MutableInteractionSource() }
                val donePressed by doneInteraction.collectIsPressedAsState()
                var doneImmediate by remember { mutableStateOf(false) }
                Box(
                    modifier =
                        Modifier
                            .heightIn(min = AppleSpacing.minTouchTarget)
                            .clip(AppleRadii.pill)
                            .background(AppleTheme.colors.accentFill)
                            .appleImmediatePress(enabled = !capturing) { doneImmediate = it }
                            .clickable(
                                interactionSource = doneInteraction,
                                indication = null,
                                enabled = !capturing,
                                role = Role.Button,
                                onClick = onDoneMultiPage,
                            ).alpha(if (donePressed || doneImmediate) 0.72f else 1f)
                            .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Done ($existingPageCount)",
                        style = AppleTheme.typography.footnote.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                    )
                }
            } else {
                Spacer(Modifier.size(50.dp))
            }
        }
    }
}

internal suspend fun copyAndNormalizeUri(
    context: Context,
    uri: Uri,
    capturesDir: File,
): File? =
    withContext(Dispatchers.IO) {
        val temp = File(capturesDir, "import_raw_${System.currentTimeMillis()}")
        val normalized = File(capturesDir, "import_${System.currentTimeMillis()}.jpg")
        try {
            val copied =
                context.contentResolver.openInputStream(uri)?.use { input ->
                    temp.outputStream().use { out -> input.copyTo(out) }
                    true
                } ?: false
            if (!copied || !temp.exists() || temp.length() == 0L) return@withContext null
            val ok = normalizeExifToJpegFile(temp, normalized, maxDim = 3200, quality = 92)
            if (ok) {
                runCatching { temp.delete() }
                normalized
            } else {
                temp
            }
        } catch (_: Exception) {
            runCatching { temp.delete() }
            runCatching { normalized.delete() }
            null
        }
    }
