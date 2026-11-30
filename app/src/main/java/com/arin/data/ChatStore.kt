package com.arin.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** One stored line of a chat. */
@Serializable
data class ChatMessage(
    val id: Long,
    val text: String,
    val fromUser: Boolean,
    val note: String? = null
)

/** One stored chat. */
@Serializable
data class ChatSession(
    val id: Long,
    val title: String,
    val updatedAt: Long,
    val messages: List<ChatMessage> = emptyList()
)

/**
 * Chat history on disk as one small JSON file, newest first, capped at fifty chats.
 * Reading and writing happens off the main thread.
 */
class ChatStore(context: Context) {

    private val file = File(context.applicationContext.filesDir, "chats.json")
    private val json = Json { ignoreUnknownKeys = true }

    private val _sessions = MutableStateFlow<List<ChatSession>>(emptyList())
    val sessions: StateFlow<List<ChatSession>> = _sessions.asStateFlow()

    private val _pending = MutableStateFlow<Long?>(null)

    /** Asks the chat screen to open a stored chat when it next appears. */
    fun requestOpen(id: Long) {
        _pending.value = id
    }

    fun consumePending(): Long? {
        val value = _pending.value
        _pending.value = null
        return value
    }

    suspend fun load() = withContext(Dispatchers.IO) {
        _sessions.value = runCatching {
            if (!file.exists()) {
                emptyList()
            } else {
                json.decodeFromString(ListSerializer(ChatSession.serializer()), file.readText())
            }
        }.getOrDefault(emptyList())
    }

    suspend fun save(session: ChatSession) = withContext(Dispatchers.IO) {
        val next = (_sessions.value.filterNot { it.id == session.id } + session)
            .sortedByDescending { it.updatedAt }
            .take(MAX)
        _sessions.value = next
        write(next)
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        val next = _sessions.value.filterNot { it.id == id }
        _sessions.value = next
        write(next)
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        _sessions.value = emptyList()
        write(emptyList())
    }

    private fun write(list: List<ChatSession>) {
        runCatching {
            file.writeText(json.encodeToString(ListSerializer(ChatSession.serializer()), list))
        }
    }

    private companion object {
        const val MAX = 50
    }
}
