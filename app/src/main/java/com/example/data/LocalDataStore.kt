package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Device-local persistent storage for Mind Space Ai profiles, chat history, messages,
 * and personal AI memory (used without requiring Google Sign-In).
 */
class LocalDataStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "mind_space_ai_store",
        Context.MODE_PRIVATE
    )

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _chats = MutableStateFlow(loadChats())
    val chats: StateFlow<List<ChatSession>> = _chats.asStateFlow()

    private val _memories = MutableStateFlow(loadMemories())
    val memories: StateFlow<List<UserMemory>> = _memories.asStateFlow()

    private fun loadProfile(): UserProfile {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return defaultProfile()
        return try {
            val o = JSONObject(raw)
            UserProfile(
                id = "local",
                userId = "local",
                displayName = o.optString("displayName", "Mind Space Member").ifBlank { "Mind Space Member" },
                email = o.optString("email", ""),
                verifiedBadge = true,
                preferredLanguage = o.optString("preferredLanguage", "Auto"),
                preferredModel = o.optString("preferredModel", AiModelMode.HYDROGEN.id),
                bio = o.optString("bio", "Mind Space Ai Verified Member"),
                photoUrl = null,
                darkTheme = o.optBoolean("darkTheme", false)
            )
        } catch (_: Exception) {
            defaultProfile()
        }
    }

    private fun defaultProfile() = UserProfile(
        id = "local",
        userId = "local",
        displayName = "Mind Space Member",
        email = "",
        verifiedBadge = true,
        preferredLanguage = "Auto",
        preferredModel = AiModelMode.HYDROGEN.id,
        bio = "Mind Space Ai Verified Member",
        photoUrl = null,
        darkTheme = false
    )

    fun saveProfile(
        displayName: String,
        email: String,
        bio: String,
        preferredLanguage: String,
        preferredModel: String,
        darkTheme: Boolean
    ): UserProfile {
        val updated = _profile.value.copy(
            displayName = displayName.trim().ifBlank { "Mind Space Member" }.take(80),
            email = email.trim().take(160),
            bio = bio.trim().take(240),
            verifiedBadge = true,
            preferredLanguage = if (preferredLanguage in SUPPORTED_LANGUAGES) preferredLanguage else "Auto",
            preferredModel = AiModelMode.fromId(preferredModel).id,
            darkTheme = darkTheme
        )
        val json = JSONObject().apply {
            put("displayName", updated.displayName)
            put("email", updated.email)
            put("bio", updated.bio)
            put("preferredLanguage", updated.preferredLanguage)
            put("preferredModel", updated.preferredModel)
            put("darkTheme", updated.darkTheme)
        }
        prefs.edit().putString(KEY_PROFILE, json.toString()).apply()
        _profile.value = updated
        return updated
    }

    private fun loadChats(): List<ChatSession> {
        val raw = prefs.getString(KEY_CHATS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ChatSession(
                            id = o.getString("id"),
                            userId = "local",
                            title = o.optString("title", "New Chat"),
                            preview = o.optString("preview", ""),
                            modelMode = o.optString("modelMode", AiModelMode.HYDROGEN.id),
                            messageCount = o.optLong("messageCount", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistChats(list: List<ChatSession>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("title", c.title)
                put("preview", c.preview)
                put("modelMode", c.modelMode)
                put("messageCount", c.messageCount)
            })
        }
        prefs.edit().putString(KEY_CHATS, arr.toString()).apply()
        _chats.value = list
    }

    fun createChatSession(title: String, modelMode: AiModelMode): String {
        val id = "chat_${UUID.randomUUID().toString().take(8)}"
        val session = ChatSession(
            id = id,
            userId = "local",
            title = title.trim().ifBlank { "New Chat" }.take(120),
            preview = "",
            modelMode = modelMode.id,
            messageCount = 0L
        )
        persistChats(listOf(session) + _chats.value.take(49))
        return id
    }

    fun updateChatMetadata(chatId: String, preview: String, modelMode: AiModelMode, messageCount: Long) {
        val current = _chats.value.toMutableList()
        val idx = current.indexOfFirst { it.id == chatId }
        if (idx >= 0) {
            val updated = current.removeAt(idx).copy(
                preview = preview.trim().take(200),
                modelMode = modelMode.id,
                messageCount = messageCount
            )
            current.add(0, updated)
            persistChats(current)
        }
    }

    fun deleteChatSession(chatId: String) {
        persistChats(_chats.value.filterNot { it.id == chatId })
        prefs.edit().remove("$KEY_MSGS_PREFIX$chatId").apply()
    }

    fun loadMessages(chatId: String): List<ChatMessage> {
        val raw = prefs.getString("$KEY_MSGS_PREFIX$chatId", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ChatMessage(
                            id = o.optString("id", "msg_$i"),
                            userId = "local",
                            role = o.optString("role", "user"),
                            text = o.optString("text", ""),
                            modelUsed = o.optString("modelUsed", "").ifBlank { null },
                            showsCreatorPhoto = o.optBoolean("showsCreatorPhoto", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveMessages(chatId: String, messages: List<ChatMessage>) {
        val arr = JSONArray()
        messages.takeLast(200).forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("role", m.role)
                put("text", m.text.take(16000))
                if (!m.modelUsed.isNullOrBlank()) put("modelUsed", m.modelUsed)
                put("showsCreatorPhoto", m.showsCreatorPhoto)
            })
        }
        prefs.edit().putString("$KEY_MSGS_PREFIX$chatId", arr.toString()).apply()
    }

    private fun loadMemories(): List<UserMemory> {
        val raw = prefs.getString(KEY_MEMORIES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        UserMemory(
                            id = o.getString("id"),
                            userId = "local",
                            content = o.optString("content", ""),
                            category = o.optString("category", "Preference")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistMemories(list: List<UserMemory>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("content", m.content)
                put("category", m.category)
            })
        }
        prefs.edit().putString(KEY_MEMORIES, arr.toString()).apply()
        _memories.value = list
    }

    fun addMemory(content: String, category: String) {
        val safeContent = content.trim().take(300)
        if (safeContent.isEmpty()) return
        val safeCat = if (category in MEMORY_CATEGORIES) category else "Preference"
        val item = UserMemory(
            id = "mem_${UUID.randomUUID().toString().take(8)}",
            userId = "local",
            content = safeContent,
            category = safeCat
        )
        persistMemories(listOf(item) + _memories.value.take(99))
    }

    fun deleteMemory(memoryId: String) {
        persistMemories(_memories.value.filterNot { it.id == memoryId })
    }

    companion object {
        private const val KEY_PROFILE = "profile_json"
        private const val KEY_CHATS = "chats_json"
        private const val KEY_MEMORIES = "memories_json"
        private const val KEY_MSGS_PREFIX = "msgs_"
    }
}
