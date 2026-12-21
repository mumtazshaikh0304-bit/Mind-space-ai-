package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FileShareUtils
import com.example.data.VoiceAssistantManager
import com.example.ui.components.CreatorIdentityCard
import com.example.ui.theme.VoiceAbyss
import com.example.ui.theme.VoiceEmerald
import com.example.ui.theme.VoiceEmeraldGlow
import com.example.ui.theme.VoiceForest
import com.example.ui.theme.VoiceMint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen luminous emerald Voice Mode modeled directly after the user's Voice Mode reference image.
 */
@Composable
fun VoiceModeScreen(
    voiceManager: VoiceAssistantManager,
    selectedLanguage: String,
    voiceResponse: String,
    isThinking: Boolean,
    showsCreatorCard: Boolean,
    voiceError: String?,
    voicePitch: Float,
    voiceRate: Float,
    voiceAutoSpeak: Boolean,
    onAskVoice: (String, Bitmap?) -> Unit,
    onUpdateVoiceSettings: (Float, Float, Boolean) -> Unit,
    onVoiceError: (String?) -> Unit,
    onUseKeyboard: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isListening by voiceManager.isListening.collectAsStateWithLifecycle()
    val isSpeaking by voiceManager.isSpeaking.collectAsStateWithLifecycle()
    val rmsLevel by voiceManager.rmsLevel.collectAsStateWithLifecycle()
    val transcript by voiceManager.partialTranscript.collectAsStateWithLifecycle()

    var attachedImage by remember { mutableStateOf<Bitmap?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    val hintPhrases = remember {
        listOf(
            "I can explain anything in Roman Urdu",
            "I can write & debug Android code",
            "I can summarize photos & documents",
            "I can solve math & science step by step",
            "I can translate Urdu, Sindhi & English"
        )
    }
    var phraseIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3600)
            phraseIndex = (phraseIndex + 1) % hintPhrases.size
        }
    }

    val startVoiceCapture: () -> Unit = {
        onVoiceError(null)
        voiceManager.startListening(
            language = selectedLanguage,
            onFinalResult = { text ->
                onAskVoice(text, attachedImage)
                attachedImage = null
            },
            onError = { err ->
                voiceManager.stopSpeaking()
                onVoiceError(err)
            }
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                attachedImage = FileShareUtils.decodeScaledBitmap(context, uri)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceManager.stopListening()
        }
    }

    val infinite = rememberInfiniteTransition(label = "voicePlasma")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isListening || isSpeaking || isThinking) 3800 else 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isListening) 900 else 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val energy = (0.15f + rmsLevel * 0.85f + if (isSpeaking || isThinking) 0.45f else 0f).coerceIn(0.15f, 1.4f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0E3B27),
                        VoiceForest,
                        VoiceAbyss,
                        Color(0xFF020605)
                    )
                )
            )
    ) {
        // Soft atmospheric top-left emerald glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(VoiceEmerald.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.08f),
                    radius = size.minDimension * 0.85f
                ),
                radius = size.minDimension * 0.85f,
                center = Offset(size.width * 0.2f, size.height * 0.08f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top prompt & bold title matching IMG_240f6428-...
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 18.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = VoiceMint.copy(alpha = 0.85f))) {
                            append(
                                when {
                                    isListening -> "Listening in $selectedLanguage..."
                                    isThinking -> "Mind Space Ai is thinking"
                                    isSpeaking -> "Speaking response"
                                    else -> hintPhrases[phraseIndex]
                                }
                            )
                        }
                        withStyle(SpanStyle(color = VoiceEmeraldGlow, fontWeight = FontWeight.Bold)) {
                            append(" |")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = VoiceMint)) {
                            append("What ")
                        }
                        withStyle(SpanStyle(color = Color.White)) {
                            append("Can I Do for\n")
                        }
                        withStyle(SpanStyle(color = VoiceMint)) {
                            append("You ")
                        }
                        withStyle(SpanStyle(color = Color.White)) {
                            append("Today?")
                        }
                    },
                    style = MaterialTheme.typography.displayMedium,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                )
            }

            // Center luminous swirling emerald plasma orb
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(250.dp)
                        .clickable {
                            when {
                                isListening -> voiceManager.stopListening()
                                isSpeaking -> voiceManager.stopSpeaking()
                                else -> {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startVoiceCapture()
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }
                        .testTag("voice_orb_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val baseR = size.minDimension * 0.30f * pulse * (0.95f + energy * 0.08f)

                        // Deep luminous aura
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    VoiceEmerald.copy(alpha = 0.24f + energy * 0.10f),
                                    Color(0xFF00A86B).copy(alpha = 0.10f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = baseR * 1.95f
                            ),
                            radius = baseR * 1.95f,
                            center = center
                        )

                        // 6 layered swirling organic luminous plasma ribbons
                        for (ring in 0 until 6) {
                            val rot = phase * (if (ring % 2 == 0) 1f else -1.15f) + ring * 38f
                            val driftAngle = (phase + ring * 60f) * PI.toFloat() / 180f
                            val offsetX = cos(driftAngle) * (8f + ring * 2.5f) * energy
                            val offsetY = sin(driftAngle) * (8f + ring * 2.2f) * energy
                            val ringCenter = Offset(center.x + offsetX, center.y + offsetY)
                            val radius = baseR * (0.86f + (ring % 3) * 0.14f)

                            rotate(degrees = rot, pivot = ringCenter) {
                                val sweep = Brush.sweepGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Transparent,
                                        0.25f to VoiceEmerald.copy(alpha = 0.55f),
                                        0.52f to VoiceEmeraldGlow.copy(alpha = 0.95f),
                                        0.72f to VoiceMint.copy(alpha = 0.75f),
                                        1.0f to Color.Transparent
                                    ),
                                    center = ringCenter
                                )
                                drawCircle(
                                    brush = sweep,
                                    radius = radius,
                                    center = ringCenter,
                                    style = Stroke(
                                        width = (4.5f + (ring % 3) * 2.6f) * (0.9f + energy * 0.2f),
                                        cap = StrokeCap.Round
                                    )
                                )
                            }
                        }

                        // Soft dark void center matching reference
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF010805), Color.Transparent),
                                center = center,
                                radius = baseR * 0.80f
                            ),
                            radius = baseR * 0.80f,
                            center = center
                        )
                    }
                }

                // Live transcript / response overlay
                AnimatedVisibility(visible = transcript.isNotBlank() || voiceResponse.isNotBlank() || !voiceError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .border(1.dp, VoiceEmerald.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(14.dp)
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (attachedImage != null) {
                                Text(
                                    text = "Photo attached for voice question",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoiceMint
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            if (transcript.isNotBlank()) {
                                Text(
                                    text = "\"$transcript\"",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VoiceMint,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            if (voiceResponse.isNotBlank()) {
                                Text(
                                    text = voiceResponse.take(360) + if (voiceResponse.length > 360) "…" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.92f),
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (showsCreatorCard) {
                                Spacer(modifier = Modifier.height(10.dp))
                                CreatorIdentityCard()
                            }
                            if (!voiceError.isNullOrBlank()) {
                                Text(
                                    text = voiceError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFFCA5A5),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // Bottom "Use Keyboard" + 3-icon dock matching reference image
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier
                        .clickable { onUseKeyboard() }
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .testTag("voice_use_keyboard_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Use Keyboard",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.border(
                            1.dp,
                            if (attachedImage != null) VoiceEmerald else Color.White.copy(alpha = 0.12f),
                            RoundedCornerShape(16.dp)
                        )
                    ) {
                        IconButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("voice_attach_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "Attach photo for voice Q&A",
                                tint = if (attachedImage != null) VoiceEmeraldGlow else Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    // Glowing circular mini-orb trigger
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF072318))
                            .border(2.dp, VoiceEmeraldGlow, CircleShape)
                            .clickable {
                                when {
                                    isListening -> voiceManager.stopListening()
                                    isSpeaking -> voiceManager.stopSpeaking()
                                    else -> {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) startVoiceCapture()
                                        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            }
                            .testTag("voice_mic_trigger_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isListening || isSpeaking) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop voice interaction",
                                tint = VoiceEmeraldGlow,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            Canvas(modifier = Modifier.size(46.dp)) {
                                drawCircle(
                                    color = VoiceEmerald.copy(alpha = 0.7f),
                                    radius = size.minDimension * 0.44f,
                                    style = Stroke(width = 3f)
                                )
                                drawCircle(
                                    color = VoiceMint.copy(alpha = 0.6f),
                                    radius = size.minDimension * 0.36f,
                                    center = Offset(center.x + 2f, center.y - 2f),
                                    style = Stroke(width = 2f)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    ) {
                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier.testTag("voice_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Voice settings",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        var pitch by remember(voicePitch) { mutableFloatStateOf(voicePitch) }
        var rate by remember(voiceRate) { mutableFloatStateOf(voiceRate) }
        var autoSpeak by remember(voiceAutoSpeak) { mutableStateOf(voiceAutoSpeak) }

        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Voice Assistant Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto Speak Replies")
                        Switch(checked = autoSpeak, onCheckedChange = { autoSpeak = it })
                    }
                    Column {
                        Text("Voice Pitch (${String.format("%.2f", pitch)}x)")
                        Slider(
                            value = pitch,
                            onValueChange = { pitch = it },
                            valueRange = 0.75f..1.35f,
                            colors = SliderDefaults.colors(thumbColor = VoiceEmerald, activeTrackColor = VoiceEmerald)
                        )
                    }
                    Column {
                        Text("Speech Rate (${String.format("%.2f", rate)}x)")
                        Slider(
                            value = rate,
                            onValueChange = { rate = it },
                            valueRange = 0.75f..1.35f,
                            colors = SliderDefaults.colors(thumbColor = VoiceEmerald, activeTrackColor = VoiceEmerald)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateVoiceSettings(pitch, rate, autoSpeak)
                        showSettings = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettings = false }) { Text("Cancel") }
            }
        )
    }
}
