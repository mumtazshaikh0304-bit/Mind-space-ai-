package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AiModelMode
import com.example.data.AiPersona
import com.example.data.AiService
import com.example.data.CREATOR_NAME
import com.example.data.ChartDataResult
import com.example.data.ChatMessage
import com.example.data.ChatSession
import com.example.data.DEFAULT_PERSONAS
import com.example.data.GroundedSource
import com.example.data.ImageAspectPreset
import com.example.data.LocalDataStore
import com.example.data.QuizQuestion
import com.example.data.UserMemory
import com.example.data.UserProfile
import com.example.data.forceRefreshAppCheckTokenDetailed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "MindSpaceVM"

sealed interface StudioTextState {
    data object Idle : StudioTextState
    data object Loading : StudioTextState
    data class Streaming(val text: String) : StudioTextState
    data class Success(val text: String) : StudioTextState
    data class Error(val message: String) : StudioTextState
}

sealed interface ImageStudioState {
    data object Idle : ImageStudioState
    data object Loading : ImageStudioState
    data class Success(val bitmap: Bitmap, val prompt: String) : ImageStudioState
    data class Error(val message: String) : ImageStudioState
}

sealed interface QuizStudioState {
    data object Idle : QuizStudioState
    data object Loading : QuizStudioState
    data class Success(val topic: String, val questions: List<QuizQuestion>) : QuizStudioState
    data class Error(val message: String) : QuizStudioState
}

sealed interface ChartStudioState {
    data object Idle : ChartStudioState
    data object Loading : ChartStudioState
    data class Success(val chart: ChartDataResult) : ChartStudioState
    data class Error(val message: String) : ChartStudioState
}

enum class MainTab { CHAT, VOICE, SPACE }

enum class StudioModule(
    val title: String,
    val subtitle: String
) {
    LIVE_CAMERA("Live Camera", "Real-time AI camera Q&A"),
    PERSONAS("Assistants", "Custom GPTs & personas"),
    IMAGE("Images", "Free AI art & photo edit"),
    CODING("Coding", "Code, preview & ZIP export"),
    VIDEO("Video", "Scripts, analysis & summaries"),
    STUDY("Study", "Math, science & AI quizzes"),
    WRITING("Writing", "Emails, ads, Urdu & Sindhi"),
    RESEARCH("Search", "Live web search & citations"),
    DOCS("Documents", "PDF, Word, Excel & Photo AI"),
    TOOLS("Tools", "Calculator, charts & converter"),
    MEMORY("Memory", "Personal AI memory bank"),
    PROFILE("Profile", "Verified profile & settings")
}

class MindSpaceViewModel(
    private val store: LocalDataStore,
    private val aiService: AiService = AiService()
) : ViewModel() {

    val profile: StateFlow<UserProfile> = store.profile
    val chatSessions: StateFlow<List<ChatSession>> = store.chats
    val memories: StateFlow<List<UserMemory>> = store.memories
    val customPersonas: StateFlow<List<AiPersona>> = store.customPersonas

    private val _activePersona = MutableStateFlow(DEFAULT_PERSONAS.first())
    val activePersona: StateFlow<AiPersona> = _activePersona.asStateFlow()

    private val _isTemporaryChat = MutableStateFlow(false)
    val isTemporaryChat: StateFlow<Boolean> = _isTemporaryChat.asStateFlow()

    private var chatJob: Job? = null
    private var lastFailedPrompt: String? = null

    private val _selectedTab = MutableStateFlow(MainTab.CHAT)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _activeModule = MutableStateFlow<StudioModule?>(null)
    val activeModule: StateFlow<StudioModule?> = _activeModule.asStateFlow()

    private val _selectedModel = MutableStateFlow(AiModelMode.fromId(store.profile.value.preferredModel))
    val selectedModel: StateFlow<AiModelMode> = _selectedModel.asStateFlow()

    private val _selectedLanguage = MutableStateFlow(store.profile.value.preferredLanguage)
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _darkTheme = MutableStateFlow(store.profile.value.darkTheme)
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isChatSending = MutableStateFlow(false)
    val isChatSending: StateFlow<Boolean> = _isChatSending.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _voiceResponse = MutableStateFlow("")
    val voiceResponse: StateFlow<String> = _voiceResponse.asStateFlow()

    private val _voiceIsThinking = MutableStateFlow(false)
    val voiceIsThinking: StateFlow<Boolean> = _voiceIsThinking.asStateFlow()

    private val _voiceShowsCreator = MutableStateFlow(false)
    val voiceShowsCreator: StateFlow<Boolean> = _voiceShowsCreator.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _voicePitch = MutableStateFlow(1.0f)
    val voicePitch: StateFlow<Float> = _voicePitch.asStateFlow()

    private val _voiceRate = MutableStateFlow(1.0f)
    val voiceRate: StateFlow<Float> = _voiceRate.asStateFlow()

    private val _voiceAutoSpeak = MutableStateFlow(true)
    val voiceAutoSpeak: StateFlow<Boolean> = _voiceAutoSpeak.asStateFlow()

    private val _imageState = MutableStateFlow<ImageStudioState>(ImageStudioState.Idle)
    val imageState: StateFlow<ImageStudioState> = _imageState.asStateFlow()

    private val _codingState = MutableStateFlow<StudioTextState>(StudioTextState.Idle)
    val codingState: StateFlow<StudioTextState> = _codingState.asStateFlow()

    private val _videoState = MutableStateFlow<StudioTextState>(StudioTextState.Idle)
    val videoState: StateFlow<StudioTextState> = _videoState.asStateFlow()

    private val _studyTextState = MutableStateFlow<StudioTextState>(StudioTextState.Idle)
    val studyTextState: StateFlow<StudioTextState> = _studyTextState.asStateFlow()

    private val _quizState = MutableStateFlow<QuizStudioState>(QuizStudioState.Idle)
    val quizState: StateFlow<QuizStudioState> = _quizState.asStateFlow()

    private val _writingState = MutableStateFlow<StudioTextState>(StudioTextState.Idle)
    val writingState: StateFlow<StudioTextState> = _writingState.asStateFlow()

    private val _researchState = MutableStateFlow<StudioTextState>(StudioTextState.Idle)
    val researchState: StateFlow<StudioTextState> = _researchState.asStateFlow()

    private val _docState = MutableStateFlow<StudioTextState>(StudioTextState.Idle)
    val docState: StateFlow<StudioTextState> = _docState.asStateFlow()

    private val _liveCameraState = MutableStateFlow<StudioTextState>(StudioTextState.Idle)
    val liveCameraState: StateFlow<StudioTextState> = _liveCameraState.asStateFlow()

    private val _researchSources = MutableStateFlow<List<GroundedSource>>(emptyList())
    val researchSources: StateFlow<List<GroundedSource>> = _researchSources.asStateFlow()

    private val _researchQueries = MutableStateFlow<List<String>>(emptyList())
    val researchQueries: StateFlow<List<String>> = _researchQueries.asStateFlow()

    private val _chartState = MutableStateFlow<ChartStudioState>(ChartStudioState.Idle)
    val chartState: StateFlow<ChartStudioState> = _chartState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        if (tab != MainTab.SPACE) _activeModule.value = null
    }

    fun openModule(module: StudioModule?) {
        _activeModule.value = module
        if (module != null) _selectedTab.value = MainTab.SPACE
    }

    fun setModelMode(mode: AiModelMode) {
        _selectedModel.value = mode
        val p = store.profile.value
        store.saveProfile(p.displayName, p.email, p.bio, p.preferredLanguage, mode.id, _darkTheme.value)
    }

    fun setLanguage(lang: String) {
        _selectedLanguage.value = lang
        val p = store.profile.value
        store.saveProfile(p.displayName, p.email, p.bio, lang, _selectedModel.value.id, _darkTheme.value)
    }

    fun setDarkTheme(dark: Boolean) {
        _darkTheme.value = dark
        val p = store.profile.value
        store.saveProfile(p.displayName, p.email, p.bio, _selectedLanguage.value, _selectedModel.value.id, dark)
    }

    fun setVoiceSettings(pitch: Float, rate: Float, autoSpeak: Boolean) {
        _voicePitch.value = pitch
        _voiceRate.value = rate
        _voiceAutoSpeak.value = autoSpeak
    }

    fun saveFullProfile(
        displayName: String,
        email: String,
        bio: String,
        language: String,
        model: AiModelMode,
        darkTheme: Boolean,
        customInstructions: String = store.profile.value.customInstructions
    ) {
        _darkTheme.value = darkTheme
        _selectedLanguage.value = language
        _selectedModel.value = model
        store.saveProfile(displayName, email, bio, language, model.id, darkTheme, customInstructions)
        _statusMessage.value = "Verified profile saved!"
    }

    fun selectPersona(persona: AiPersona) {
        _activePersona.value = persona
        _activeModule.value = null
        startNewChat()
        _statusMessage.value = "${persona.emoji} ${persona.name} ready"
    }

    fun clearPersona() {
        _activePersona.value = DEFAULT_PERSONAS.first()
    }

    fun addCustomPersona(name: String, emoji: String, description: String, systemPrompt: String) {
        store.addCustomPersona(name, emoji, description, systemPrompt)
        _statusMessage.value = "Custom assistant saved!"
    }

    fun deleteCustomPersona(id: String) {
        store.deleteCustomPersona(id)
        if (_activePersona.value.id == id) {
            _activePersona.value = DEFAULT_PERSONAS.first()
        }
    }

    fun toggleTemporaryChat() {
        val next = !_isTemporaryChat.value
        _isTemporaryChat.value = next
        chatJob?.cancel()
        _isChatSending.value = false
        _activeChatId.value = null
        _messages.value = emptyList()
        _streamingReply.value = null
        _chatError.value = null
        _statusMessage.value = if (next) "Temporary Chat ON (not saved)" else "Temporary Chat OFF"
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearChatError() {
        _chatError.value = null
    }

    fun startNewChat() {
        chatJob?.cancel()
        _isChatSending.value = false
        _activeChatId.value = null
        _messages.value = emptyList()
        _streamingReply.value = null
        _chatError.value = null
        _selectedTab.value = MainTab.CHAT
    }

    fun openChatSession(chatId: String) {
        chatJob?.cancel()
        _isChatSending.value = false
        _isTemporaryChat.value = false
        _activeChatId.value = chatId
        _messages.value = store.loadMessages(chatId)
        _streamingReply.value = null
        _chatError.value = null
        _selectedTab.value = MainTab.CHAT
    }

    fun renameChatSession(chatId: String, newTitle: String) {
        store.renameChatSession(chatId, newTitle)
        _statusMessage.value = "Chat renamed"
    }

    fun togglePinChatSession(chatId: String) {
        store.togglePinChatSession(chatId)
    }

    fun deleteChatSession(chatId: String) {
        store.deleteChatSession(chatId)
        if (_activeChatId.value == chatId) startNewChat()
    }

    fun clearAllChats() {
        store.clearAllChats()
        startNewChat()
        _statusMessage.value = "All chats cleared"
    }

    fun exportChatTranscript(chatId: String): String {
        val session = store.chats.value.firstOrNull { it.id == chatId }
        val msgs = store.loadMessages(chatId)
        return buildString {
            appendLine("# ${session?.title ?: "Mind Space Ai Chat"}")
            appendLine()
            msgs.forEach { m ->
                val sender = if (m.role == "user") "You" else "Mind Space Ai"
                appendLine("**$sender:**")
                appendLine(m.text)
                appendLine()
            }
        }.trim()
    }

    fun sendChatMessage(
        prompt: String,
        attachedImage: Bitmap? = null,
        attachedDocText: String? = null,
        attachedDocName: String? = null
    ) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() && attachedImage == null && attachedDocText.isNullOrBlank()) return
        if (_isChatSending.value) return

        val effectivePrompt = trimmed.ifEmpty {
            when {
                attachedImage != null -> "Please analyze this image in detail."
                !attachedDocName.isNullOrBlank() -> "Please summarize and explain this file: $attachedDocName"
                else -> "Hello"
            }
        }

        val displayUserText = buildString {
            if (!attachedDocName.isNullOrBlank()) append("[File: $attachedDocName] ")
            if (attachedImage != null) append("[Photo attached] ")
            append(effectivePrompt)
        }

        chatJob = viewModelScope.launch {
            _isChatSending.value = true
            _chatError.value = null
            _streamingReply.value = ""

            val isTemp = _isTemporaryChat.value
            val priorHistory = _messages.value
            val userMsg = ChatMessage(
                id = "u_${UUID.randomUUID().toString().take(8)}",
                userId = "local",
                role = "user",
                text = displayUserText,
                showsCreatorPhoto = false
            )
            val updatedWithUser = priorHistory + userMsg
            _messages.value = updatedWithUser

            val chatId = if (isTemp) {
                null
            } else {
                (_activeChatId.value ?: store.createChatSession(
                    title = effectivePrompt.take(46),
                    modelMode = _selectedModel.value
                ).also { _activeChatId.value = it }).also {
                    store.saveMessages(it, updatedWithUser)
                }
            }

            try {
                val isDiagramReq = AiService.wantsDiagram(effectivePrompt)
                val diagramJob = if (isDiagramReq) {
                    async { aiService.fetchOrGenerateDiagram(store.appContext, effectivePrompt) }
                } else {
                    null
                }
                val promptForModel = if (isDiagramReq) {
                    "$effectivePrompt\n\n[Instruction: A labeled diagram image is being attached right above your reply. Write a well-explained, clear, textbook-style guide matching the user's language covering: (1) Brief Overview, (2) Every Important Labeled Part with its role/function in bullet points, (3) Step-by-Step Working/Flow matching the diagram arrows, and (4) Quick Summary / Study Tip.]"
                } else {
                    effectivePrompt
                }

                val outcome = aiService.streamChatTurn(
                    history = priorHistory,
                    userPrompt = promptForModel,
                    modelMode = _selectedModel.value,
                    language = _selectedLanguage.value,
                    memories = memories.value,
                    customInstructions = store.profile.value.customInstructions,
                    personaPrompt = _activePersona.value.systemPrompt,
                    attachedImage = attachedImage,
                    attachedDocumentText = attachedDocText
                ) { partial, _ ->
                    _streamingReply.value = partial
                }

                val diagram = diagramJob?.await()

                val modelMsg = ChatMessage(
                    id = "m_${UUID.randomUUID().toString().take(8)}",
                    userId = "local",
                    role = "model",
                    text = outcome.text,
                    modelUsed = outcome.modelUsed,
                    showsCreatorPhoto = outcome.showsCreatorPhoto,
                    diagramPath = diagram?.localPath,
                    diagramTitle = diagram?.title
                )
                val finalMessages = _messages.value + modelMsg
                _messages.value = finalMessages
                _streamingReply.value = null

                if (chatId != null) {
                    store.saveMessages(chatId, finalMessages)
                    store.updateChatMetadata(
                        chatId = chatId,
                        preview = outcome.text.replace("\n", " ").take(120),
                        modelMode = _selectedModel.value,
                        messageCount = finalMessages.size.toLong()
                    )
                }
                lastFailedPrompt = null
            } catch (e: TimeoutCancellationException) {
                _streamingReply.value = null
                lastFailedPrompt = effectivePrompt
                _chatError.value = "Response timed out. Tap Retry to try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation error", e)
                _streamingReply.value = null
                lastFailedPrompt = effectivePrompt
                _chatError.value = AiService.formatUserFriendlyError(e)
            } finally {
                _isChatSending.value = false
                chatJob = null
            }
        }
    }

    fun retryLastChatError() {
        if (_isChatSending.value) return
        val retryPrompt = lastFailedPrompt
            ?: _messages.value.lastOrNull { it.role == "user" }?.text
            ?: return
        viewModelScope.launch {
            _chatError.value = null
            _statusMessage.value = "Refreshing security token..."
            forceRefreshAppCheckTokenDetailed()
            val idx = _messages.value.indexOfLast { it.role == "user" }
            if (idx >= 0 && _messages.value.lastOrNull()?.role == "user") {
                _messages.value = _messages.value.take(idx)
            }
            sendChatMessage(retryPrompt)
        }
    }

    suspend fun runConnectionDiagnostics(): String = aiService.testConnectionHealth()

    fun stopGenerating() {
        val partial = _streamingReply.value?.trim().orEmpty()
        chatJob?.cancel()
        chatJob = null
        _isChatSending.value = false
        _streamingReply.value = null
        if (partial.isNotBlank()) {
            val stoppedMsg = ChatMessage(
                id = "m_${UUID.randomUUID().toString().take(8)}",
                userId = "local",
                role = "model",
                text = partial,
                modelUsed = _selectedModel.value.modelName
            )
            val finalMessages = _messages.value + stoppedMsg
            _messages.value = finalMessages
            val chatId = _activeChatId.value
            if (chatId != null && !_isTemporaryChat.value) {
                store.saveMessages(chatId, finalMessages)
                store.updateChatMetadata(
                    chatId = chatId,
                    preview = partial.replace("\n", " ").take(120),
                    modelMode = _selectedModel.value,
                    messageCount = finalMessages.size.toLong()
                )
            }
        }
    }

    fun editAndResendMessage(messageId: String, newText: String) {
        val clean = newText.trim()
        if (clean.isEmpty() || _isChatSending.value) return
        val idx = _messages.value.indexOfFirst { it.id == messageId }
        if (idx < 0) return
        _messages.value = _messages.value.take(idx)
        sendChatMessage(clean)
    }

    fun regenerateLastReply() {
        if (_isChatSending.value) return
        val current = _messages.value
        val lastUserIndex = current.indexOfLast { it.role == "user" }
        if (lastUserIndex < 0) return
        val promptText = current[lastUserIndex].text
        _messages.value = current.take(lastUserIndex)
        sendChatMessage(promptText)
    }

    // --- Voice Mode ---

    fun askVoiceAssistant(transcript: String, attachedImage: Bitmap? = null, onReadyToSpeak: (String) -> Unit) {
        val clean = transcript.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _voiceIsThinking.value = true
            _voiceError.value = null
            _voiceResponse.value = ""
            _voiceShowsCreator.value = AiService.wantsCreatorPhoto(clean)
            try {
                val outcome = aiService.streamChatTurn(
                    history = _messages.value.takeLast(8),
                    userPrompt = clean,
                    modelMode = AiModelMode.FLASH_LITE,
                    language = _selectedLanguage.value,
                    memories = memories.value,
                    customInstructions = store.profile.value.customInstructions,
                    personaPrompt = _activePersona.value.systemPrompt,
                    attachedImage = attachedImage
                ) { partial, _ ->
                    _voiceResponse.value = partial
                }
                _voiceResponse.value = outcome.text
                _voiceShowsCreator.value = outcome.showsCreatorPhoto
                if (_voiceAutoSpeak.value) {
                    onReadyToSpeak(outcome.text)
                }
            } catch (e: TimeoutCancellationException) {
                _voiceError.value = "Voice response timed out. Tap the orb to retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice AI error", e)
                _voiceError.value = AiService.formatUserFriendlyError(e)
            } finally {
                _voiceIsThinking.value = false
            }
        }
    }

    fun setVoiceError(message: String?) {
        _voiceError.value = message
    }

    // --- Image Studio ---

    fun generateImage(
        prompt: String,
        style: String,
        aspectPreset: ImageAspectPreset
    ) {
        if (prompt.isBlank()) {
            _imageState.value = ImageStudioState.Error("Please enter an image prompt.")
            return
        }
        viewModelScope.launch {
            _imageState.value = ImageStudioState.Loading
            try {
                val bitmap = aiService.generateImage(prompt, style, aspectPreset)
                _imageState.value = ImageStudioState.Success(bitmap, prompt)
            } catch (e: TimeoutCancellationException) {
                _imageState.value = ImageStudioState.Error("Image generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image Studio error", e)
                _imageState.value = ImageStudioState.Error(e.localizedMessage ?: "Image generation failed.")
            }
        }
    }

    private fun runTextStudio(
        target: MutableStateFlow<StudioTextState>,
        prompt: String,
        systemPrompt: String,
        modelMode: AiModelMode = AiModelMode.HYDROGEN,
        image: Bitmap? = null
    ) {
        if (prompt.isBlank()) {
            target.value = StudioTextState.Error("Please enter your request first.")
            return
        }
        viewModelScope.launch {
            target.value = StudioTextState.Loading
            try {
                val result = aiService.streamSinglePrompt(
                    prompt = prompt,
                    modelMode = modelMode,
                    systemPrompt = systemPrompt,
                    attachedImage = image
                ) { partial ->
                    target.value = StudioTextState.Streaming(partial)
                }
                target.value = StudioTextState.Success(result)
            } catch (e: TimeoutCancellationException) {
                target.value = StudioTextState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Studio generation error", e)
                target.value = StudioTextState.Error(e.localizedMessage ?: "Generation failed.")
            }
        }
    }

    fun runCodingStudio(language: String, task: String, mode: String) {
        val sys = "You are Mind Space Ai Coding Studio (created by $CREATOR_NAME). Provide clean, production-quality, runnable code. When generating HTML/Web apps, return a single complete self-contained HTML file with inline CSS and JavaScript inside a ```html block so Live Preview can render it directly."
        runTextStudio(_codingState, "Mode: $mode\nLanguage: $language\nTask:\n$task", sys, AiModelMode.REASONING)
    }

    fun runVideoStudio(taskType: String, prompt: String, image: Bitmap? = null) {
        val sys = "You are Mind Space Ai Video Studio (created by $CREATOR_NAME). Generate detailed, production-ready video scripts, scene-by-scene storyboards, viral hooks, timestamps, summaries, and captions."
        runTextStudio(_videoState, "Video Tool: $taskType\nDetails:\n$prompt", sys, AiModelMode.HYDROGEN, image)
    }

    fun runStudySolver(subject: String, question: String, image: Bitmap? = null) {
        val sys = "You are Mind Space Ai Study Tutor (created by $CREATOR_NAME). Explain step by step clearly with formulas, worked calculations, and key takeaways. Match the user's language (English, Roman Urdu, Urdu, or Sindhi)."
        runTextStudio(_studyTextState, "Subject: $subject\nQuestion:\n$question", sys, AiModelMode.REASONING, image)
    }

    fun runQuizGenerator(topic: String, difficulty: String) {
        if (topic.isBlank()) {
            _quizState.value = QuizStudioState.Error("Please enter a quiz topic.")
            return
        }
        viewModelScope.launch {
            _quizState.value = QuizStudioState.Loading
            try {
                val questions = aiService.generateQuiz(topic, difficulty, 5)
                _quizState.value = QuizStudioState.Success(topic, questions)
            } catch (e: TimeoutCancellationException) {
                _quizState.value = QuizStudioState.Error("Quiz generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz error", e)
                _quizState.value = QuizStudioState.Error(e.localizedMessage ?: "Failed to generate quiz.")
            }
        }
    }

    fun runWritingStudio(format: String, tone: String, language: String, prompt: String) {
        val sys = "You are Mind Space Ai Writing Studio (created by $CREATOR_NAME). Produce polished, natural, publication-ready writing in $language with a $tone tone."
        runTextStudio(_writingState, "Format: $format\nTone: $tone\nLanguage: $language\nBrief:\n$prompt", sys, AiModelMode.HYDROGEN)
    }

    fun askLiveCameraFrame(prompt: String, frame: Bitmap, onComplete: (String) -> Unit = {}) {
        val sys = "You are Mind Space Ai Live Camera Assistant (created by $CREATOR_NAME). You are looking at a live camera snapshot from the user's phone. Give a clear, concise, direct answer suitable for reading aloud. Match the user's language (English, Roman Urdu, Urdu, or Sindhi)."
        viewModelScope.launch {
            _liveCameraState.value = StudioTextState.Loading
            try {
                val result = aiService.streamSinglePrompt(
                    prompt = prompt.ifBlank { "Describe what you see and explain anything useful." },
                    modelMode = AiModelMode.HYDROGEN,
                    systemPrompt = sys,
                    attachedImage = frame
                ) { partial ->
                    _liveCameraState.value = StudioTextState.Streaming(partial)
                }
                _liveCameraState.value = StudioTextState.Success(result)
                onComplete(result)
            } catch (e: TimeoutCancellationException) {
                _liveCameraState.value = StudioTextState.Error("Camera analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live camera error", e)
                _liveCameraState.value = StudioTextState.Error(e.localizedMessage ?: "Camera analysis failed.")
            }
        }
    }

    fun clearLiveCameraAnswer() {
        _liveCameraState.value = StudioTextState.Idle
    }

    fun runResearchStudio(mode: String, query: String) {
        if (query.isBlank()) {
            _researchState.value = StudioTextState.Error("Please enter your search or research topic.")
            return
        }
        val sys = "You are Mind Space Ai Live Research Assistant (created by $CREATOR_NAME). Use live web search when available and provide a structured briefing with Executive Summary, Key Facts, Latest Details, and Actionable Takeaways. Match the user's language."
        viewModelScope.launch {
            _researchState.value = StudioTextState.Loading
            _researchSources.value = emptyList()
            _researchQueries.value = emptyList()
            try {
                val result = aiService.runGroundedResearch(
                    prompt = "Task: $mode\nQuery/URL/Article:\n$query",
                    systemPrompt = sys
                ) { partial ->
                    _researchState.value = StudioTextState.Streaming(partial)
                }
                _researchSources.value = result.sources
                _researchQueries.value = result.searchQueries
                _researchState.value = StudioTextState.Success(result.text)
            } catch (e: TimeoutCancellationException) {
                _researchState.value = StudioTextState.Error("Research timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Research error", e)
                _researchState.value = StudioTextState.Error(e.localizedMessage ?: "Research failed.")
            }
        }
    }

    fun runDocAnalysis(
        fileName: String,
        docText: String,
        question: String,
        image: Bitmap? = null,
        extraPages: List<Bitmap> = emptyList()
    ) {
        val sys = "You are Mind Space Ai Document & Photo Assistant (created by $CREATOR_NAME). Analyze attached images, rendered PDF pages, Word/Excel/PowerPoint text, or files accurately, summarize clearly, and answer questions directly."
        val prompt = buildString {
            append("File/Source: $fileName\n")
            if (docText.isNotBlank()) append("Extracted content:\n${docText.take(20_000)}\n\n")
            append("Question: ${question.ifBlank { "Summarize this file and list the most important takeaways." }}")
        }
        if (prompt.isBlank()) {
            _docState.value = StudioTextState.Error("Please attach a file/photo or enter a question.")
            return
        }
        viewModelScope.launch {
            _docState.value = StudioTextState.Loading
            try {
                val result = aiService.streamSinglePrompt(
                    prompt = prompt,
                    modelMode = AiModelMode.HYDROGEN,
                    systemPrompt = sys,
                    attachedImage = image,
                    attachedImages = extraPages
                ) { partial ->
                    _docState.value = StudioTextState.Streaming(partial)
                }
                _docState.value = StudioTextState.Success(result)
            } catch (e: TimeoutCancellationException) {
                _docState.value = StudioTextState.Error("Document analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Document analysis error", e)
                _docState.value = StudioTextState.Error(e.localizedMessage ?: "Document analysis failed.")
            }
        }
    }

    fun runChartGenerator(prompt: String) {
        if (prompt.isBlank()) {
            _chartState.value = ChartStudioState.Error("Please describe the data or paste numbers to chart.")
            return
        }
        viewModelScope.launch {
            _chartState.value = ChartStudioState.Loading
            try {
                val result = aiService.generateChartData(prompt)
                _chartState.value = ChartStudioState.Success(result)
            } catch (e: TimeoutCancellationException) {
                _chartState.value = ChartStudioState.Error("Chart generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chart error", e)
                _chartState.value = ChartStudioState.Error(e.localizedMessage ?: "Failed to build chart.")
            }
        }
    }

    fun addMemory(content: String, category: String) {
        store.addMemory(content, category)
        _statusMessage.value = "Memory saved!"
    }

    fun deleteMemory(memoryId: String) {
        store.deleteMemory(memoryId)
    }

    fun exportBackupJson(): String = store.exportBackupJson()

    fun importBackupJson(raw: String): Result<String> {
        val result = store.importBackupJson(raw)
        result.onSuccess { msg ->
            _darkTheme.value = store.profile.value.darkTheme
            _selectedLanguage.value = store.profile.value.preferredLanguage
            _selectedModel.value = AiModelMode.fromId(store.profile.value.preferredModel)
            _statusMessage.value = msg
        }
        return result
    }

    companion object {
        fun provideFactory(store: LocalDataStore): ViewModelProvider.Factory = viewModelFactory {
            initializer { MindSpaceViewModel(store = store) }
        }
    }
}
