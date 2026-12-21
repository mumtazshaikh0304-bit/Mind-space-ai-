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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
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
