package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val CREATOR_NAME = "Muhammad Irfan Shaikh"
const val APP_BRAND_NAME = "Mind Space Ai"
const val APP_TAGLINE = "Your Ultimate AI Super Assistant"

val SUPPORTED_LANGUAGES = listOf("Auto", "English", "Roman Urdu", "Urdu", "Sindhi")
val MEMORY_CATEGORIES = listOf("Preference", "Language", "Work", "Study", "Personal")

enum class AiModelMode(val id: String, val label: String, val subtitle: String, val modelName: String) {
    HYDROGEN("HYDROGEN", "Hydrogen Fast", "Balanced speed & intelligence", "gemini-4-hydrogen"),
    REASONING("REASONING", "Deep Reasoning", "Complex math, code & analysis", "gemini-4-hydrogen"),
    FLASH_LITE("FLASH_LITE", "Flash Turbo", "Instant lightweight responses", "gemini-3.5-flash-lite");

    companion object {
        fun fromId(raw: String?): AiModelMode =
            entries.firstOrNull { it.id == raw } ?: HYDROGEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val verifiedBadge: Boolean = true,
    val preferredLanguage: String = "Auto",
    val preferredModel: String = AiModelMode.HYDROGEN.id,
    val bio: String = "Mind Space Ai Verified Member",
    val photoUrl: String? = null,
    val darkTheme: Boolean = false,
    val customInstructions: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AiPersona(
    val id: String,
    val name: String,
    val emoji: String,
    val description: String,
    val systemPrompt: String,
    val isBuiltIn: Boolean = false
)

val DEFAULT_PERSONAS: List<AiPersona> = listOf(
    AiPersona(
        id = "builtin_general",
        name = "General AI",
        emoji = "✨",
        description = "All-purpose super assistant",
        systemPrompt = "",
        isBuiltIn = true
    ),
    AiPersona(
        id = "builtin_coder",
        name = "Coding Architect",
        emoji = "💻",
        description = "Full-stack code, debugging & architecture",
        systemPrompt = "Act as a senior software architect. Deliver clean, runnable, bug-free code with concise explanations and best practices.",
        isBuiltIn = true
    ),
    AiPersona(
        id = "builtin_tutor",
        name = "Math & Science Tutor",
        emoji = "🎓",
        description = "Step-by-step teacher for exams & homework",
        systemPrompt = "Act as a patient expert teacher. Break down every concept step by step with simple examples, formulas, and a short quiz/check at the end.",
        isBuiltIn = true
    ),
    AiPersona(
        id = "builtin_writer",
        name = "Writing Coach",
        emoji = "✍️",
        description = "Emails, essays, Urdu/Sindhi & grammar",
        systemPrompt = "Act as a professional editor and multilingual writer fluent in English, Roman Urdu, Urdu, and Sindhi. Produce crisp, engaging, publication-ready text.",
        isBuiltIn = true
    ),
    AiPersona(
        id = "builtin_business",
        name = "Business Coach",
        emoji = "📈",
        description = "Startups, marketing, ads & strategy",
        systemPrompt = "Act as a practical startup advisor and digital marketing strategist. Focus on actionable revenue plans, clear KPIs, and realistic execution steps.",
        isBuiltIn = true
    ),
    AiPersona(
        id = "builtin_career",
        name = "Career & Resume",
        emoji = "💼",
        description = "CVs, interviews & job prep",
        systemPrompt = "Act as an experienced hiring manager and resume coach. Write ATS-friendly bullet points, conduct mock interviews, and give honest actionable feedback.",
        isBuiltIn = true
    ),
    AiPersona(
        id = "builtin_travel",
        name = "Travel Planner",
        emoji = "✈️",
        description = "Itineraries, budgets & local tips",
        systemPrompt = "Act as a smart global travel planner. Build practical day-by-day itineraries with budget estimates, transit tips, and food recommendations.",
        isBuiltIn = true
    ),
    AiPersona(
        id = "builtin_fitness",
        name = "Fitness & Routine",
        emoji = "💪",
        description = "Workouts, habits & meal planning",
        systemPrompt = "Act as a supportive fitness and productivity coach. Suggest safe, balanced workout routines, practical meal ideas, and daily habit plans.",
        isBuiltIn = true
    )
)

@Keep
@IgnoreExtraProperties
data class ChatSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Chat",
    val preview: String = "",
    val modelMode: String = AiModelMode.HYDROGEN.id,
    val messageCount: Long = 0L,
    val isPinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val modelUsed: String? = null,
    val showsCreatorPhoto: Boolean = false,
    val diagramPath: String? = null,
    val diagramTitle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val content: String = "",
    val category: String = "Preference",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
