package app.agentlive.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class ChatStore(context: Context) {
    private val prefs = context.getSharedPreferences("agent_live_history", Context.MODE_PRIVATE)

    fun load(): List<Conversation> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    add(decodeConversation(item))
                }
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    fun save(conversations: List<Conversation>) {
        val trimmed = conversations
            .sortedByDescending { it.updatedAt }
            .take(MAX_CONVERSATIONS)
            .map { conversation ->
                conversation.copy(messages = conversation.messages.takeLast(MAX_MESSAGES))
            }
        val array = JSONArray()
        trimmed.forEach { array.put(encodeConversation(it)) }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private fun encodeConversation(conversation: Conversation): JSONObject = JSONObject().apply {
        put("id", conversation.id)
        put("title", conversation.title)
        put("createdAt", conversation.createdAt)
        put("updatedAt", conversation.updatedAt)
        val messages = JSONArray()
        conversation.messages.forEach { messages.put(encodeMessage(it)) }
        put("messages", messages)
    }

    private fun decodeConversation(obj: JSONObject): Conversation {
        val messagesArray = obj.optJSONArray("messages") ?: JSONArray()
        val messages = buildList {
            for (i in 0 until messagesArray.length()) {
                messagesArray.optJSONObject(i)?.let { add(decodeMessage(it)) }
            }
        }
        return Conversation(
            id = obj.optString("id"),
            title = obj.optString("title", "محادثة جديدة"),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            messages = messages
        )
    }

    private fun encodeMessage(message: ChatMessage): JSONObject = JSONObject().apply {
        put("id", message.id)
        put("role", message.role)
        put("timestamp", message.timestamp)
        put("streaming", false)
        val parts = JSONArray()
        message.parts.forEach { part ->
            parts.put(JSONObject().apply {
                put("id", part.id)
                put("type", part.type)
                put("text", part.text)
                put("toolName", part.toolName)
                put("toolState", part.toolState)
                put("input", part.input)
                put("output", part.output)
                put("caption", part.caption)
                put("artifactId", part.artifactId)
                put("filename", part.filename)
                put("sizeBytes", part.sizeBytes)
                put("mimeType", part.mimeType)
                put("error", part.error)
            })
        }
        put("parts", parts)
    }

    private fun decodeMessage(obj: JSONObject): ChatMessage {
        val partsArray = obj.optJSONArray("parts") ?: JSONArray()
        val parts = buildList {
            for (i in 0 until partsArray.length()) {
                val part = partsArray.optJSONObject(i) ?: continue
                add(
                    ChatPart(
                        id = part.optString("id"),
                        type = part.optString("type", "text"),
                        text = part.optString("text"),
                        toolName = part.optString("toolName"),
                        toolState = part.optString("toolState"),
                        input = part.optString("input"),
                        output = part.optString("output"),
                        caption = part.optString("caption"),
                        artifactId = part.optString("artifactId"),
                        filename = part.optString("filename"),
                        sizeBytes = part.optLong("sizeBytes", 0L),
                        mimeType = part.optString("mimeType"),
                        error = part.optString("error")
                    )
                )
            }
        }
        return ChatMessage(
            id = obj.optString("id"),
            role = obj.optString("role", "assistant"),
            parts = parts,
            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
            streaming = false
        )
    }

    companion object {
        private const val KEY = "conversations_json"
        private const val MAX_CONVERSATIONS = 40
        private const val MAX_MESSAGES = 160
    }
}
