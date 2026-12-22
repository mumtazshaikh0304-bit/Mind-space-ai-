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

    val appContext: Context = context.applicationContext

    private val prefs = appContext.getSharedPreferences(
        "mind_space_ai_store",
        Context.MODE_PRIVATE
    )

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _chats = MutableStateFlow(loadChats())
    val chats: StateFlow<List<ChatSession>> = _chats.asStateFlow()

    private val _memories = MutableStateFlow(loadMemories())
    val memories: StateFlow<List<UserMemory>> = _memories.asStateFlow()

    private val _customPersonas = MutableStateFlow(loadCustomPersonas())
    val customPersonas: StateFlow<List<AiPersona>> = _customPersonas.asStateFlow()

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
                darkTheme = o.optBoolean("darkTheme", false),
                customInstructions = o.optString("customInstructions", "")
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
        darkTheme = false,
        customInstructions = ""
    )

    fun saveProfile(
        displayName: String,
        email: String,
        bio: String,
        preferredLanguage: String,
        preferredModel: String,
        darkTheme: Boolean,
        customInstructions: String = _profile.value.customInstructions
    ): UserProfile {
        val updated = _profile.value.copy(
            displayName = displayName.trim().ifBlank { "Mind Space Member" }.take(80),
            email = email.trim().take(160),
            bio = bio.trim().take(240),
            verifiedBadge = true,
            preferredLanguage = if (preferredLanguage in SUPPORTED_LANGUAGES) preferredLanguage else "Auto",
            preferredModel = AiModelMode.fromId(preferredModel).id,
            darkTheme = darkTheme,
            customInstructions = customInstructions.trim().take(1000)
        )
        val json = JSONObject().apply {
            put("displayName", updated.displayName)
            put("email", updated.email)
            put("bio", updated.bio)
            put("preferredLanguage", updated.preferredLanguage)
            put("preferredModel", updated.preferredModel)
            put("darkTheme", updated.darkTheme)
            put("customInstructions", updated.customInstructions)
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
                            messageCount = o.optLong("messageCount", 0L),
                            isPinned = o.optBoolean("isPinned", false)
                        )
                    )
                }
            }.sortedByDescending { it.isPinned }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistChats(list: List<ChatSession>) {
        val sorted = list.sortedByDescending { it.isPinned }
        val arr = JSONArray()
        sorted.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("title", c.title)
                put("preview", c.preview)
                put("modelMode", c.modelMode)
                put("messageCount", c.messageCount)
                put("isPinned", c.isPinned)
            })
        }
        prefs.edit().putString(KEY_CHATS, arr.toString()).apply()
        _chats.value = sorted
    }

    fun createChatSession(title: String, modelMode: AiModelMode): String {
        val id = "chat_${UUID.randomUUID().toString().take(8)}"
        val session = ChatSession(
            id = id,
            userId = "local",
            title = title.trim().ifBlank { "New Chat" }.take(120),
            preview = "",
            modelMode = modelMode.id,
            messageCount = 0L,
            isPinned = false
        )
        persistChats(listOf(session) + _chats.value.take(79))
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

    fun renameChatSession(chatId: String, newTitle: String) {
        val safe = newTitle.trim().take(120)
        if (safe.isEmpty()) return
        persistChats(_chats.value.map { if (it.id == chatId) it.copy(title = safe) else it })
    }

    fun togglePinChatSession(chatId: String) {
        persistChats(_chats.value.map { if (it.id == chatId) it.copy(isPinned = !it.isPinned) else it })
    }

    fun deleteChatSession(chatId: String) {
        persistChats(_chats.value.filterNot { it.id == chatId })
        prefs.edit().remove("$KEY_MSGS_PREFIX$chatId").apply()
    }

    fun clearAllChats() {
        val edit = prefs.edit()
        _chats.value.forEach { edit.remove("$KEY_MSGS_PREFIX${it.id}") }
        edit.remove(KEY_CHATS).apply()
        _chats.value = emptyList()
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
                            showsCreatorPhoto = o.optBoolean("showsCreatorPhoto", false),
                            diagramPath = o.optString("diagramPath", "").ifBlank { null },
                            diagramTitle = o.optString("diagramTitle", "").ifBlank { null }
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
                if (!m.diagramPath.isNullOrBlank()) put("diagramPath", m.diagramPath)
                if (!m.diagramTitle.isNullOrBlank()) put("diagramTitle", m.diagramTitle)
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

    private fun loadCustomPersonas(): List<AiPersona> {
        val raw = prefs.getString(KEY_CUSTOM_PERSONAS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        AiPersona(
                            id = o.optString("id", "cp_$i"),
                            name = o.optString("name", "Assistant"),
                            emoji = o.optString("emoji", "🤖"),
                            description = o.optString("description", "Custom AI assistant"),
                            systemPrompt = o.optString("systemPrompt", ""),
                            isBuiltIn = false
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistCustomPersonas(list: List<AiPersona>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("emoji", p.emoji)
                put("description", p.description)
                put("systemPrompt", p.systemPrompt)
            })
        }
        prefs.edit().putString(KEY_CUSTOM_PERSONAS, arr.toString()).apply()
        _customPersonas.value = list
    }

    fun addCustomPersona(name: String, emoji: String, description: String, systemPrompt: String) {
        val safeName = name.trim().take(40)
        val safePrompt = systemPrompt.trim().take(1200)
        if (safeName.isEmpty() || safePrompt.isEmpty()) return
        val persona = AiPersona(
            id = "cp_${UUID.randomUUID().toString().take(8)}",
            name = safeName,
            emoji = emoji.trim().ifBlank { "🤖" }.take(4),
            description = description.trim().ifBlank { "Custom AI assistant" }.take(80),
            systemPrompt = safePrompt,
            isBuiltIn = false
        )
        persistCustomPersonas(listOf(persona) + _customPersonas.value.take(29))
    }

    fun deleteCustomPersona(id: String) {
        persistCustomPersonas(_customPersonas.value.filterNot { it.id == id })
    }

    fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("app", APP_BRAND_NAME)
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())

        val p = _profile.value
        root.put("profile", JSONObject().apply {
            put("displayName", p.displayName)
            put("email", p.email)
            put("bio", p.bio)
            put("preferredLanguage", p.preferredLanguage)
            put("preferredModel", p.preferredModel)
            put("darkTheme", p.darkTheme)
            put("customInstructions", p.customInstructions)
        })

        val chatsArr = JSONArray()
        _chats.value.forEach { c ->
            val msgArr = JSONArray()
            loadMessages(c.id).forEach { m ->
                msgArr.put(JSONObject().apply {
                    put("id", m.id)
                    put("role", m.role)
                    put("text", m.text)
                    if (!m.modelUsed.isNullOrBlank()) put("modelUsed", m.modelUsed)
                    put("showsCreatorPhoto", m.showsCreatorPhoto)
                    if (!m.diagramPath.isNullOrBlank()) put("diagramPath", m.diagramPath)
                    if (!m.diagramTitle.isNullOrBlank()) put("diagramTitle", m.diagramTitle)
                })
            }
            chatsArr.put(JSONObject().apply {
                put("id", c.id)
                put("title", c.title)
                put("preview", c.preview)
                put("modelMode", c.modelMode)
                put("messageCount", c.messageCount)
                put("isPinned", c.isPinned)
                put("messages", msgArr)
            })
        }
        root.put("chats", chatsArr)

        val memArr = JSONArray()
        _memories.value.forEach { m ->
            memArr.put(JSONObject().apply {
                put("id", m.id)
                put("content", m.content)
                put("category", m.category)
            })
        }
        root.put("memories", memArr)

        val personasArr = JSONArray()
        _customPersonas.value.forEach { cp ->
            personasArr.put(JSONObject().apply {
                put("id", cp.id)
                put("name", cp.name)
                put("emoji", cp.emoji)
                put("description", cp.description)
                put("systemPrompt", cp.systemPrompt)
            })
        }
        root.put("customPersonas", personasArr)
        return root.toString(2)
    }

    fun importBackupJson(raw: String): Result<String> {
        return try {
            val root = JSONObject(raw)
            val pObj = root.optJSONObject("profile")
            if (pObj != null) {
                saveProfile(
                    displayName = pObj.optString("displayName", _profile.value.displayName),
                    email = pObj.optString("email", ""),
                    bio = pObj.optString("bio", "Mind Space Ai Verified Member"),
                    preferredLanguage = pObj.optString("preferredLanguage", "Auto"),
                    preferredModel = pObj.optString("preferredModel", AiModelMode.HYDROGEN.id),
                    darkTheme = pObj.optBoolean("darkTheme", false),
                    customInstructions = pObj.optString("customInstructions", "")
                )
            }

            var restoredChats = 0
            val chatsArr = root.optJSONArray("chats")
            if (chatsArr != null) {
                val newChats = mutableListOf<ChatSession>()
                for (i in 0 until chatsArr.length()) {
                    val o = chatsArr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "chat_${UUID.randomUUID().toString().take(8)}")
                    newChats.add(
                        ChatSession(
                            id = id,
                            userId = "local",
                            title = o.optString("title", "Restored Chat"),
                            preview = o.optString("preview", ""),
                            modelMode = o.optString("modelMode", AiModelMode.HYDROGEN.id),
                            messageCount = o.optLong("messageCount", 0L),
                            isPinned = o.optBoolean("isPinned", false)
                        )
                    )
                    val msgArr = o.optJSONArray("messages")
                    if (msgArr != null) {
                        val msgs = buildList {
                            for (j in 0 until msgArr.length()) {
                                val mo = msgArr.optJSONObject(j) ?: continue
                                add(
                                    ChatMessage(
                                        id = mo.optString("id", "m_$j"),
                                        userId = "local",
                                        role = mo.optString("role", "user"),
                                        text = mo.optString("text", ""),
                                        modelUsed = mo.optString("modelUsed", "").ifBlank { null },
                                        showsCreatorPhoto = mo.optBoolean("showsCreatorPhoto", false),
                                        diagramPath = mo.optString("diagramPath", "").ifBlank { null },
                                        diagramTitle = mo.optString("diagramTitle", "").ifBlank { null }
                                    )
                                )
                            }
                        }
                        saveMessages(id, msgs)
                    }
                    restoredChats++
                }
                persistChats(newChats.take(50))
            }

            var restoredMemories = 0
            val memArr = root.optJSONArray("memories")
            if (memArr != null) {
                val newMems = buildList {
                    for (i in 0 until memArr.length()) {
                        val o = memArr.optJSONObject(i) ?: continue
                        val content = o.optString("content", "").trim()
                        if (content.isNotEmpty()) {
                            add(
                                UserMemory(
                                    id = o.optString("id", "mem_${UUID.randomUUID().toString().take(8)}"),
                                    userId = "local",
                                    content = content.take(300),
                                    category = o.optString("category", "Preference")
                                )
                            )
                            restoredMemories++
                        }
                    }
                }
                persistMemories(newMems.take(100))
            }

            val personasArr = root.optJSONArray("customPersonas")
            if (personasArr != null) {
                val newPersonas = buildList {
                    for (i in 0 until personasArr.length()) {
                        val o = personasArr.optJSONObject(i) ?: continue
                        val pName = o.optString("name", "").trim()
                        val pPrompt = o.optString("systemPrompt", "").trim()
                        if (pName.isNotEmpty() && pPrompt.isNotEmpty()) {
                            add(
                                AiPersona(
                                    id = o.optString("id", "cp_${UUID.randomUUID().toString().take(8)}"),
                                    name = pName.take(40),
                                    emoji = o.optString("emoji", "🤖").ifBlank { "🤖" }.take(4),
                                    description = o.optString("description", "Custom AI assistant").take(80),
                                    systemPrompt = pPrompt.take(1200),
                                    isBuiltIn = false
                                )
                            )
                        }
                    }
                }
                persistCustomPersonas(newPersonas.take(30))
            }
            Result.success("Restored $restoredChats chat(s) & $restoredMemories memor(y/ies)!")
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid backup file: ${e.localizedMessage}"))
        }
    }

    companion object {
        private const val KEY_PROFILE = "profile_json"
        private const val KEY_CHATS = "chats_json"
        private const val KEY_MEMORIES = "memories_json"
        private const val KEY_CUSTOM_PERSONAS = "custom_personas_json"
        private const val KEY_MSGS_PREFIX = "msgs_"
    }
}
