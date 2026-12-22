package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.APP_BRAND_NAME
import com.example.data.CREATOR_NAME
import com.example.data.ChatSession
import com.example.data.DEFAULT_PERSONAS
import com.example.data.FileShareUtils
import com.example.data.LocalDataStore
import com.example.data.VoiceAssistantManager
import com.example.data.configureAppCheck
import com.example.data.prewarmAppCheckToken
import com.example.ui.MainTab
import com.example.ui.MindSpaceViewModel
import com.example.ui.StudioModule
import com.example.ui.components.MindSpaceLogoMark
import com.example.ui.components.VerifiedBlueTick
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CodingStudioScreen
import com.example.ui.screens.DocsStudioScreen
import com.example.ui.screens.ImageStudioScreen
import com.example.ui.screens.LiveCameraScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.PersonasScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ResearchStudioScreen
import com.example.ui.screens.SpaceHubScreen
import com.example.ui.screens.StudyStudioScreen
import com.example.ui.screens.ToolsStudioScreen
import com.example.ui.screens.VideoStudioScreen
import com.example.ui.screens.VoiceModeScreen
import com.example.ui.screens.WritingStudioScreen
import com.example.ui.theme.MindSpaceTheme
import com.example.ui.theme.MindSpaceTokens
import com.example.ui.theme.VoiceEmerald
import com.example.ui.theme.VoiceEmeraldGlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Required for Firebase AI Logic App Check attestation (works with no login).
        configureAppCheck(this, intent)
        prewarmAppCheckToken()

        enableEdgeToEdge()
        setContent {
            MindSpaceApp()
        }
    }
}

@Composable
private fun MindSpaceApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val store = remember(context) { LocalDataStore(context) }
    val voiceManager = remember(context) { VoiceAssistantManager(context) }

    DisposableEffect(Unit) {
        onDispose { voiceManager.release() }
    }

    val viewModel: MindSpaceViewModel = viewModel(
        factory = MindSpaceViewModel.provideFactory(store = store)
    )

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val activeModule by viewModel.activeModule.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val chatSessions by viewModel.chatSessions.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isChatSending by viewModel.isChatSending.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val customPersonas by viewModel.customPersonas.collectAsStateWithLifecycle()
    val activePersona by viewModel.activePersona.collectAsStateWithLifecycle()
    val isTemporaryChat by viewModel.isTemporaryChat.collectAsStateWithLifecycle()
    val allPersonas = remember(customPersonas) { DEFAULT_PERSONAS + customPersonas }
    val voiceResponse by viewModel.voiceResponse.collectAsStateWithLifecycle()
    val voiceIsThinking by viewModel.voiceIsThinking.collectAsStateWithLifecycle()
    val voiceShowsCreator by viewModel.voiceShowsCreator.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val voicePitch by viewModel.voicePitch.collectAsStateWithLifecycle()
    val voiceRate by viewModel.voiceRate.collectAsStateWithLifecycle()
    val voiceAutoSpeak by viewModel.voiceAutoSpeak.collectAsStateWithLifecycle()
    val imageState by viewModel.imageState.collectAsStateWithLifecycle()
    val codingState by viewModel.codingState.collectAsStateWithLifecycle()
    val videoState by viewModel.videoState.collectAsStateWithLifecycle()
    val studyTextState by viewModel.studyTextState.collectAsStateWithLifecycle()
    val quizState by viewModel.quizState.collectAsStateWithLifecycle()
    val writingState by viewModel.writingState.collectAsStateWithLifecycle()
    val researchState by viewModel.researchState.collectAsStateWithLifecycle()
    val researchSources by viewModel.researchSources.collectAsStateWithLifecycle()
    val researchQueries by viewModel.researchQueries.collectAsStateWithLifecycle()
    val liveCameraState by viewModel.liveCameraState.collectAsStateWithLifecycle()
    val docState by viewModel.docState.collectAsStateWithLifecycle()
    val chartState by viewModel.chartState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var drawerSearch by remember { mutableStateOf("") }
    var renamingSession by remember { mutableStateOf<ChatSession?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearStatusMessage()
        }
    }

    val isVoiceActive = selectedTab == MainTab.VOICE

    MindSpaceTheme(darkTheme = darkTheme || isVoiceActive) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = selectedTab != MainTab.VOICE,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(300.dp),
                    drawerContainerColor = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MindSpaceLogoMark(size = 42.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = APP_BRAND_NAME,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    VerifiedBlueTick(size = 16.dp)
                                }
                                Text(
                                    text = "by $CREATOR_NAME",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.setDarkTheme(!darkTheme) }) {
                                Icon(
                                    if (darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = "Toggle theme"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.startNewChat()
                                    scope.launch { drawerState.close() }
                                }
                                .testTag("drawer_new_chat_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(
                                    "New Chat",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.openModule(StudioModule.PERSONAS)
                                    scope.launch { drawerState.close() }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.SmartToy, contentDescription = null)
                                Text("AI Assistants (${allPersonas.size})", style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.openModule(StudioModule.MEMORY)
                                    scope.launch { drawerState.close() }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Psychology, contentDescription = null)
                                Text("Personal AI Memory (${memories.size})", style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = drawerSearch,
                            onValueChange = { drawerSearch = it },
                            placeholder = { Text("Search chats...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drawer_search_field")
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Recent Chats",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (chatSessions.isNotEmpty()) {
                                TextButton(onClick = { showClearAllConfirm = true }) {
                                    Text("Clear All", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        val filteredChats = remember(chatSessions, drawerSearch) {
                            val q = drawerSearch.trim()
                            if (q.isEmpty()) chatSessions
                            else chatSessions.filter {
                                it.title.contains(q, ignoreCase = true) ||
                                    it.preview.contains(q, ignoreCase = true)
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (filteredChats.isEmpty()) {
                                item {
                                    Text(
                                        text = if (drawerSearch.isBlank()) {
                                            "No chat history yet. Start your first conversation!"
                                        } else {
                                            "No chats match \"$drawerSearch\"."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            } else {
                                items(filteredChats, key = { it.id }) { session ->
                                    var rowMenuExpanded by remember { mutableStateOf(false) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                viewModel.openChatSession(session.id)
                                                scope.launch { drawerState.close() }
                                            }
                                            .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            if (session.isPinned) Icons.Rounded.PushPin else Icons.Rounded.ChatBubbleOutline,
                                            contentDescription = if (session.isPinned) "Pinned chat" else null,
                                            modifier = Modifier.size(16.dp),
                                            tint = if (session.isPinned) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = session.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (session.isPinned) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Box {
                                            IconButton(onClick = { rowMenuExpanded = true }) {
                                                Icon(
                                                    Icons.Rounded.MoreVert,
                                                    contentDescription = "Chat options",
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = rowMenuExpanded,
                                                onDismissRequest = { rowMenuExpanded = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text(if (session.isPinned) "Unpin" else "Pin") },
                                                    leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                                                    onClick = {
                                                        rowMenuExpanded = false
                                                        viewModel.togglePinChatSession(session.id)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Rename") },
                                                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                                    onClick = {
                                                        rowMenuExpanded = false
                                                        renamingSession = session
                                                        renameDraft = session.title
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Share Transcript") },
                                                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                                    onClick = {
                                                        rowMenuExpanded = false
                                                        val transcript = viewModel.exportChatTranscript(session.id)
                                                        FileShareUtils.shareText(context, session.title, transcript)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Delete") },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Rounded.DeleteOutline,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    },
                                                    onClick = {
                                                        rowMenuExpanded = false
                                                        viewModel.deleteChatSession(session.id)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        // Verified Profile Footer in Drawer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.openModule(StudioModule.PROFILE)
                                    scope.launch { drawerState.close() }
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = profile.displayName.firstOrNull()?.uppercase() ?: "M",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = profile.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    VerifiedBlueTick(size = 14.dp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = profile.email.ifBlank { "Tap to edit profile" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (profile.email.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(3.dp))
                                        VerifiedBlueTick(size = 11.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .imePadding()
            ) {
                val isWide = maxWidth >= 600.dp

                val mainContent: @Composable () -> Unit = {
                    when (selectedTab) {
                        MainTab.CHAT -> ChatScreen(
                            profile = profile,
                            messages = messages,
                            streamingReply = streamingReply,
                            isSending = isChatSending,
                            errorMessage = chatError,
                            selectedModel = selectedModel,
                            selectedLanguage = selectedLanguage,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onOpenVoiceMode = { viewModel.selectTab(MainTab.VOICE) },
                            onOpenLiveCamera = {
                                viewModel.selectTab(MainTab.SPACE)
                                viewModel.openModule(StudioModule.LIVE_CAMERA)
                            },
                            onOpenImageStudio = {
                                viewModel.selectTab(MainTab.SPACE)
                                viewModel.openModule(StudioModule.IMAGE)
                            },
                            onNewChat = viewModel::startNewChat,
                            onSelectModel = viewModel::setModelMode,
                            onSelectLanguage = viewModel::setLanguage,
                            onSendMessage = viewModel::sendChatMessage,
                            onRegenerate = viewModel::regenerateLastReply,
                            onRetryError = viewModel::retryLastChatError,
                            onSpeakText = { txt ->
                                voiceManager.speak(txt, voicePitch, voiceRate, selectedLanguage)
                            },
                            onDismissError = viewModel::clearChatError,
                            activePersona = activePersona,
                            isTemporaryChat = isTemporaryChat,
                            onClearPersona = viewModel::clearPersona,
                            onToggleTemporaryChat = viewModel::toggleTemporaryChat,
                            onStopGenerating = viewModel::stopGenerating,
                            onEditUserMessage = viewModel::editAndResendMessage,
                            onOpenPersonas = {
                                viewModel.selectTab(MainTab.SPACE)
                                viewModel.openModule(StudioModule.PERSONAS)
                            }
                        )

                        MainTab.VOICE -> VoiceModeScreen(
                            voiceManager = voiceManager,
                            selectedLanguage = selectedLanguage,
                            voiceResponse = voiceResponse,
                            isThinking = voiceIsThinking,
                            showsCreatorCard = voiceShowsCreator,
                            voiceError = voiceError,
                            voicePitch = voicePitch,
                            voiceRate = voiceRate,
                            voiceAutoSpeak = voiceAutoSpeak,
                            onAskVoice = { transcript, img ->
                                viewModel.askVoiceAssistant(transcript, img) { reply ->
                                    voiceManager.speak(reply, voicePitch, voiceRate, selectedLanguage)
                                }
                            },
                            onUpdateVoiceSettings = viewModel::setVoiceSettings,
                            onVoiceError = { msg -> viewModel.setVoiceError(msg) },
                            onUseKeyboard = { viewModel.selectTab(MainTab.CHAT) }
                        )

                        MainTab.SPACE -> when (activeModule) {
                            null -> SpaceHubScreen(
                                profile = profile,
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onSelectModule = { viewModel.openModule(it) }
                            )
                            StudioModule.LIVE_CAMERA -> LiveCameraScreen(
                                voiceManager = voiceManager,
                                selectedLanguage = selectedLanguage,
                                answerState = liveCameraState,
                                voicePitch = voicePitch,
                                voiceRate = voiceRate,
                                onAskFrame = viewModel::askLiveCameraFrame,
                                onClearAnswer = viewModel::clearLiveCameraAnswer,
                                onBack = { viewModel.openModule(null) }
                            )
                            StudioModule.PERSONAS -> PersonasScreen(
                                allPersonas = allPersonas,
                                activePersonaId = activePersona.id,
                                onSelectPersona = viewModel::selectPersona,
                                onCreatePersona = viewModel::addCustomPersona,
                                onDeletePersona = viewModel::deleteCustomPersona,
                                onBack = { viewModel.openModule(null) }
                            )
                            StudioModule.IMAGE -> ImageStudioScreen(
                                state = imageState,
                                onGenerate = viewModel::generateImage,
                                onBack = { viewModel.openModule(null) }
                            )
                            StudioModule.CODING -> CodingStudioScreen(
                                state = codingState,
                                onRun = viewModel::runCodingStudio,
                                onBack = { viewModel.openModule(null) }
                            )
                            StudioModule.VIDEO -> VideoStudioScreen(
                                state = videoState,
                                onRun = viewModel::runVideoStudio,
                                onBack = { viewModel.openModule(null) }
                            )
                            StudioModule.STUDY -> StudyStudioScreen(
                                studyState = studyTextState,
                                quizState = quizState,
                                onSolve = viewModel::runStudySolver,
                                onGenerateQuiz = viewModel::runQuizGenerator,
                                onBack = { viewModel.openModule(null) }
                            )
                            StudioModule.WRITING -> WritingStudioScreen(
                                state = writingState,
                                defaultLanguage = selectedLanguage,
                                onRun = viewModel::runWritingStudio,
                                onBack = { viewModel.openModule(null) }
                            )
                            StudioModule.RESEARCH -> ResearchStudioScreen(
                                state = researchState,
                                sources = researchSources,
                                searchQueries = researchQueries,
                                onRun = viewModel::runResearchStudio,
                                onBack = { viewModel.openModule(null) }
                            )
                            StudioModule.DOCS -> DocsStudioScreen(
                                state = docState,
                                onRun = viewModel::runDocAnalysis,
                                onBack = { viewModel.openModule(null) }
                            )
                            StudioModule.TOOLS -> ToolsStudioScreen(
                                chartState = chartState,
                                onGenerateChart = viewModel::runChartGenerator,
                                onBack = { viewModel.openModule(null) }
                            )
                            StudioModule.MEMORY -> MemoryScreen(
                                memories = memories,
                                onAddMemory = viewModel::addMemory,
                                onDeleteMemory = viewModel::deleteMemory,
                                onBack = { viewModel.openModule(null) }
                            )
                            StudioModule.PROFILE -> ProfileScreen(
                                profile = profile,
                                darkTheme = darkTheme,
                                onSaveProfile = viewModel::saveFullProfile,
                                onToggleTheme = viewModel::setDarkTheme,
                                onExportBackup = viewModel::exportBackupJson,
                                onImportBackup = viewModel::importBackupJson,
                                onTestConnection = viewModel::runConnectionDiagnostics,
                                onBack = { viewModel.openModule(null) }
                            )
                        }
                    }
                }

                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        NavigationRail {
                            Spacer(modifier = Modifier.height(12.dp))
                            NavigationRailItem(
                                selected = selectedTab == MainTab.CHAT,
                                onClick = { viewModel.selectTab(MainTab.CHAT) },
                                icon = { Icon(Icons.Rounded.Home, contentDescription = "Chat") },
                                label = { Text("Chat") }
                            )
                            NavigationRailItem(
                                selected = selectedTab == MainTab.VOICE,
                                onClick = { viewModel.selectTab(MainTab.VOICE) },
                                icon = { Icon(Icons.Rounded.GraphicEq, contentDescription = "Voice") },
                                label = { Text("Voice") }
                            )
                            NavigationRailItem(
                                selected = selectedTab == MainTab.SPACE,
                                onClick = { viewModel.selectTab(MainTab.SPACE) },
                                icon = { Icon(Icons.Rounded.GridView, contentDescription = "Space") },
                                label = { Text("Space") }
                            )
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            mainContent()
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            mainContent()
                        }
                        if (selectedTab != MainTab.VOICE && activeModule == null) {
                            MindSpaceBottomBar(
                                selectedTab = selectedTab,
                                onSelect = viewModel::selectTab
                            )
                        }
                    }
                }
            }
        }

        renamingSession?.let { target ->
            AlertDialog(
                onDismissRequest = { renamingSession = null },
                title = { Text("Rename Chat") },
                text = {
                    OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.renameChatSession(target.id, renameDraft)
                            renamingSession = null
                        },
                        enabled = renameDraft.isNotBlank()
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { renamingSession = null }) {
                        Text("Cancel")
                    }
                }
            )
        }

        if (showClearAllConfirm) {
            AlertDialog(
                onDismissRequest = { showClearAllConfirm = false },
                title = { Text("Clear All Chats?") },
                text = { Text("This will permanently delete all saved chat history from this device.") },
                confirmButton = {
                    Button(
                        onClick = {
                            showClearAllConfirm = false
                            viewModel.clearAllChats()
                            scope.launch { drawerState.close() }
                        }
                    ) {
                        Text("Clear All")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearAllConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
private fun MindSpaceBottomBar(
    selectedTab: MainTab,
    onSelect: (MainTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 36.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = if (selectedTab == MainTab.CHAT) MaterialTheme.colorScheme.surface else Color.Transparent,
            tonalElevation = if (selectedTab == MainTab.CHAT) 2.dp else 0.dp,
            modifier = Modifier.border(
                1.dp,
                if (selectedTab == MainTab.CHAT) MindSpaceTokens.colors.subtleBorder else Color.Transparent,
                CircleShape
            )
        ) {
            IconButton(
                onClick = { onSelect(MainTab.CHAT) },
                modifier = Modifier.testTag("nav_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = "Home Chat",
                    tint = if (selectedTab == MainTab.CHAT) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(VoiceEmeraldGlow, VoiceEmerald, Color(0xFF046E4B))
                    )
                )
                .clickable { onSelect(MainTab.VOICE) }
                .testTag("nav_voice_orb_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "Open Voice Mode",
                tint = Color(0xFF032116),
                modifier = Modifier.size(26.dp)
            )
        }

        Surface(
            shape = CircleShape,
            color = if (selectedTab == MainTab.SPACE) MaterialTheme.colorScheme.surface else Color.Transparent,
            tonalElevation = if (selectedTab == MainTab.SPACE) 2.dp else 0.dp,
            modifier = Modifier.border(
                1.dp,
                if (selectedTab == MainTab.SPACE) MindSpaceTokens.colors.subtleBorder else Color.Transparent,
                CircleShape
            )
        ) {
            IconButton(
                onClick = { onSelect(MainTab.SPACE) },
                modifier = Modifier.testTag("nav_space_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.GridView,
                    contentDescription = "AI Space Hub",
                    tint = if (selectedTab == MainTab.SPACE) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
