package app.agentlive.data

import java.util.UUID

const val DEFAULT_BASE_URL = "http://107.172.78.104"

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "النظام"),
    DARK("dark", "ليلي"),
    LIGHT("light", "نهاري");

    companion object {
        fun from(value: String?): ThemeMode = entries.firstOrNull { it.key == value } ?: DARK
    }
}

data class AccountSession(
    val email: String = "",
    val userId: String = "",
    val jwt: String = "",
    val sessionToken: String = "",
    val password: String = "",
    val baseUrl: String = DEFAULT_BASE_URL
)

data class ChatPart(
    val id: String = UUID.randomUUID().toString(),
    val type: String,
    val text: String = "",
    val toolName: String = "",
    val toolState: String = "",
    val input: String = "",
    val output: String = "",
    val caption: String = "",
    val artifactId: String = "",
    val filename: String = "",
    val sizeBytes: Long = 0L,
    val mimeType: String = "",
    val error: String = ""
) {
    val isFile: Boolean get() = type == "file"
    val isReasoning: Boolean get() = type == "reasoning"
    val isText: Boolean get() = type == "text"
    val isTool: Boolean get() = type == "tool" || type == "error"
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String = "assistant",
    val parts: List<ChatPart> = emptyList(),
    val timestamp: Long = System.currentTimeMillis(),
    val streaming: Boolean = false
) {
    val plainText: String
        get() = parts.filter { it.isText }.joinToString("\n") { it.text }.trim()
}

data class Conversation(
    val id: String,
    val title: String = "محادثة جديدة",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val messages: List<ChatMessage> = emptyList()
) {
    val preview: String
        get() = messages.lastOrNull { it.role == "assistant" }?.plainText?.take(110)
            ?: messages.lastOrNull()?.plainText?.take(110)
            ?: "لا توجد رسائل بعد"
}

data class PendingAttachment(
    val uri: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val artifactId: String = ""
)

data class ClarifyChoice(val label: String)

data class ClarifyQuestion(
    val id: String,
    val prompt: String,
    val inputType: String,
    val choices: List<ClarifyChoice> = emptyList()
)

data class Clarification(
    val requestId: String,
    val questions: List<ClarifyQuestion>
)

data class RemoteFile(
    val artifactId: String,
    val filename: String,
    val sizeBytes: Long,
    val conversationId: String,
    val downloadUrl: String
)

data class ToolEvent(
    val toolCallId: String,
    val toolName: String,
    val input: String,
    val output: String,
    val error: String
)

sealed class SendResult<out T> {
    data class Success<T>(val value: T) : SendResult<T>()
    data class Failure(
        val message: String,
        val activeResponseId: String? = null
    ) : SendResult<Nothing>()
}
