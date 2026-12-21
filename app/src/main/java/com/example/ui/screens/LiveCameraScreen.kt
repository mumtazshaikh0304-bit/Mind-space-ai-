package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FileShareUtils
import com.example.data.VoiceAssistantManager
import com.example.ui.StudioTextState
import com.example.ui.theme.VoiceEmerald
import com.example.ui.theme.VoiceEmeraldGlow
import kotlin.math.max

private const val TAG = "LiveCameraScreen"

@Composable
fun LiveCameraScreen(
    voiceManager: VoiceAssistantManager,
    selectedLanguage: String,
    answerState: StudioTextState,
    voicePitch: Float,
    voiceRate: Float,
    onAskFrame: (prompt: String, frame: Bitmap, onComplete: (String) -> Unit) -> Unit,
    onClearAnswer: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler {
        voiceManager.stopListening()
        voiceManager.stopSpeaking()
        onBack()
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    var pendingVoiceAsk by remember { mutableStateOf(false) }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (!granted) pendingVoiceAsk = false
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var autoSpeak by remember { mutableStateOf(true) }
    var liveLoopEnabled by remember { mutableStateOf(false) }
    var questionText by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val isListening by voiceManager.isListening.collectAsStateWithLifecycle()
    val isSpeaking by voiceManager.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by voiceManager.partialTranscript.collectAsStateWithLifecycle()

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            liveLoopEnabled = false
            voiceManager.stopListening()
            voiceManager.stopSpeaking()
        }
    }

    LaunchedEffect(hasCameraPermission, lensFacing) {
        if (!hasCameraPermission) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()
                cameraProvider.unbindAll()
                val cam = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview)
                boundCamera = cam
                torchEnabled = false
            } catch (e: Exception) {
                Log.e(TAG, "CameraX bind failed", e)
                localError = e.localizedMessage ?: "Unable to start camera preview."
            }
        }, ContextCompat.getMainExecutor(context))
    }

    var startVoiceLoopRef by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun captureFrameAndAsk(prompt: String) {
        localError = null
        val raw = previewView.bitmap
        if (raw == null) {
            localError = "Camera frame is not ready yet. Please wait a second and try again."
            return
        }
        val maxDim = 1024
        val largest = max(raw.width, raw.height)
        val scaled = if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest.toFloat()
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).toInt().coerceAtLeast(1),
                (raw.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            raw
        }
        onAskFrame(prompt, scaled) { finalAnswer ->
            if (autoSpeak && finalAnswer.isNotBlank()) {
                voiceManager.speak(
                    text = finalAnswer,
                    pitch = voicePitch,
                    rate = voiceRate,
                    language = selectedLanguage,
                    onDone = {
                        if (liveLoopEnabled) {
                            previewView.postDelayed({
                                if (liveLoopEnabled) startVoiceLoopRef?.invoke()
                            }, 650L)
                        }
                    }
                )
            } else if (liveLoopEnabled) {
                previewView.postDelayed({
                    if (liveLoopEnabled) startVoiceLoopRef?.invoke()
                }, 800L)
            }
        }
    }

    fun startVoiceQuestion() {
        if (!hasAudioPermission) {
            pendingVoiceAsk = true
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        localError = null
        voiceManager.stopSpeaking()
        voiceManager.startListening(
            language = selectedLanguage,
            onFinalResult = { spoken ->
                if (spoken.isNotBlank()) {
                    questionText = spoken
                    captureFrameAndAsk(spoken)
                }
            },
            onError = { err ->
                localError = err
                if (liveLoopEnabled && err.contains("No speech", ignoreCase = true)) {
                    previewView.postDelayed({
                        if (liveLoopEnabled) startVoiceLoopRef?.invoke()
                    }, 900L)
                }
            }
        )
    }

    startVoiceLoopRef = ::startVoiceQuestion

    LaunchedEffect(hasAudioPermission, pendingVoiceAsk) {
        if (hasAudioPermission && pendingVoiceAsk) {
            pendingVoiceAsk = false
            startVoiceQuestion()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (hasCameraPermission) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Rounded.PhotoCamera,
                    contentDescription = "Camera access required",
                    tint = VoiceEmeraldGlow,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Live Camera AI",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Allow camera permission to show objects, homework, text, or scenes and ask Mind Space Ai live questions by voice or text.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier.testTag("grant_camera_permission_button")
                ) {
                    Text("Allow Camera")
                }
            }
        }

        // Top gradient scrim + controls
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                    )
                )
                .align(Alignment.TopCenter)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f)
            ) {
                IconButton(
                    onClick = {
                        voiceManager.stopListening()
                        voiceManager.stopSpeaking()
                        onBack()
                    },
                    modifier = Modifier.testTag("live_camera_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.5f),
                modifier = Modifier.border(1.dp, VoiceEmerald.copy(alpha = 0.55f), RoundedCornerShape(50))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val statusLabel = when {
                        isListening -> "Listening..."
                        answerState is StudioTextState.Loading -> "Analyzing..."
                        isSpeaking -> "Speaking..."
                        liveLoopEnabled -> "Live Loop ON"
                        else -> "Live Camera AI"
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isListening -> Color(0xFFFF5252)
                                    liveLoopEnabled || hasCameraPermission -> VoiceEmeraldGlow
                                    else -> Color.Gray
                                }
                            )
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                    IconButton(
                        onClick = {
                            val next = !torchEnabled
                            if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                                boundCamera?.cameraControl?.enableTorch(next)
                                torchEnabled = next
                            }
                        }
                    ) {
                        Icon(
                            if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                            contentDescription = "Toggle flash",
                            tint = if (torchEnabled) VoiceEmeraldGlow else Color.White
                        )
                    }
                }
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                    IconButton(
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        }
                    ) {
                        Icon(
                            Icons.Rounded.Cameraswitch,
                            contentDescription = "Switch camera",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        // Bottom gradient scrim + answer overlay + controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.78f),
                            Color.Black.copy(alpha = 0.94f)
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Live speech transcript while listening
            if (isListening || partialTranscript.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VoiceEmerald.copy(alpha = 0.25f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, VoiceEmeraldGlow.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = partialTranscript.ifBlank { "Listening... speak your question about what you're showing." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            if (!localError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = localError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { localError = null }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // AI Answer card
            when (answerState) {
                StudioTextState.Idle -> {}
                StudioTextState.Loading -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF0E1B19).copy(alpha = 0.92f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = VoiceEmeraldGlow,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Analyzing camera view...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                    }
                }
                is StudioTextState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.95f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = answerState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is StudioTextState.Streaming, is StudioTextState.Success -> {
                    val replyText = when (answerState) {
                        is StudioTextState.Streaming -> answerState.text
                        is StudioTextState.Success -> answerState.text
                        else -> ""
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF0E1B19).copy(alpha = 0.92f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, VoiceEmerald.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = replyText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        if (isSpeaking) voiceManager.stopSpeaking()
                                        else voiceManager.speak(replyText, voicePitch, voiceRate, selectedLanguage)
                                    }
                                ) {
                                    Icon(
                                        if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = if (isSpeaking) "Stop speaking" else "Read answer aloud",
                                        tint = VoiceEmeraldGlow
                                    )
                                }
                                IconButton(onClick = { FileShareUtils.copyToClipboard(context, "Live Camera Answer", replyText) }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy answer", tint = Color.White)
                                }
                                IconButton(onClick = { FileShareUtils.shareText(context, "Mind Space Ai Camera Answer", replyText) }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share answer", tint = Color.White)
                                }
                                IconButton(onClick = {
                                    voiceManager.stopSpeaking()
                                    onClearAnswer()
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close answer", tint = Color.White.copy(alpha = 0.75f))
                                }
                            }
                        }
                    }
                }
            }

            // Quick visual prompts + Hands-Free Live Loop
            val quickPrompts = listOf(
                "Live Loop: ${if (liveLoopEnabled) "ON" else "OFF"}" to "__LOOP__",
                "What is this?" to "Identify what you see in this camera view and explain it clearly.",
                "Translate text" to "Read and translate any visible text in this image into English and Roman Urdu.",
                "Solve problem" to "If this shows a math, science, or homework problem, solve it step by step.",
                "Auto-speak: ${if (autoSpeak) "ON" else "OFF"}" to ""
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPrompts.forEach { (label, prompt) ->
                    val highlighted = (label.startsWith("Live Loop") && liveLoopEnabled) ||
                        (label.startsWith("Auto-speak") && autoSpeak)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (highlighted) VoiceEmerald.copy(alpha = 0.42f)
                        else Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (highlighted) VoiceEmeraldGlow else Color.White.copy(alpha = 0.22f),
                                RoundedCornerShape(50)
                            )
                            .clickable {
                                when (prompt) {
                                    "__LOOP__" -> {
                                        val next = !liveLoopEnabled
                                        liveLoopEnabled = next
                                        if (next) {
                                            autoSpeak = true
                                            if (hasCameraPermission) startVoiceQuestion()
                                        } else {
                                            voiceManager.stopListening()
                                            voiceManager.stopSpeaking()
                                        }
                                    }
                                    "" -> autoSpeak = !autoSpeak
                                    else -> if (hasCameraPermission) captureFrameAndAsk(prompt)
                                }
                            }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Ask by text / Snap / Ask by voice row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = questionText,
                    onValueChange = { questionText = it },
                    placeholder = { Text("Ask about what you see...", color = Color.White.copy(alpha = 0.6f)) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = VoiceEmeraldGlow,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                        focusedContainerColor = Color.Black.copy(alpha = 0.55f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.45f)
                    ),
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (hasCameraPermission) {
                                    val q = questionText.trim().ifBlank {
                                        "Describe what is in front of the camera and give useful details."
                                    }
                                    captureFrameAndAsk(q)
                                }
                            },
                            modifier = Modifier.testTag("live_camera_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send camera question", tint = VoiceEmeraldGlow)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_camera_question_input")
                )

                // Voice Ask button
                Surface(
                    shape = CircleShape,
                    color = if (isListening) Color(0xFFE53935) else VoiceEmerald,
                    modifier = Modifier
                        .size(52.dp)
                        .clickable {
                            if (isListening) voiceManager.stopListening()
                            else if (hasCameraPermission) startVoiceQuestion()
                        }
                        .testTag("live_camera_voice_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isListening) "Stop listening" else "Ask by voice",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}
