package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.AiModelMode
import com.example.data.AiPersona
import com.example.data.ChatMessage
import com.example.data.DEFAULT_PERSONAS
import com.example.data.FileShareUtils
import com.example.data.SUPPORTED_LANGUAGES
import com.example.data.UserProfile
import com.example.ui.components.CanvasEditorDialog
import com.example.ui.components.CreatorIdentityCard
import com.example.ui.components.MindSpaceLogoMark
import com.example.ui.components.RichMarkdownText
import com.example.ui.components.VerifiedBlueTick
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.MindSpaceTokens
import java.io.File
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun ChatScreen(
    profile: UserProfile?,
    messages: List<ChatMessage>,
    streamingReply: String?,
    isSending: Boolean,
    errorMessage: String?,
    selectedModel: AiModelMode,
    selectedLanguage: String,
    onOpenDrawer: () -> Unit,
    onOpenVoiceMode: () -> Unit,
    onOpenLiveCamera: (() -> Unit)? = null,
    onSelectModel: (AiModelMode) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSendMessage: (String, Bitmap?, String?, String?) -> Unit,
    onRegenerate: () -> Unit,
    onSpeakText: (String) -> Unit,
    onDismissError: () -> Unit,
    activePersona: AiPersona? = null,
    isTemporaryChat: Boolean = false,
    onClearPersona: (() -> Unit)? = null,
    onToggleTemporaryChat: (() -> Unit)? = null,
    onStopGenerating: (() -> Unit)? = null,
    onEditUserMessage: ((String, String) -> Unit)? = null,
    onOpenPersonas: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedDocName by remember { mutableStateOf<String?>(null) }
    var attachedDocText by remember { mutableStateOf<String?>(null) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showModelMenu by remember { mutableStateOf(false) }
    var canvasText by remember { mutableStateOf<String?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editingDraft by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                attachedBitmap = FileShareUtils.decodeScaledBitmap(context, uri)
            }
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val (name, text) = FileShareUtils.readDocumentPreview(context, uri)
                attachedDocName = name
                attachedDocText = text
            }
        }
    }

    LaunchedEffect(messages.size, streamingReply) {
        if (messages.isNotEmpty() || !streamingReply.isNullOrEmpty()) {
            val target = (messages.size + (if (streamingReply != null) 1 else 0) - 1).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    val firstName = profile?.displayName?.substringBefore(" ")?.takeIf { it.isNotBlank() } ?: "there"
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Hello"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Minimal clean top header matching Screen 1 of the reference layout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.border(
                    1.dp,
                    MindSpaceTokens.colors.subtleBorder,
                    CircleShape
                )
            ) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("open_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = "Open menu and history",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Box {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(50))
                        .clickable { showModelMenu = true }
                        .testTag("model_selector_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MindSpaceLogoMark(size = 20.dp)
                        Text(
                            text = selectedModel.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                DropdownMenu(
                    expanded = showModelMenu,
                    onDismissRequest = { showModelMenu = false }
                ) {
                    AiModelMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(mode.label, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        mode.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = {
                                onSelectModel(mode)
                                showModelMenu = false
                            }
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onToggleTemporaryChat != null) {
                    Surface(
                        shape = CircleShape,
                        color = if (isTemporaryChat) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.border(
                            1.dp,
                            if (isTemporaryChat) MaterialTheme.colorScheme.primary
                            else MindSpaceTokens.colors.subtleBorder,
                            CircleShape
                        )
                    ) {
                        IconButton(
                            onClick = onToggleTemporaryChat,
                            modifier = Modifier.testTag("toggle_temp_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = if (isTemporaryChat) "Disable Temporary Chat" else "Enable Temporary Chat",
                                tint = if (isTemporaryChat) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.border(
                        1.dp,
                        MindSpaceTokens.colors.subtleBorder,
                        CircleShape
                    )
                ) {
                    IconButton(
                        onClick = onOpenVoiceMode,
                        modifier = Modifier.testTag("header_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Open Voice Mode",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Status chips for Temporary Chat and Active Custom Persona
        val showPersonaBadge = activePersona != null && activePersona.id != DEFAULT_PERSONAS.first().id
        if (isTemporaryChat || showPersonaBadge) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isTemporaryChat) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Temporary Chat • Not saved to history",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                if (showPersonaBadge && activePersona != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${activePersona.emoji} ${activePersona.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (onClearPersona != null) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Switch back to General AI",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .clickable { onClearPersona() }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Conversation or Clean Empty State
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty() && streamingReply == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "$greeting, $firstName",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (profile?.verifiedBadge != false) {
                            Spacer(modifier = Modifier.width(5.dp))
                            VerifiedBlueTick(size = 16.dp)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "What are we tackling today?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))

                    // Featured suggestion card matching Screen 1 layout style
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MindSpaceTokens.colors.subtleBorder,
                                RoundedCornerShape(22.dp)
                            )
                            .clickable {
                                onSendMessage(
                                    "Aap apne owner & creator ka naam aur picture bheje",
                                    null,
                                    null,
                                    null
                                )
                            }
                            .testTag("creator_suggestion_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AccentAmber.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = AccentAmber,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Meet Mind Space Ai's Creator",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap to see official owner & creator card",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Quick starter chips (English, Roman Urdu, Urdu, Sindhi)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onOpenPersonas != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .clickable { onOpenPersonas() }
                                    .testTag("empty_assistants_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.SmartToy,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Assistants",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        val starters = listOf(
                            "Human heart ka labeled diagram bheje",
                            "Roman Urdu mein samjhao AI kaise kaam karta hai",
                            "Build a modern portfolio HTML website",
                            "اردو میں ایک خوبصورت نظم لکھو",
                            "سنڌي ۾ ڀليڪار جو پيغام لکو"
                        )
                        starters.forEach { prompt ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        MindSpaceTokens.colors.subtleBorder,
                                        RoundedCornerShape(50)
                                    )
                                    .clickable {
                                        onSendMessage(prompt, null, null, null)
                                    }
                            ) {
                                Text(
                                    text = prompt.take(30) + if (prompt.length > 30) "…" else "",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Language selector pills
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SUPPORTED_LANGUAGES.forEach { lang ->
                            val selected = selectedLanguage == lang
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent,
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MindSpaceTokens.colors.subtleBorder,
                                        RoundedCornerShape(50)
                                    )
                                    .clickable { onSelectLanguage(lang) }
                            ) {
                                Text(
                                    text = lang,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val lastModelMsg = messages.lastOrNull { it.role == "model" }
                    items(messages, key = { it.id }) { msg ->
                        val isLatestModel = msg.id == lastModelMsg?.id
                        ChatMessageBubble(
                            message = msg,
                            onCopy = { FileShareUtils.copyToClipboard(context, "Mind Space Ai", msg.text) },
                            onShare = { FileShareUtils.shareText(context, "Mind Space Ai", msg.text) },
                            onSpeak = { onSpeakText(msg.text) },
                            onRegenerate = if (isLatestModel) onRegenerate else null,
                            onOpenCanvas = if (msg.role == "model") ({ canvasText = msg.text }) else null,
                            onEditUser = if (msg.role == "user" && onEditUserMessage != null && !isSending) {
                                {
                                    editingMessage = msg
                                    editingDraft = msg.text
                                }
                            } else null,
                            onFollowUp = if (isLatestModel && !isSending) {
                                { instruction -> onSendMessage(instruction, null, null, null) }
                            } else null
                        )
                    }

                    if (streamingReply != null) {
                        item(key = "streaming_bubble") {
                            ChatMessageBubble(
                                message = ChatMessage(
                                    id = "streaming",
                                    role = "model",
                                    text = streamingReply.ifEmpty { "Thinking..." },
                                    modelUsed = selectedModel.modelName
                                ),
                                isStreaming = true,
                                onCopy = {},
                                onShare = {},
                                onSpeak = {},
                                onRegenerate = null
                            )
                        }
                    }
                }
            }
        }

        // Error banner
        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissError) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss error")
                    }
                }
            }
        }

        if (isSending) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Attached file/photo preview strip
        if (attachedBitmap != null || attachedDocName != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                attachedBitmap?.let { bmp ->
                    Box {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Attached photo preview",
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.7f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clickable { attachedBitmap = null }
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Remove photo",
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(2.dp)
                                    .size(14.dp)
                            )
                        }
                    }
                }
                attachedDocName?.let { name ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Description,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = name.take(22),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Remove document",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable {
                                        attachedDocName = null
                                        attachedDocText = null
                                    }
                            )
                        }
                    }
                }
            }
        }

        // Minimal bottom rounded pill input bar matching Screen 1 reference layout
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MindSpaceTokens.colors.inputPill,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(28.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    IconButton(
                        onClick = { showAttachMenu = true },
                        modifier = Modifier.testTag("chat_attach_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Attach photo or document",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DropdownMenu(
                        expanded = showAttachMenu,
                        onDismissRequest = { showAttachMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Attach Photo") },
                            leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                            onClick = {
                                showAttachMenu = false
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Attach Document") },
                            leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                            onClick = {
                                showAttachMenu = false
                                docPicker.launch(arrayOf("*/*"))
                            }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp, vertical = 10.dp)
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = "Ask anything",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_input_field")
                    )
                }

                if (isSending && onStopGenerating != null) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        IconButton(
                            onClick = onStopGenerating,
                            modifier = Modifier.testTag("chat_stop_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop generating",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                } else if (inputText.isBlank() && attachedBitmap == null && attachedDocName == null) {
                    if (onOpenLiveCamera != null) {
                        IconButton(
                            onClick = onOpenLiveCamera,
                            modifier = Modifier.testTag("chat_live_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = "Open Live Camera AI",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenVoiceMode,
                        modifier = Modifier.testTag("chat_mic_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Voice Mode",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        IconButton(
                            onClick = {
                                val textToSend = inputText
                                val bmp = attachedBitmap
                                val dText = attachedDocText
                                val dName = attachedDocName
                                inputText = ""
                                attachedBitmap = null
                                attachedDocText = null
                                attachedDocName = null
                                onSendMessage(textToSend, bmp, dText, dName)
                            },
                            enabled = !isSending,
                            modifier = Modifier.testTag("chat_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    canvasText?.let { textForCanvas ->
        CanvasEditorDialog(
            initialText = textForCanvas,
            onDismiss = { canvasText = null },
            onRefineWithAi = { prompt -> onSendMessage(prompt, null, null, null) }
        )
    }

    editingMessage?.let { msgToEdit ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit & Resend Message") },
            text = {
                OutlinedTextField(
                    value = editingDraft,
                    onValueChange = { editingDraft = it },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = editingDraft.trim()
                        editingMessage = null
                        if (updated.isNotEmpty()) {
                            onEditUserMessage?.invoke(msgToEdit.id, updated)
                        }
                    },
                    enabled = editingDraft.isNotBlank()
                ) {
                    Text("Resend")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isStreaming: Boolean = false,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSpeak: () -> Unit,
    onRegenerate: (() -> Unit)?,
    onOpenCanvas: (() -> Unit)? = null,
    onEditUser: (() -> Unit)? = null,
    onFollowUp: ((String) -> Unit)? = null
) {
    val isUser = message.role == "user"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (onEditUser != null) {
                    IconButton(onClick = onEditUser) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Edit and resend message",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.widthIn(max = 300.dp)
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MindSpaceLogoMark(size = 28.dp)
                Column(modifier = Modifier.weight(1f)) {
                    if (!message.diagramPath.isNullOrBlank()) {
                        DiagramMessageCard(
                            diagramPath = message.diagramPath,
                            title = message.diagramTitle ?: "Labeled Diagram"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MindSpaceTokens.colors.subtleBorder,
                                RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp)
                            )
                    ) {
                        RichMarkdownText(
                            text = message.text,
                            modifier = Modifier.padding(14.dp)
                        )
                    }

                    if (message.showsCreatorPhoto) {
                        Spacer(modifier = Modifier.height(10.dp))
                        CreatorIdentityCard()
                    }

                    if (!isStreaming) {
                        Row(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onCopy) {
                                Icon(
                                    Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy answer",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = onSpeak) {
                                Icon(
                                    Icons.Rounded.VolumeUp,
                                    contentDescription = "Read aloud",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = onShare) {
                                Icon(
                                    Icons.Rounded.Share,
                                    contentDescription = "Share answer",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (onOpenCanvas != null) {
                                IconButton(onClick = onOpenCanvas) {
                                    Icon(
                                        Icons.Rounded.EditNote,
                                        contentDescription = "Open in AI Canvas Editor",
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (onRegenerate != null) {
                                IconButton(onClick = onRegenerate) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = "Regenerate answer",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!message.modelUsed.isNullOrBlank()) {
                                Text(
                                    text = message.modelUsed.replace("gemini-", ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                        }

                        if (onFollowUp != null) {
                            Row(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "Shorten" to "Please shorten your previous answer into concise key points.",
                                    "More Detail" to "Please expand your previous answer with more detail and examples.",
                                    "Explain Simply" to "Explain your previous answer in very simple words like for a beginner."
                                ).forEach { (label, followPrompt) ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .border(
                                                1.dp,
                                                MindSpaceTokens.colors.subtleBorder,
                                                RoundedCornerShape(50)
                                            )
                                            .clickable { onFollowUp(followPrompt) }
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagramMessageCard(
    diagramPath: String,
    title: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showFullScreen by remember { mutableStateOf(false) }

    val bitmap = remember(diagramPath) {
        val file = File(diagramPath)
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    } ?: return

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(18.dp))
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                    .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        scope.launch {
                            val res = FileShareUtils.saveBitmapToGallery(
                                context = context,
                                bitmap = bitmap,
                                displayName = title.replace(Regex("[^a-zA-Z0-9]+"), "_").lowercase()
                            )
                            Toast.makeText(
                                context,
                                if (res.isSuccess) "Diagram saved to Pictures/MindSpaceAi" else "Save failed",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = "Save diagram to Gallery",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .clickable { showFullScreen = true }
                    .padding(8.dp)
            )
            Text(
                text = "Tap diagram to zoom",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF5F6368),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 8.dp)
            )
        }
    }

    if (showFullScreen) {
        Dialog(onDismissRequest = { showFullScreen = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f).padding(start = 6.dp)
                        )
                        IconButton(onClick = { showFullScreen = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close diagram", tint = Color.Black)
                        }
                    }
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                            .padding(4.dp)
                    )
                }
            }
        }
    }
}
