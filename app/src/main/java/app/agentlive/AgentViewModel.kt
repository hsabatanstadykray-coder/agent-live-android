package app.agentlive

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.agentlive.data.AccountSession
import app.agentlive.data.ChatMessage
import app.agentlive.data.ChatPart
import app.agentlive.data.ChatStore
import app.agentlive.data.Clarification
import app.agentlive.data.ClarifyChoice
import app.agentlive.data.ClarifyQuestion
import app.agentlive.data.Conversation
import app.agentlive.data.PendingAttachment
import app.agentlive.data.Preferences
import app.agentlive.data.RemoteFile
import app.agentlive.data.SendResult
import app.agentlive.data.ThemeMode
import app.agentlive.network.AgentApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.UUID

class AgentViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = Preferences(application)
    private val store = ChatStore(application)
    private val api = AgentApi(prefs)
    private val resolver = application.contentResolver

    var session by mutableStateOf(prefs.session())
        private set
    var conversations by mutableStateOf(store.load())
        private set
    var currentConversation by mutableStateOf<Conversation?>(null)
        private set
    var pendingAttachments by mutableStateOf<List<PendingAttachment>>(emptyList())
        private set
    var pendingClarification by mutableStateOf<Clarification?>(null)
        private set
    var remoteFiles by mutableStateOf<List<RemoteFile>>(emptyList())
        private set

    var themeMode by mutableStateOf(prefs.themeMode)
        private set
    var verbose by mutableStateOf(prefs.verbose)
        private set
    var baseUrl by mutableStateOf(prefs.baseUrl)
        private set

    var booting by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var sending by mutableStateOf(false)
        private set
    var clarificationSending by mutableStateOf(false)
        private set
    var statusText by mutableStateOf("")
        private set
    var errorText by mutableStateOf<String?>(null)
        private set
    var loginError by mutableStateOf<String?>(null)
        private set
    var noticeText by mutableStateOf<String?>(null)
        private set

    private var liveAssistantId: String? = null
    private var conflictActiveId: String? = null

    init {
        if (prefs.jwt.isNotBlank() && prefs.password.isNotBlank()) {
            refreshSession(silent = true)
        }
    }

    fun clearError() { errorText = null }
    fun clearLoginError() { loginError = null }
    fun clearNotice() { noticeText = null }

    fun setTheme(mode: ThemeMode) {
        themeMode = mode
        prefs.themeMode = mode
    }

    fun updateVerbose(value: Boolean) {
        verbose = value
        prefs.verbose = value
    }

    fun updateBaseUrl(value: String) {
        baseUrl = value.trim().trimEnd('/')
        prefs.baseUrl = baseUrl
    }

    fun quickStart() {
        val generated = generatePassword()
        login(generated, quick = true)
    }

    fun login(password: String, quick: Boolean = false) {
        if (booting) return
        val cleanPassword = password.trim()
        if (cleanPassword.length < 6) {
            loginError = "كلمة المرور يجب أن تكون 6 أحرف على الأقل"
            errorText = loginError
            return
        }
        booting = true
        errorText = null
        loginError = null
        statusText = if (quick) "جارٍ إنشاء حساب تلقائي..." else "جارٍ استعادة الحساب..."
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                api.restoreOrCreate(cleanPassword, baseUrl)
            }
            when (result) {
                is SendResult.Success -> {
                    val value = result.value
                    session = value
                    prefs.saveSession(value)
                    loginError = null
                    statusText = ""
                    noticeText = "تم تجهيز الحساب بنجاح"
                }
                is SendResult.Failure -> {
                    loginError = result.message
                    errorText = result.message
                }
            }
            booting = false
        }
    }

    fun refreshSession(silent: Boolean = false) {
        if (booting) return
        val password = prefs.password
        if (password.isBlank()) return
        if (!silent) {
            booting = true
            errorText = null
        }
        statusText = "جارٍ تجديد الجلسة..."
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { api.restoreOrCreate(password, prefs.baseUrl) }
            when (result) {
                is SendResult.Success -> {
                    session = result.value
                    prefs.saveSession(result.value)
                    if (!silent) noticeText = "تم تجديد الجلسة"
                }
                is SendResult.Failure -> {
                    if (!silent) errorText = result.message
                }
            }
            statusText = ""
            if (!silent) booting = false
        }
    }

    fun logout() {
        prefs.clearSession()
        session = AccountSession(baseUrl = prefs.baseUrl)
        currentConversation = null
        pendingAttachments = emptyList()
        pendingClarification = null
        liveAssistantId = null
        loginError = null
    }

    fun resetEverything() {
        api.cancelAll()
        prefs.clearAll()
        store.clear()
        conversations = emptyList()
        currentConversation = null
        pendingAttachments = emptyList()
        pendingClarification = null
        session = AccountSession(baseUrl = app.agentlive.data.DEFAULT_BASE_URL)
        baseUrl = app.agentlive.data.DEFAULT_BASE_URL
        themeMode = ThemeMode.SYSTEM
        verbose = true
    }

    fun newConversation() {
        if (busy) return
        busy = true
        errorText = null
        statusText = "جارٍ إنشاء محادثة..."
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { api.createConversation() }
            when (result) {
                is SendResult.Success -> {
                    val conversation = Conversation(id = result.value)
                    val updated = (listOf(conversation) + conversations).distinctBy { it.id }
                    conversations = updated
                    currentConversation = conversation
                    liveAssistantId = null
                    remoteFiles = emptyList()
                    statusText = ""
                    persist()
                }
                is SendResult.Failure -> errorText = result.message
            }
            busy = false
        }
    }

    fun openConversation(id: String) {
        val found = conversations.firstOrNull { it.id == id }
        if (found != null) {
            currentConversation = found
            liveAssistantId = null
            pendingAttachments = emptyList()
            pendingClarification = null
            remoteFiles = emptyList()
            refreshRemoteFiles(id)
            resumeActiveInBackground(id)
        }
    }

    private fun resumeActiveInBackground(id: String) {
        if (sending) return
        viewModelScope.launch {
            if (currentConversation?.id != id) return@launch
            sending = true
            val resumed = resumeActiveResponseIfAny(id)
            if (resumed) {
                noticeText = "تم استئناف متابعة الرد الذي كان قيد التنفيذ."
                statusText = ""
            }
            sending = false
            persist()
            refreshRemoteFiles(id)
        }
    }

    fun closeConversation() {
        persist()
        currentConversation = null
        liveAssistantId = null
        pendingAttachments = emptyList()
        pendingClarification = null
        remoteFiles = emptyList()
    }

    fun deleteConversation(id: String) {
        conversations = conversations.filterNot { it.id == id }
        if (currentConversation?.id == id) currentConversation = null
        persist()
    }

    fun importConversation(id: String) {
        val cleanId = id.trim()
        if (cleanId.isBlank()) {
            errorText = "أدخل معرف محادثة صحيح"
            return
        }
        busy = true
        errorText = null
        statusText = "جارٍ استيراد المحادثة..."
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { api.loadMessages(cleanId) }
            when (result) {
                is SendResult.Success -> {
                    val existing = conversations.firstOrNull { it.id == cleanId }
                    val conversation = (existing ?: Conversation(id = cleanId)).copy(
                        messages = result.value,
                        updatedAt = System.currentTimeMillis(),
                        title = existing?.title ?: "محادثة مستوردة"
                    )
                    upsertConversation(conversation)
                    currentConversation = conversation
                    remoteFiles = emptyList()
                    refreshRemoteFiles(cleanId)
                    statusText = ""
                    noticeText = "تم استيراد ${result.value.size} رسالة"
                }
                is SendResult.Failure -> errorText = result.message
            }
            busy = false
        }
    }

    fun refreshRemoteFiles(id: String? = currentConversation?.id) {
        val conversationId = id ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { api.loadFiles(conversationId) }
            if (result is SendResult.Success && currentConversation?.id == conversationId) {
                remoteFiles = result.value
            }
        }
    }

    fun addAttachments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        val mime = resolver.getType(uri) ?: "application/octet-stream"
                        var name = "ملف-${System.currentTimeMillis()}"
                        var size = 0L
                        resolver.query(uri, null, null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                                if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                            }
                        }
                        PendingAttachment(uri.toString(), name, mime, size)
                    }.getOrNull()
                }
            }
            pendingAttachments = pendingAttachments + added
        }
    }

    fun removeAttachment(uri: String) {
        pendingAttachments = pendingAttachments.filterNot { it.uri == uri }
    }

    fun sendMessage(text: String) {
        if (sending || busy) return
        val messageText = text.trim()
        if (messageText.isBlank() && pendingAttachments.isEmpty()) return
        val attachmentsSnapshot = pendingAttachments
        sending = true
        conflictActiveId = null
        errorText = null
        noticeText = null
        statusText = "جارٍ تجهيز الرسالة..."
        viewModelScope.launch {
            var conversation = currentConversation
            if (conversation == null) {
                val created = withContext(Dispatchers.IO) { api.createConversation() }
                if (created is SendResult.Failure) {
                    errorText = created.message
                    sending = false
                    statusText = ""
                    return@launch
                }
                conversation = Conversation(id = (created as SendResult.Success).value)
                upsertConversation(conversation)
                currentConversation = conversation
            }
            val conversationId = conversation.id

            val uploaded = mutableListOf<PendingAttachment>()
            for ((index, attachment) in attachmentsSnapshot.withIndex()) {
                if (attachment.artifactId.isNotBlank()) {
                    uploaded.add(attachment)
                    continue
                }
                statusText = "جارٍ رفع ${attachment.name} (${index + 1}/${attachmentsSnapshot.size})..."
                val bytesResult = readBytes(attachment.uri)
                if (bytesResult == null) {
                    errorText = "تعذر قراءة الملف: ${attachment.name}"
                    sending = false
                    statusText = ""
                    return@launch
                }
                val uploadResult = withContext(Dispatchers.IO) {
                    api.uploadFile(conversationId, attachment, bytesResult)
                }
                if (uploadResult is SendResult.Failure) {
                    errorText = "فشل رفع ${attachment.name}: ${uploadResult.message}"
                    sending = false
                    statusText = ""
                    return@launch
                }
                uploaded.add((uploadResult as SendResult.Success).value)
            }

            statusText = "فحص حالة المحادثة..."
            if (resumeActiveResponseIfAny(conversationId)) {
                noticeText = "كان هناك رد قيد التنفيذ؛ تمت متابعته ثم سيبدأ طلبك الجديد."
                conversation = currentConversation ?: conversation
            }

            val userParts = mutableListOf<ChatPart>()
            uploaded.forEach { attachment ->
                userParts.add(
                    ChatPart(
                        id = "file-${attachment.artifactId}",
                        type = "file",
                        artifactId = attachment.artifactId,
                        filename = attachment.name,
                        mimeType = attachment.mimeType,
                        sizeBytes = attachment.sizeBytes
                    )
                )
            }
            if (messageText.isNotBlank()) {
                userParts.add(ChatPart(type = "text", text = messageText))
            }
            val userMessage = ChatMessage(role = "user", parts = userParts)
            val assistantMessage = ChatMessage(role = "assistant", parts = emptyList(), streaming = true)
            liveAssistantId = assistantMessage.id
            conversation = conversation.copy(
                messages = conversation.messages + userMessage + assistantMessage,
                updatedAt = System.currentTimeMillis()
            )
            currentConversation = conversation
            upsertConversation(conversation)
            pendingAttachments = emptyList()
            persist()

            val events = Channel<JSONObject>(Channel.UNLIMITED)
            val collector = launch(Dispatchers.Main) {
                for (event in events) handleEvent(event)
            }

            statusText = "الوكيل يعمل..."
            val result = withContext(Dispatchers.IO) {
                api.sendMessage(conversationId, messageText, uploaded) { events.trySend(it) }
            }
            events.close()
            collector.join()

            when (result) {
                is SendResult.Failure -> {
                    val activeId = result.activeResponseId
                    if (activeId != null) {
                        statusText = "هناك رد قيد التنفيذ — تتم متابعته الآن..."
                        noticeText = "سيتم إرسال رسالتك تلقائيًا بعد اكتمال الرد الحالي."
                        pollUntilDone(conversationId, activeId)
                        markAssistantStopped()
                        retryQueuedTurn(conversationId, messageText, uploaded)
                    } else {
                        appendError(result.message)
                        errorText = result.message
                        markAssistantStopped()
                        statusText = ""
                        sending = false
                        persist()
                    }
                }
                is SendResult.Success -> {
                    val detectedConflict = conflictActiveId
                    conflictActiveId = null
                    val responseId = result.value
                    if (detectedConflict != null) {
                        statusText = "هناك رد قيد التنفيذ — تتم متابعته الآن..."
                        noticeText = "سيتم إرسال رسالتك تلقائيًا بعد اكتمال الرد الحالي."
                        pollUntilDone(conversationId, detectedConflict)
                        markAssistantStopped()
                        retryQueuedTurn(conversationId, messageText, uploaded)
                    } else if (responseId.isNullOrBlank()) {
                        markAssistantStopped()
                        statusText = ""
                        sending = false
                        persist()
                    } else if (pendingClarification != null) {
                        statusText = "بانتظار إجابتك على الأسئلة"
                        sending = false
                        persist()
                    } else {
                        statusText = "متابعة الرد..."
                        pollUntilDone(conversationId, responseId)
                        markAssistantStopped()
                        statusText = ""
                        sending = false
                        persist()
                    }
                }
            }
            refreshRemoteFiles(conversationId)
        }
    }

    private suspend fun resumeActiveResponseIfAny(conversationId: String): Boolean {
        val active = withContext(Dispatchers.IO) { api.getConversationActiveId(conversationId) }
        if (active !is SendResult.Success) return false
        val activeId = active.value
        if (activeId.isBlank()) return false
        val conversation = currentConversation ?: return false
        val assistant = ChatMessage(role = "assistant", parts = emptyList(), streaming = true)
        liveAssistantId = assistant.id
        updateConversation(
            conversation.copy(
                messages = conversation.messages + assistant,
                updatedAt = System.currentTimeMillis()
            )
        )
        statusText = "هناك رد قيد التنفيذ — تتم متابعته قبل إرسال طلبك..."
        pollUntilDone(conversationId, activeId)
        markAssistantStopped()
        return true
    }

    private suspend fun retryQueuedTurn(
        conversationId: String,
        messageText: String,
        attachments: List<PendingAttachment>
    ) {
        val conversation = currentConversation ?: return
        val assistant = ChatMessage(role = "assistant", parts = emptyList(), streaming = true)
        liveAssistantId = assistant.id
        updateConversation(
            conversation.copy(
                messages = conversation.messages + assistant,
                updatedAt = System.currentTimeMillis()
            )
        )
        persist()
        statusText = "إرسال طلبك بعد اكتمال الرد السابق..."
        val events = Channel<JSONObject>(Channel.UNLIMITED)
        val collector = viewModelScope.launch(Dispatchers.Main) {
            for (event in events) handleEvent(event)
        }
        val retry = withContext(Dispatchers.IO) {
            api.sendMessage(conversationId, messageText, attachments) { events.trySend(it) }
        }
        events.close()
        collector.join()
        when (retry) {
            is SendResult.Failure -> {
                appendError(retry.message)
                errorText = retry.message
                markAssistantStopped()
                statusText = ""
                sending = false
                persist()
            }
            is SendResult.Success -> {
                val responseId = retry.value
                if (responseId.isNullOrBlank()) {
                    markAssistantStopped()
                } else if (pendingClarification != null) {
                    statusText = "بانتظار إجابتك على الأسئلة"
                } else {
                    pollUntilDone(conversationId, responseId)
                    markAssistantStopped()
                }
                statusText = ""
                sending = false
                persist()
            }
        }
    }

    private suspend fun pollUntilDone(conversationId: String, responseId: String) = coroutineScope {
        val events = Channel<JSONObject>(Channel.UNLIMITED)
        val collector = launch(Dispatchers.Main) {
            for (event in events) {
                if (event.optString("type") == "__poll_status") {
                    val value = event.optString("value")
                    if (value.isNotBlank()) statusText = "الحالة: $value"
                } else {
                    handlePollPart(event)
                }
            }
        }
        val result = withContext(Dispatchers.IO) {
            api.pollResponse(
                conversationId = conversationId,
                responseId = responseId,
                onPart = { events.trySend(it) },
                onStatus = { status ->
                    events.trySend(JSONObject().put("type", "__poll_status").put("value", status))
                }
            )
        }
        events.close()
        collector.join()
        if (result is SendResult.Failure) {
            appendError(result.message)
        }
    }

    fun answerClarification(answers: Map<String, String>) {
        val pending = pendingClarification ?: return
        val conversation = currentConversation ?: return
        if (clarificationSending) return
        clarificationSending = true
        pendingClarification = null
        sending = true
        statusText = "جارٍ إرسال الإجابات..."
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                api.sendClarification(conversation.id, pending.requestId, answers)
            }
            if (result is SendResult.Failure) {
                errorText = result.message
                pendingClarification = pending
                clarificationSending = false
                sending = false
                statusText = ""
                return@launch
            }
            val active = withContext(Dispatchers.IO) {
                api.getConversationActiveId(conversation.id)
            }
            if (active is SendResult.Success) {
                ensureLiveAssistant()
                statusText = "متابعة تنفيذ الوكيل..."
                pollUntilDone(conversation.id, active.value)
            }
            markAssistantStopped()
            clarificationSending = false
            sending = false
            statusText = ""
            persist()
            refreshRemoteFiles(conversation.id)
        }
    }

    fun dismissClarification() {
        pendingClarification = null
    }

    suspend fun resolveFileUrl(conversationId: String, artifactId: String): SendResult<String> =
        withContext(Dispatchers.IO) { api.getDownloadUrl(conversationId, artifactId) }

    fun requestSourceAndApk() {
        sendMessage(
            "ابعتلي السورس كامل في ملف source.zip مع ملف APK النهائي، " +
                "واذكر رابط التحميل المباشر لكل ملف."
        )
    }

    fun cancelSend() {
        api.cancelAll()
        markAssistantStopped()
        sending = false
        clarificationSending = false
        statusText = "تم إيقاف الطلب"
        persist()
    }

    private fun handleEvent(event: JSONObject) {
        val type = event.optString("type")
        if (event.has("error") && type.isBlank()) {
            val activeId = AgentApi.findActiveResponseId(event)
            if (activeId != null || AgentApi.isConflictPayload(event)) {
                conflictActiveId = activeId
                statusText = "هناك رد قيد التنفيذ — سيتم استئنافه تلقائيًا..."
                return
            }
            appendError(AgentApi.jsonToText(event.opt("error")))
            return
        }
        when (type) {
            "start" -> {
                ensureLiveAssistant()
                statusText = "الوكيل يعمل..."
            }
            "text-start" -> ensureTextPart()
            "text-delta" -> {
                val delta = event.optString("delta")
                if (delta.isNotEmpty()) appendToPart("text", delta)
            }
            "text-end" -> Unit
            "reasoning-start" -> ensureReasoningPart()
            "reasoning-delta" -> {
                val delta = event.optString("delta")
                if (delta.isNotEmpty()) appendToPart("reasoning", delta)
            }
            "reasoning-end" -> Unit
            "tool-input-start" -> {
                val id = event.optString("toolCallId", UUID.randomUUID().toString())
                upsertTool(
                    id = id,
                    name = event.optString("toolName"),
                    input = null,
                    output = null,
                    error = null,
                    state = "running"
                )
            }
            "tool-input-delta" -> {
                val id = event.optString("toolCallId")
                val delta = event.optString("inputTextDelta")
                if (id.isNotBlank() && delta.isNotBlank()) appendToolInput(id, delta)
            }
            "tool-input-available" -> {
                val id = event.optString("toolCallId", UUID.randomUUID().toString())
                upsertTool(
                    id = id,
                    name = event.optString("toolName"),
                    input = AgentApi.jsonToText(event.opt("input")),
                    output = null,
                    error = null,
                    state = "running"
                )
            }
            "tool-output-available" -> {
                val id = event.optString("toolCallId")
                val output = formatToolOutput(event.opt("output"))
                upsertTool(
                    id = id,
                    name = event.optString("toolName"),
                    input = null,
                    output = output,
                    error = null,
                    state = "completed"
                )
            }
            "tool-output-error", "tool-input-error", "tool-error" -> {
                val id = event.optString("toolCallId")
                val error = event.optString("error").ifBlank {
                    event.optString("errorText").ifBlank {
                        AgentApi.jsonToText(event.opt("output") ?: event.opt("error"))
                    }
                }
                upsertTool(
                    id = id,
                    name = event.optString("toolName"),
                    input = null,
                    output = null,
                    error = error,
                    state = "error"
                )
            }
            "data-file-shared" -> {
                val data = event.optJSONObject("data") ?: JSONObject()
                addFilePart(data)
            }
            "data-session-title" -> {
                val data = event.optJSONObject("data") ?: JSONObject()
                val title = data.optString("title")
                if (title.isNotBlank()) updateTitle(title)
            }
            "data-clarify-request" -> {
                val data = event.optJSONObject("data") ?: JSONObject()
                parseClarification(data)
            }
            "finish" -> {
                markAssistantStopped()
            }
            else -> {
                if (verbose && type.isNotBlank() && !type.startsWith("start") &&
                    type != "finish-step" && type != "ping"
                ) {
                    statusText = type
                }
            }
        }
    }

    private fun handlePollPart(part: JSONObject) {
        val type = part.optString("type")
        when (type) {
            "text" -> {
                val text = part.optString("text")
                if (text.isNotBlank()) setFullPart("text", text)
            }
            "reasoning" -> {
                val text = part.optString("text").ifBlank { part.optString("reasoning") }
                if (text.isNotBlank()) setFullPart("reasoning", text)
            }
            "dynamic-tool" -> {
                val id = part.optString("toolCallId").ifBlank {
                    part.optString("id").ifBlank { UUID.randomUUID().toString() }
                }
                upsertTool(
                    id = id,
                    name = part.optString("toolName").ifBlank { part.optString("name") },
                    input = AgentApi.jsonToText(part.opt("input") ?: part.opt("args")),
                    output = formatToolOutput(part.opt("output") ?: part.opt("result")),
                    error = part.optString("errorText").ifBlank { null },
                    state = part.optString("state")
                )
            }
            "data-file-shared", "file" -> {
                val data = part.optJSONObject("data") ?: part
                addFilePart(data)
            }
            "data-session-title" -> {
                val data = part.optJSONObject("data") ?: JSONObject()
                val title = data.optString("title")
                if (title.isNotBlank()) updateTitle(title)
            }
            else -> Unit
        }
    }

    private fun parseClarification(data: JSONObject) {
        val requestId = data.optString("requestId")
        val questionsArray = data.optJSONArray("questions") ?: return
        if (requestId.isBlank()) return
        val questions = mutableListOf<ClarifyQuestion>()
        for (i in 0 until questionsArray.length()) {
            val question = questionsArray.optJSONObject(i) ?: continue
            val choicesArray = question.optJSONArray("choices") ?: JSONArray()
            val choices = mutableListOf<ClarifyChoice>()
            for (c in 0 until choicesArray.length()) {
                val item = choicesArray.opt(c)
                val label = when (item) {
                    is String -> item
                    is JSONObject -> item.optString("label").ifBlank { item.optString("text") }
                    else -> item?.toString().orEmpty()
                }
                if (label.isNotBlank()) choices.add(ClarifyChoice(label))
            }
            questions.add(
                ClarifyQuestion(
                    id = question.optString("id").ifBlank { question.optString("questionId") },
                    prompt = question.optString("prompt").ifBlank {
                        question.optString("question").ifBlank { question.optString("text") }
                    },
                    inputType = question.optString("inputType").ifBlank { "choice" },
                    choices = choices
                )
            )
        }
        if (questions.isNotEmpty()) {
            pendingClarification = Clarification(requestId, questions)
            statusText = "الوكيل يطلب توضيحًا قبل المتابعة"
        }
    }

    private fun ensureLiveAssistant() {
        val conversation = currentConversation ?: return
        val id = liveAssistantId
        if (id != null && conversation.messages.any { it.id == id }) return
        val assistant = ChatMessage(role = "assistant", parts = emptyList(), streaming = true)
        liveAssistantId = assistant.id
        updateConversation(conversation.copy(messages = conversation.messages + assistant))
    }

    private fun ensureTextPart() {
        mutateAssistant { message ->
            if (message.parts.any { it.type == "text" }) message
            else message.copy(parts = message.parts + ChatPart(type = "text"))
        }
    }

    private fun ensureReasoningPart() {
        mutateAssistant { message ->
            if (message.parts.any { it.type == "reasoning" }) message
            else message.copy(parts = message.parts + ChatPart(type = "reasoning"))
        }
    }

    private fun appendToPart(type: String, delta: String) {
        mutateAssistant { message ->
            val index = message.parts.indexOfLast { it.type == type }
            if (index < 0) {
                message.copy(parts = message.parts + ChatPart(type = type, text = delta))
            } else {
                val parts = message.parts.toMutableList()
                parts[index] = parts[index].copy(text = parts[index].text + delta)
                message.copy(parts = parts)
            }
        }
    }

    private fun setFullPart(type: String, fullText: String) {
        mutateAssistant { message ->
            val index = message.parts.indexOfLast { it.type == type }
            if (index < 0) {
                message.copy(parts = message.parts + ChatPart(type = type, text = fullText))
            } else {
                val parts = message.parts.toMutableList()
                val current = parts[index]
                val merged = when {
                    fullText == current.text -> current.text
                    fullText.contains(current.text) -> fullText
                    current.text.contains(fullText) -> current.text
                    else -> fullText
                }
                parts[index] = current.copy(text = merged)
                message.copy(parts = parts)
            }
        }
    }

    private fun appendToolInput(toolId: String, delta: String) {
        mutateAssistant { message ->
            val index = message.parts.indexOfFirst { it.id == toolId && it.isTool }
            if (index < 0) {
                message.copy(
                    parts = message.parts + ChatPart(
                        id = toolId,
                        type = "tool",
                        input = delta,
                        toolState = "running"
                    )
                )
            } else {
                val parts = message.parts.toMutableList()
                parts[index] = parts[index].copy(input = parts[index].input + delta)
                message.copy(parts = parts)
            }
        }
    }

    private fun upsertTool(
        id: String,
        name: String,
        input: String?,
        output: String?,
        error: String?,
        state: String
    ) {
        mutateAssistant { message ->
            val parts = message.parts.toMutableList()
            val index = if (id.isNotBlank()) parts.indexOfFirst { it.id == id && it.isTool }
            else parts.indexOfLast { it.isTool && (name.isBlank() || it.toolName == name) }
            if (index < 0) {
                parts.add(
                    ChatPart(
                        id = id.ifBlank { UUID.randomUUID().toString() },
                        type = if (error != null) "error" else "tool",
                        toolName = name,
                        input = input.orEmpty(),
                        output = output.orEmpty(),
                        error = error.orEmpty(),
                        toolState = state
                    )
                )
            } else {
                val old = parts[index]
                parts[index] = old.copy(
                    type = if (error != null && error.isNotBlank()) "error" else "tool",
                    toolName = name.ifBlank { old.toolName },
                    input = input ?: old.input,
                    output = output ?: old.output,
                    error = error ?: old.error,
                    toolState = state.ifBlank { old.toolState }
                )
            }
            message.copy(parts = parts)
        }
    }

    private fun addFilePart(data: JSONObject) {
        val artifactId = data.optString("artifactId")
        if (artifactId.isBlank()) return
        mutateAssistant { message ->
            if (message.parts.any { it.isFile && it.artifactId == artifactId }) message
            else message.copy(
                parts = message.parts + ChatPart(
                    id = "file-$artifactId",
                    type = "file",
                    caption = data.optString("caption"),
                    artifactId = artifactId,
                    filename = data.optString("filename").ifBlank { artifactId },
                    sizeBytes = data.optLong("sizeBytes"),
                    mimeType = data.optString("mimeType")
                )
            )
        }
    }

    private fun updateTitle(title: String) {
        val conversation = currentConversation ?: return
        val updated = conversation.copy(title = title, updatedAt = System.currentTimeMillis())
        currentConversation = updated
        upsertConversation(updated)
        persist()
    }

    private fun appendError(message: String) {
        if (message.isBlank()) return
        mutateAssistant { conversation ->
            conversation.copy(parts = conversation.parts + ChatPart(type = "error", error = message))
        }
    }

    private fun markAssistantStopped() {
        val id = liveAssistantId ?: return
        mutateAssistant { it.copy(streaming = false) }
        liveAssistantId = null
    }

    private fun mutateAssistant(block: (ChatMessage) -> ChatMessage) {
        val conversation = currentConversation ?: return
        val id = liveAssistantId ?: return
        val index = conversation.messages.indexOfLast { it.id == id }
        if (index < 0) return
        val parts = conversation.messages.toMutableList()
        parts[index] = block(parts[index])
        updateConversation(conversation.copy(messages = parts, updatedAt = System.currentTimeMillis()))
    }

    private fun updateConversation(conversation: Conversation) {
        currentConversation = conversation
        upsertConversation(conversation)
    }

    private fun upsertConversation(conversation: Conversation) {
        val list = conversations.toMutableList()
        val index = list.indexOfFirst { it.id == conversation.id }
        if (index >= 0) list[index] = conversation else list.add(0, conversation)
        conversations = list.sortedByDescending { it.updatedAt }
    }

    private fun persist() {
        val current = currentConversation
        if (current != null) upsertConversation(current)
        store.save(conversations)
    }

    private fun readBytes(uriString: String): ByteArray? = runCatching {
        resolver.openInputStream(Uri.parse(uriString))?.use { it.readBytes() }
    }.getOrNull()

    private fun formatToolOutput(value: Any?): String {
        if (value !is JSONObject) return AgentApi.jsonToText(value)
        val sections = mutableListOf<String>()
        val stdout = value.optString("stdout")
        val stderr = value.optString("stderr")
        val exitCode = if (value.has("exit_code")) value.optInt("exit_code") else null
        val content = value.opt("content")
        if (stdout.isNotBlank()) sections.add(stdout)
        if (stderr.isNotBlank()) sections.add("stderr:\n$stderr")
        if (exitCode != null) sections.add("exit_code = $exitCode")
        if (content != null && content != JSONObject.NULL) {
            val text = AgentApi.jsonToText(content)
            if (text.isNotBlank()) sections.add(text)
        }
        val rest = JSONObject()
        value.keys().forEach { key ->
            if (key !in setOf("stdout", "stderr", "exit_code", "content", "sandbox", "reason")) {
                rest.put(key, value.opt(key))
            }
        }
        if (rest.length() > 0) sections.add(rest.toString(2))
        return sections.joinToString("\n\n").ifBlank { value.toString(2) }
    }

    private fun generatePassword(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        val random = SecureRandom()
        return "AL-" + (1..24).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
    }

    override fun onCleared() {
        api.cancelAll()
        super.onCleared()
    }
}
