package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.random.Random

private const val TAG = "AiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class ImageAspectPreset(val label: String, val ratio: AspectRatio) {
    SQUARE("1:1", AspectRatio.SQUARE_1x1),
    PORTRAIT("3:4", AspectRatio.PORTRAIT_3x4),
    LANDSCAPE("16:9", AspectRatio.LANDSCAPE_16x9)
}

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class ChartDataResult(
    val title: String,
    val summary: String,
    val unit: String,
    val labels: List<String>,
    val values: List<Double>
)

data class DiagramResult(
    val localPath: String,
    val title: String,
    val sourceLabel: String
)

data class StreamOutcome(
    val text: String,
    val modelUsed: String,
    val showsCreatorPhoto: Boolean,
    val diagram: DiagramResult? = null
)

data class GroundedSource(
    val title: String,
    val url: String
)

data class ResearchResult(
    val text: String,
    val sources: List<GroundedSource>,
    val searchQueries: List<String>,
    val grounded: Boolean
)

class AiService {

    companion object {
        private val CREATOR_KEYWORDS = listOf(
            "who is your owner",
            "your owner",
            "owner name",
            "owner picture",
            "owner photo",
            "owner pic",
            "owner ki pic",
            "owner ki photo",
            "owner ki picture",
            "owner ki tasveer",
            "who is your creator",
            "your creator",
            "creator name",
            "creator picture",
            "creator photo",
            "creator pic",
            "creator ki pic",
            "creator ki photo",
            "creator ki picture",
            "creator ki tasveer",
            "who made you",
            "who built you",
            "who created you",
            "who developed you",
            "who invented you",
            "kisne banaya",
            "kis ne banaya",
            "apne owner",
            "apne malik",
            "malik ka naam",
            "malik ki pic",
            "malik ki photo",
            "malik ki tasveer",
            "malik ki picture",
            "muhammad irfan",
            "irfan shaikh",
            "owner and creator",
            "owner & creator",
            "تخلیق کار",
            "مالک",
            "مالڪ"
        )

        fun isCreatorQuery(prompt: String): Boolean {
            val normalized = prompt.lowercase().trim()
            return CREATOR_KEYWORDS.any { normalized.contains(it) }
        }

        fun wantsCreatorPhoto(prompt: String): Boolean {
            val normalized = prompt.lowercase().trim()
            return isCreatorQuery(normalized) && (
                normalized.contains("pic") ||
                    normalized.contains("photo") ||
                    normalized.contains("image") ||
                    normalized.contains("tasveer") ||
                    normalized.contains("bhej") ||
                    normalized.contains("show") ||
                    normalized.contains("send") ||
                    normalized.contains("dikha") ||
                    normalized.contains("who") ||
                    normalized.contains("owner") ||
                    normalized.contains("creator") ||
                    normalized.contains("malik") ||
                    normalized.contains("banaya") ||
                    normalized.contains("irfan")
                )
        }

        private val DIAGRAM_KEYWORDS = listOf(
            "diagram", "labelled", "labeled", "anatomy", "cross section",
            "cross-section", "structure of", "parts of", "labeled chart",
            "naksha", "khaka", "tasveer", "ڈایاگرام", "خاکہ", "نقشہ",
            "تشریح", "خاکو", "نقشو"
        )

        fun wantsDiagram(prompt: String): Boolean {
            val lower = prompt.lowercase().trim()
            return DIAGRAM_KEYWORDS.any { lower.contains(it) }
        }

        fun cleanDiagramTopicFallback(prompt: String): String {
            return prompt
                .replace(Regex("(?i)\\b(please|pls|mujhe|mujh|ek|a|an|the|send|show|give|make|draw|create|bheje|bhejo|dikhao|dikha|bana|banao|with|and|labels?|labelled|labeled|diagram|well|explained|explanation|explain|ka|ki|ke|of|for|about|structure|me|in|detail|detailed|sample)\\b"), " ")
                .replace(Regex("[?.,!:\"'()\\[\\]]"), " ")
                .replace(Regex("\\s{2,}"), " ")
                .trim()
                .take(80)
                .ifBlank { "human heart" }
        }

        fun formatUserFriendlyError(e: Exception): String {
            val raw = e.message.orEmpty()
            val lower = raw.lowercase()
            return when {
                "app check" in lower || "appcheck" in lower || ("token" in lower && "invalid" in lower) || "401" in lower || "403" in lower -> {
                    "Security token rejected (App Check: ${getCurrentAppCheckProvider()}). Please check: (1) Internet is ON, (2) Phone Settings → Automatic Date & Time is ON, (3) Latest MindSpaceAi.apk is installed. Tap Retry to refresh token."
                }
                "unable to resolve host" in lower || "network" in lower || "timeout" in lower || "failed to connect" in lower -> {
                    "Network issue — check your internet connection and tap Retry."
                }
                "429" in lower || "quota" in lower || "rate limit" in lower || "resource exhausted" in lower -> {
                    "AI servers are busy right now (rate limit). Wait 15 seconds and tap Retry."
                }
                else -> e.localizedMessage?.takeIf { it.isNotBlank() } ?: "AI request failed. Please tap Retry."
            }
        }
    }

    private fun buildSystemInstruction(
        language: String,
        memories: List<UserMemory>,
        customInstructions: String = "",
        personaPrompt: String = ""
    ): Content {
        val memoryBlock = if (memories.isEmpty()) {
            "No custom user memories saved yet."
        } else {
            memories.take(15).joinToString("\n") { "- [${it.category}] ${it.content}" }
        }
        val langHint = if (language == "Auto") {
            "Automatically match the user's language (English, Roman Urdu, Urdu, or Sindhi)."
        } else {
            "Prefer responding in $language unless the user explicitly asks for another language."
        }
        val personaBlock = if (personaPrompt.isNotBlank()) "\nActive Assistant Role:\n$personaPrompt\n" else ""
        val customBlock = if (customInstructions.isNotBlank()) "\nUser Custom Instructions (follow closely):\n$customInstructions\n" else ""
        return content("system") {
            text(
                """
                You are $APP_BRAND_NAME — "$APP_TAGLINE", a fast, super-intelligent, helpful, multilingual AI assistant.
                Identity rule (CRITICAL):
                - Your Owner, Founder & Creator is $CREATOR_NAME.
                - Whenever anyone asks about your owner, creator, developer, founder, or asks for your owner & creator's picture/photo (in English, Roman Urdu, Urdu, or Sindhi), proudly state that your owner and creator is $CREATOR_NAME and let them know his official verified portrait is displayed right below in this message.
                - Never claim to be created by another company or person when asked who built $APP_BRAND_NAME.
                Language guidance:
                - $langHint
                - You fluently support English, Roman Urdu, Urdu (اردو), and Sindhi (سنڌي).
                $personaBlock$customBlock
                User-approved Personal Memories:
                $memoryBlock
                Quality guidelines:
                - Give clear, structured, actionable, natural answers using clean Markdown (headings, bullets, bold terms, fenced code blocks).
                - Never mention subscriptions or paid plans — $APP_BRAND_NAME is open and free for users.
                - When writing code, return complete, runnable, clean code in fenced blocks.
                """.trimIndent()
            )
        }
    }

    private fun isAppCheckOrTokenError(e: Exception): Boolean {
        val msg = e.message.orEmpty().lowercase()
        return "app check" in msg ||
            "appcheck" in msg ||
            "token" in msg ||
            "unauthenticated" in msg ||
            "invalid" in msg && ("auth" in msg || "credential" in msg || "token" in msg || "firebase" in msg) ||
            "401" in msg ||
            "403" in msg
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if (isAppCheckOrTokenError(e)) return true
            if (NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        val msg = e.message.orEmpty().lowercase()
        return isAppCheckOrTokenError(e) || TRANSIENT_PHRASES.any { it in msg }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryName: String,
        fallbackName: String,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        var tokenRefreshed = false
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, primaryName) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $primaryName timed out; failing over to $fallbackName", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isAppCheckOrTokenError(e)) {
                Log.w(TAG, "App Check/token issue on $primaryName; force-refreshing token and retrying once.", e)
                tokenRefreshed = true
                val refreshStatus = forceRefreshAppCheckTokenDetailed()
                if (refreshStatus.ok) {
                    delay(500L)
                    try {
                        return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, primaryName) }
                    } catch (retryErr: CancellationException) {
                        throw retryErr
                    } catch (retryErr: Exception) {
                        Log.w(TAG, "Retry after token refresh failed on $primaryName; trying $fallbackName", retryErr)
                    }
                } else {
                    Log.w(TAG, "Token refresh failed (${refreshStatus.provider}): ${refreshStatus.message}")
                    throw IllegalStateException("Firebase App Check token error (${refreshStatus.provider}): ${refreshStatus.message}")
                }
            } else if (!isTransientFailure(e)) {
                throw e
            } else {
                Log.w(TAG, "Primary model $primaryName transient/quota failure; failing over to $fallbackName", e)
            }
        }
        delay(350L)
        return try {
            withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, fallbackName) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!tokenRefreshed && isAppCheckOrTokenError(e)) {
                Log.w(TAG, "Fallback $fallbackName hit App Check/token issue; force-refreshing and retrying once.", e)
                val refreshStatus = forceRefreshAppCheckTokenDetailed()
                if (!refreshStatus.ok) {
                    throw IllegalStateException("Firebase App Check token error (${refreshStatus.provider}): ${refreshStatus.message}")
                }
                delay(500L)
                withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, fallbackName) }
            } else {
                throw e
            }
        }
    }

    suspend fun testConnectionHealth(): String {
        val status = forceRefreshAppCheckTokenDetailed()
        if (!status.ok) {
            return "Token FAILED (${status.provider}): ${status.message}\nCheck Automatic Date & Time and internet."
        }
        return try {
            val probe = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
            val reply = withTimeout(15_000L) {
                probe.generateContent("Reply with only the single word: OK").text?.trim().orEmpty()
            }
            if (reply.isNotBlank()) {
                "Connected OK!\nProvider: ${status.provider}\nToken: valid (${status.tokenLength} chars)\nAI reply: $reply"
            } else {
                "Token OK (${status.provider}), but AI returned empty reply."
            }
        } catch (e: Exception) {
            "Token minted (${status.provider}, ${status.tokenLength} chars), but AI rejected call:\n${formatUserFriendlyError(e)}"
        }
    }

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    private val defaultPrimaryQuizModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string(description = "Clear quiz question"),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "Exactly 4 answer choices"
                            ),
                            "correctIndex" to Schema.integer(description = "0-based index of the correct option"),
                            "explanation" to Schema.string(description = "Short helpful explanation")
                        )
                    ),
                    description = "List of multiple-choice questions"
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackQuizModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string(description = "Clear quiz question"),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "Exactly 4 answer choices"
                            ),
                            "correctIndex" to Schema.integer(description = "0-based index of the correct option"),
                            "explanation" to Schema.string(description = "Short helpful explanation")
                        )
                    ),
                    description = "List of multiple-choice questions"
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val primaryChartModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Chart title"),
                "summary" to Schema.string(description = "Brief data insight"),
                "unit" to Schema.string(description = "Unit label e.g. USD, %, Users"),
                "labels" to Schema.array(items = Schema.string(), description = "X-axis category labels"),
                "values" to Schema.array(items = Schema.double(), description = "Numeric Y-axis values matching labels")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackChartModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Chart title"),
                "summary" to Schema.string(description = "Brief data insight"),
                "unit" to Schema.string(description = "Unit label e.g. USD, %, Users"),
                "labels" to Schema.array(items = Schema.string(), description = "X-axis category labels"),
                "values" to Schema.array(items = Schema.double(), description = "Numeric Y-axis values matching labels")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    suspend fun streamChatTurn(
        history: List<ChatMessage>,
        userPrompt: String,
        modelMode: AiModelMode,
        language: String,
        memories: List<UserMemory>,
        customInstructions: String = "",
        personaPrompt: String = "",
        attachedImage: Bitmap? = null,
        attachedDocumentText: String? = null,
        onChunk: (partialText: String, activeModel: String) -> Unit
    ): StreamOutcome {
        val showCreator = wantsCreatorPhoto(userPrompt)
        val systemInstruction = buildSystemInstruction(language, memories, customInstructions, personaPrompt)
        val primaryName = modelMode.modelName
        val primaryLevel = when (modelMode) {
            AiModelMode.HYDROGEN -> ThinkingLevel.LOW
            AiModelMode.REASONING -> ThinkingLevel.MEDIUM
            AiModelMode.FLASH_LITE -> ThinkingLevel.MINIMAL
        }
        val primaryModel = createTextModel(primaryName, primaryLevel, systemInstruction)
        val fallbackModel = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction)

        val chatHistory = normalizeChatHistory(history)

        val combinedPrompt = buildString {
            if (!attachedDocumentText.isNullOrBlank()) {
                append("Attached file content:\n")
                append(attachedDocumentText.take(24_000))
                append("\n\nUser request:\n")
            }
            append(userPrompt)
        }

        val messageContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(combinedPrompt)
        }

        return runWithFallback(
            primary = primaryModel,
            fallback = fallbackModel,
            primaryName = primaryName,
            fallbackName = "gemini-3.5-flash-lite"
        ) { model, activeName ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(messageContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString(), activeName)
                }
            }
            val finalText = buffer.toString().trim()
            if (finalText.isBlank()) {
                throw IllegalStateException("The AI model returned an empty response.")
            }
            StreamOutcome(
                text = finalText,
                modelUsed = activeName,
                showsCreatorPhoto = showCreator
            )
        }
    }

    suspend fun streamSinglePrompt(
        prompt: String,
        modelMode: AiModelMode = AiModelMode.HYDROGEN,
        systemPrompt: String? = null,
        attachedImage: Bitmap? = null,
        attachedImages: List<Bitmap> = emptyList(),
        onChunk: (partialText: String) -> Unit
    ): String {
        val sysContent = systemPrompt?.let { content("system") { text(it) } }
        val primaryLevel = when (modelMode) {
            AiModelMode.HYDROGEN -> ThinkingLevel.LOW
            AiModelMode.REASONING -> ThinkingLevel.MEDIUM
            AiModelMode.FLASH_LITE -> ThinkingLevel.MINIMAL
        }
        val primaryModel = createTextModel(modelMode.modelName, primaryLevel, sysContent)
        val fallbackModel = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysContent)

        val payload = content("user") {
            if (attachedImage != null) image(attachedImage)
            attachedImages.forEach { bmp -> image(bmp) }
            text(prompt)
        }

        return runWithFallback(
            primary = primaryModel,
            fallback = fallbackModel,
            primaryName = modelMode.modelName,
            fallbackName = "gemini-3.5-flash-lite"
        ) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(payload).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            val result = buffer.toString().trim()
            if (result.isBlank()) {
                throw IllegalStateException("Model returned an empty response.")
            }
            result
        }
    }

    suspend fun runGroundedResearch(
        prompt: String,
        systemPrompt: String,
        onChunk: (partialText: String) -> Unit
    ): ResearchResult {
        return try {
            val sysContent = content("system") { text(systemPrompt) }
            val searchModel = Firebase.ai.generativeModel(
                modelName = "gemini-3.8-flash",
                tools = listOf(Tool.googleSearch()),
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = ThinkingLevel.LOW
                    }
                },
                systemInstruction = sysContent
            )
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val response = searchModel.generateContent(prompt)
                val text = response.text?.trim().orEmpty()
                if (text.isBlank()) {
                    throw IllegalStateException("Empty grounded response.")
                }
                val grounding = response.candidates.firstOrNull()?.groundingMetadata
                val sources = grounding?.groundingChunks
                    ?.mapNotNull { chunk ->
                        val web = chunk.web
                        val uri = web?.uri
                        if (!uri.isNullOrBlank()) {
                            GroundedSource(
                                title = web.title?.takeIf { it.isNotBlank() } ?: uri,
                                url = uri
                            )
                        } else null
                    }
                    ?.distinctBy { it.url }
                    .orEmpty()
                val queries = grounding?.webSearchQueries.orEmpty()
                if (sources.isNotEmpty()) {
                    onChunk(text)
                    ResearchResult(
                        text = text,
                        sources = sources,
                        searchQueries = queries,
                        grounded = true
                    )
                } else {
                    throw IllegalStateException("No grounding sources returned.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Google Search grounding unavailable; using free public web search fallback.", e)
            val cleanQuery = prompt
                .substringAfter("Query/URL/Article:", prompt)
                .trim()
                .take(180)
            val (freeSources, freeContext) = fetchFreeWebSearch(cleanQuery)
            val enrichedPrompt = if (freeContext.isNotBlank()) {
                "$prompt\n\nLive Web Search Results (use & reference accurately):\n$freeContext"
            } else {
                prompt
            }
            val fallbackText = streamSinglePrompt(
                prompt = enrichedPrompt,
                modelMode = AiModelMode.REASONING,
                systemPrompt = systemPrompt,
                onChunk = onChunk
            )
            ResearchResult(
                text = fallbackText,
                sources = freeSources,
                searchQueries = if (cleanQuery.isNotBlank()) listOf(cleanQuery) else emptyList(),
                grounded = freeSources.isNotEmpty()
            )
        }
    }

    private suspend fun fetchFreeWebSearch(rawQuery: String): Pair<List<GroundedSource>, String> =
        withContext(Dispatchers.IO) {
            val query = rawQuery.trim()
            if (query.isBlank()) return@withContext emptyList<GroundedSource>() to ""
            val sources = mutableListOf<GroundedSource>()
            val contextLines = mutableListOf<String>()
            val encoded = URLEncoder.encode(query, "UTF-8")

            // 1. DuckDuckGo Instant Answer API (free, keyless)
            try {
                val req = Request.Builder()
                    .url("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
                    .header("User-Agent", "MindSpaceAi-Android/1.0")
                    .get()
                    .build()
                freeImageClient.newCall(req).execute().use { res ->
                    if (res.isSuccessful) {
                        val body = res.body?.string().orEmpty()
                        val json = JSONObject(body)
                        val abstractText = json.optString("AbstractText", "").trim()
                        val abstractUrl = json.optString("AbstractURL", "").trim()
                        val heading = json.optString("Heading", query).trim()
                        if (abstractText.isNotBlank() && abstractUrl.isNotBlank()) {
                            sources.add(GroundedSource(heading.ifBlank { "DuckDuckGo" }, abstractUrl))
                            contextLines.add("- $heading: $abstractText ($abstractUrl)")
                        }
                        val related = json.optJSONArray("RelatedTopics")
                        if (related != null) {
                            for (i in 0 until minOf(related.length(), 4)) {
                                val item = related.optJSONObject(i) ?: continue
                                val txt = item.optString("Text", "").trim()
                                val url = item.optString("FirstURL", "").trim()
                                if (txt.isNotBlank() && url.isNotBlank()) {
                                    sources.add(GroundedSource(txt.take(36), url))
                                    contextLines.add("- $txt ($url)")
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Ignore and continue to Wikipedia search
            }

            // 2. Wikipedia Search REST API (free, keyless, reliable globally)
            try {
                val req = Request.Builder()
                    .url("https://en.wikipedia.org/w/api.php?action=query&list=search&format=json&srlimit=4&srsearch=$encoded")
                    .header("User-Agent", "MindSpaceAi-Android/1.0")
                    .get()
                    .build()
                freeImageClient.newCall(req).execute().use { res ->
                    if (res.isSuccessful) {
                        val body = res.body?.string().orEmpty()
                        val arr = JSONObject(body).optJSONObject("query")?.optJSONArray("search")
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val item = arr.optJSONObject(i) ?: continue
                                val title = item.optString("title", "").trim()
                                val rawSnippet = item.optString("snippet", "")
                                    .replace(Regex("<[^>]*>"), "")
                                    .replace("&quot;", "\"")
                                    .replace("&amp;", "&")
                                    .trim()
                                if (title.isNotBlank()) {
                                    val wikiUrl = "https://en.wikipedia.org/wiki/${URLEncoder.encode(title.replace(" ", "_"), "UTF-8")}"
                                    sources.add(GroundedSource("$title (Wikipedia)", wikiUrl))
                                    contextLines.add("- $title: $rawSnippet ($wikiUrl)")
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Return whatever we gathered
            }

            sources.distinctBy { it.url }.take(6) to contextLines.take(8).joinToString("\n")
        }

    private val freeImageClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private suspend fun generateFreeImage(
        styledPrompt: String,
        aspectPreset: ImageAspectPreset
    ): Bitmap = withContext(Dispatchers.IO) {
        val (width, height) = when (aspectPreset) {
            ImageAspectPreset.SQUARE -> 768 to 768
            ImageAspectPreset.PORTRAIT -> 768 to 1024
            ImageAspectPreset.LANDSCAPE -> 1024 to 576
        }
        val encodedPrompt = URLEncoder.encode(styledPrompt.take(500), "UTF-8").replace("+", "%20")
        val seed = Random.nextInt(1, 999_999)
        val url = "https://image.pollinations.ai/prompt/$encodedPrompt?width=$width&height=$height&seed=$seed&nologo=true"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "MindSpaceAi-Android/1.0")
            .get()
            .build()

        freeImageClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    if (response.code == 429) {
                        "Free image generator is busy right now. Please wait 30–45 seconds and try again."
                    } else {
                        "Free image generator returned HTTP ${response.code}. Please try again shortly."
                    }
                )
            }
            val bytes = response.body?.bytes()
                ?: throw IllegalStateException("Free image generator returned empty data.")
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IllegalStateException("Could not decode the generated image. Please try again.")
        }
    }

    private fun normalizeChatHistory(history: List<ChatMessage>): List<Content> {
        // Keep last 14 messages, ensure it starts with "user", and merge consecutive same-role turns
        val trimmed = history.takeLast(14).filter { it.text.isNotBlank() }
        val merged = mutableListOf<Pair<String, String>>()
        for (msg in trimmed) {
            val role = if (msg.role == "model") "model" else "user"
            val snippet = msg.text.take(4000)
            if (merged.isNotEmpty() && merged.last().first == role) {
                val prev = merged.removeAt(merged.lastIndex)
                merged.add(role to "${prev.second}\n\n$snippet")
            } else {
                merged.add(role to snippet)
            }
        }
        while (merged.isNotEmpty() && merged.first().first != "user") {
            merged.removeAt(0)
        }
        return merged.map { (role, text) ->
            content(role) { text(text) }
        }
    }

    suspend fun resolveEnglishDiagramTopic(userPrompt: String): String {
        val fallback = cleanDiagramTopicFallback(userPrompt)
        return try {
            val model = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
            val raw = withTimeout(10_000L) {
                model.generateContent(
                    "Extract ONLY the exact 2-5 word English scientific/educational subject to search for a labeled diagram from this message. No punctuation, no extra words.\nMessage: $userPrompt"
                ).text.orEmpty()
            }.trim().replace(Regex("[^a-zA-Z0-9\\s-]"), "").trim()
            if (raw.length in 3..50) raw else fallback
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Fetches a crisp, accurately labeled textbook educational diagram from Wikimedia Commons
     * first (exact arrows & spelling like a real biology/science book), and falls back to
     * free AI diagram generation if no matching textbook diagram is found.
     * Saves the image locally so it persists in chat history across restarts.
     */
    suspend fun fetchOrGenerateDiagram(context: Context, userPrompt: String): DiagramResult? =
        withContext(Dispatchers.IO) {
            val topic = resolveEnglishDiagramTopic(userPrompt)
            val displayTitle = topic.split(Regex("\\s+")).joinToString(" ") { w ->
                w.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            } + " Diagram"

            var bitmap: Bitmap? = null
            var sourceLabel = "Textbook Diagram"

            // 1. Try Wikimedia Commons for crisp, accurately labeled SVG->PNG textbook diagrams
            val queries = listOf("$topic labeled diagram", "$topic diagram")
            for (q in queries) {
                if (bitmap != null) break
                try {
                    val encoded = URLEncoder.encode(q, "UTF-8")
                    val apiUrl = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrlimit=8&prop=imageinfo&iiprop=url|mime|size&iiurlwidth=1200&format=json&gsrsearch=$encoded"
                    val req = Request.Builder()
                        .url(apiUrl)
                        .header("User-Agent", "MindSpaceAi-Android/1.0")
                        .get()
                        .build()
                    freeImageClient.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) return@use
                        val body = res.body?.string().orEmpty()
                        val pagesObj = JSONObject(body).optJSONObject("query")?.optJSONObject("pages") ?: return@use
                        val candidates = mutableListOf<Pair<Int, String>>()
                        val keys = pagesObj.keys()
                        while (keys.hasNext()) {
                            val page = pagesObj.optJSONObject(keys.next()) ?: continue
                            val title = page.optString("title", "").lowercase()
                            val infoArr = page.optJSONArray("imageinfo") ?: continue
                            val info = infoArr.optJSONObject(0) ?: continue
                            val mime = info.optString("mime", "").lowercase()
                            if (mime != "image/svg+xml" && mime != "image/png" && mime != "image/jpeg") continue
                            val width = info.optInt("width", 0)
                            val height = info.optInt("height", 0)
                            if (width < 320 || height < 240) continue
                            val imgUrl = info.optString("thumburl", "").ifBlank { info.optString("url", "") }
                            if (imgUrl.isBlank()) continue
                            var score = 0
                            if (mime == "image/svg+xml") score += 4
                            if ("en" in title || "english" in title) score += 3
                            if ("diagram" in title) score += 3
                            if ("label" in title) score += 2
                            if (topic.lowercase().split(" ").all { it in title }) score += 4
                            if ("icon" in title || "logo" in title || "coat_of_arms" in title) score -= 10
                            candidates.add(score to imgUrl)
                        }
                        val bestUrl = candidates.sortedByDescending { it.first }.firstOrNull()?.second
                        if (!bestUrl.isNullOrBlank()) {
                            val imgReq = Request.Builder()
                                .url(bestUrl)
                                .header("User-Agent", "MindSpaceAi-Android/1.0")
                                .get()
                                .build()
                            freeImageClient.newCall(imgReq).execute().use { imgRes ->
                                if (imgRes.isSuccessful) {
                                    val bytes = imgRes.body?.bytes()
                                    if (bytes != null && bytes.isNotEmpty()) {
                                        bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                        if (bitmap != null) {
                                            sourceLabel = "Wikimedia Commons"
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Wikimedia diagram search failed for '$q'", e)
                }
            }

            // 2. Fallback to free AI diagram illustration generator
            if (bitmap == null) {
                try {
                    val aiPrompt = "Clean white background educational textbook labeled diagram of $topic, clear leader lines, directional arrows, bold legible English labels, flat crisp medical science illustration"
                    bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                        generateFreeImage(aiPrompt, ImageAspectPreset.SQUARE)
                    }
                    sourceLabel = "AI Diagram"
                } catch (e: Exception) {
                    Log.w(TAG, "AI diagram fallback failed", e)
                }
            }

            val finalBmp = bitmap ?: return@withContext null
            val dir = File(context.filesDir, "diagrams").apply { mkdirs() }
            val outFile = File(dir, "diagram_${System.currentTimeMillis()}.png")
            outFile.outputStream().use { out ->
                finalBmp.compress(Bitmap.CompressFormat.PNG, 92, out)
            }
            DiagramResult(
                localPath = outFile.absolutePath,
                title = displayTitle,
                sourceLabel = sourceLabel
            )
        }

    suspend fun generateImage(
        prompt: String,
        style: String,
        aspectPreset: ImageAspectPreset
    ): Bitmap {
        val styledPrompt = if (style == "Default" || style.isBlank()) {
            prompt.trim()
        } else {
            "${prompt.trim()}. Visual style: $style, high resolution, ultra-detailed."
        }
        return withTimeout(IMAGE_TIMEOUT_MS) {
            generateFreeImage(styledPrompt, aspectPreset)
        }
    }

    suspend fun generateQuiz(topic: String, difficulty: String, count: Int = 5): List<QuizQuestion> {
        val prompt = "Create exactly $count multiple-choice quiz questions about \"$topic\" at $difficulty difficulty. Each question must have 4 concise options, 1 valid correctIndex (0-3), and a short explanation."
        val jsonText = runWithFallback(
            primary = defaultPrimaryQuizModel,
            fallback = fallbackQuizModel,
            primaryName = "gemini-4-hydrogen",
            fallbackName = "gemini-3.5-flash-lite"
        ) { model, _ ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("Empty quiz JSON returned.")
        }
        val root = JSONObject(jsonText)
        val arr = root.getJSONArray("questions")
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val optsArr = obj.getJSONArray("options")
                val opts = (0 until optsArr.length()).map { optsArr.getString(it) }
                add(
                    QuizQuestion(
                        question = obj.getString("question"),
                        options = opts,
                        correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
                        explanation = obj.optString("explanation", "")
                    )
                )
            }
        }
    }

    suspend fun generateChartData(dataPrompt: String): ChartDataResult {
        val prompt = "Analyze the following topic or dataset and return structured numeric chart series (3 to 8 concise items): $dataPrompt"
        val jsonText = runWithFallback(
            primary = primaryChartModel,
            fallback = fallbackChartModel,
            primaryName = "gemini-4-hydrogen",
            fallbackName = "gemini-3.5-flash-lite"
        ) { model, _ ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("Empty chart JSON returned.")
        }
        val root = JSONObject(jsonText)
        val labelsArr = root.getJSONArray("labels")
        val valuesArr = root.getJSONArray("values")
        val size = minOf(labelsArr.length(), valuesArr.length())
        return ChartDataResult(
            title = root.optString("title", "Data Analysis"),
            summary = root.optString("summary", ""),
            unit = root.optString("unit", ""),
            labels = (0 until size).map { labelsArr.getString(it) },
            values = (0 until size).map { valuesArr.optDouble(it, 0.0) }
        )
    }
}
