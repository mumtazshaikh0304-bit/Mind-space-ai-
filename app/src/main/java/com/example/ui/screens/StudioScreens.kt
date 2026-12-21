package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.FileShareUtils
import com.example.data.ImageAspectPreset
import com.example.ui.ImageStudioState
import com.example.ui.StudioTextState
import com.example.ui.theme.CodeFontFamily
import com.example.ui.theme.MindSpaceTokens
import kotlinx.coroutines.launch

@Composable
fun StudioScaffoldHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("studio_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Space")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StudioChipRow(
    items: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            val active = item == selected
            Surface(
                shape = RoundedCornerShape(50),
                color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .border(
                        1.dp,
                        if (active) MaterialTheme.colorScheme.primary else MindSpaceTokens.colors.subtleBorder,
                        RoundedCornerShape(50)
                    )
                    .clickable { onSelect(item) }
            ) {
                Text(
                    text = item,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun StudioTextOutputCard(
    state: StudioTextState,
    title: String = "AI Output",
    isCode: Boolean = false
) {
    val context = LocalContext.current
    when (state) {
        StudioTextState.Idle -> {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Enter your prompt above and tap Generate to see real-time AI output.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        StudioTextState.Loading -> {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Text("Generating with Mind Space Ai...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        is StudioTextState.Error -> {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        is StudioTextState.Streaming, is StudioTextState.Success -> {
            val content = when (state) {
                is StudioTextState.Streaming -> state.text
                is StudioTextState.Success -> state.text
                else -> ""
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (state is StudioTextState.Streaming) "$title • Streaming..." else title,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row {
                            IconButton(onClick = { FileShareUtils.copyToClipboard(context, title, content) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { FileShareUtils.shareText(context, title, content) }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = content,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = if (isCode) CodeFontFamily else MaterialTheme.typography.bodyMedium.fontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

// --- 1. IMAGE STUDIO (Real gemini-nano-banana-2.1) ---

@Composable
fun ImageStudioScreen(
    state: ImageStudioState,
    onGenerate: (String, String, ImageAspectPreset, Bitmap?) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var prompt by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("Photorealistic") }
    var aspect by remember { mutableStateOf(ImageAspectPreset.SQUARE) }
    var sourcePhoto by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch { sourcePhoto = FileShareUtils.decodeScaledBitmap(context, uri) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        StudioScaffoldHeader("Image Studio", "Generate & edit images with Nano Banana 2.1", onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Describe your image or edit instruction") },
                placeholder = { Text("Futuristic glass city over turquoise ocean at sunset...") },
                minLines = 3,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("image_prompt_input")
            )

            StudioChipRow(
                items = listOf("Photorealistic", "3D Render", "Anime", "Cyberpunk", "Minimal Logo", "Oil Painting", "Remove Background"),
                selected = style,
                onSelect = { style = it }
            )

            StudioChipRow(
                items = ImageAspectPreset.entries.map { it.label },
                selected = aspect.label,
                onSelect = { lbl -> aspect = ImageAspectPreset.entries.first { it.label == lbl } }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (sourcePhoto == null) "Reference Photo" else "Photo Ready")
                }
                Button(
                    onClick = { onGenerate(prompt, style, aspect, sourcePhoto) },
                    enabled = state !is ImageStudioState.Loading,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("generate_image_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Generate")
                }
            }

            if (sourcePhoto != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Image(
                                bitmap = sourcePhoto!!.asImageBitmap(),
                                contentDescription = "Source photo",
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Text("Editing / remixing selected photo", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(onClick = { sourcePhoto = null }) { Text("Clear") }
                    }
                }
            }

            when (state) {
                ImageStudioState.Idle -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(22.dp))
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(24.dp)) {
                            Text(
                                "Your high-resolution generated image will appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                ImageStudioState.Loading -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Generating image (may take 30-60s)...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is ImageStudioState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is ImageStudioState.Success -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(22.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Image(
                                bitmap = state.bitmap.asImageBitmap(),
                                contentDescription = state.prompt,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Fit
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        val res = FileShareUtils.saveBitmapToGallery(context, state.bitmap, "mindspace_ai")
                                        Toast.makeText(
                                            context,
                                            if (res.isSuccess) "Saved to Pictures/MindSpaceAi" else "Save failed",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save to Gallery")
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- 2. CODING STUDIO (With Live HTML WebView Preview!) ---

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CodingStudioScreen(
    state: StudioTextState,
    onRun: (String, String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var language by remember { mutableStateOf("HTML/CSS/JS") }
    var mode by remember { mutableStateOf("Generate") }
    var prompt by remember { mutableStateOf("") }
    var showPreview by remember { mutableStateOf(false) }

    val extractedHtml = remember(state) {
        val raw = when (state) {
            is StudioTextState.Success -> state.text
            is StudioTextState.Streaming -> state.text
            else -> ""
        }
        val htmlMatch = Regex("```html\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE).find(raw)
        htmlMatch?.groupValues?.get(1)?.trim() ?: if (raw.contains("<html", true)) raw else null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        StudioScaffoldHeader("Coding Studio", "HTML, JS, Python, Kotlin & Live Preview", onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioChipRow(
                items = listOf("HTML/CSS/JS", "Kotlin/Compose", "Python", "JavaScript", "SQL"),
                selected = language,
                onSelect = { language = it }
            )
            StudioChipRow(
                items = listOf("Generate", "Debug Error", "Explain Code", "Optimize"),
                selected = mode,
                onSelect = { mode = it }
            )
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Describe the website, app feature, or paste code") },
                minLines = 3,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coding_prompt_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        showPreview = false
                        onRun(language, prompt, mode)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("coding_run_button")
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Run AI Coder")
                }
                if (!extractedHtml.isNullOrBlank()) {
                    OutlinedButton(onClick = { showPreview = !showPreview }) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (showPreview) "Code" else "Preview")
                    }
                }
            }

            if (showPreview && !extractedHtml.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(18.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                            }
                        },
                        update = { webView ->
                            webView.loadDataWithBaseURL(null, extractedHtml, "text/html", "UTF-8", null)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                StudioTextOutputCard(state = state, title = "$language • $mode", isCode = true)
            }
        }
    }
}
