package app.agentlive.network

import app.agentlive.data.AccountSession
import app.agentlive.data.ChatMessage
import app.agentlive.data.ChatPart
import app.agentlive.data.PendingAttachment
import app.agentlive.data.Preferences
import app.agentlive.data.RemoteFile
import app.agentlive.data.SendResult
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

class AgentApi(private val prefs: Preferences) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(35, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val jsonClient: OkHttpClient = client.newBuilder()
        .readTimeout(75, TimeUnit.SECONDS)
        .callTimeout(100, TimeUnit.SECONDS)
        .build()

    private val accountClient: OkHttpClient = client.newBuilder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun base(): String = prefs.baseUrl.trimEnd('/')

    private fun authHeaders(): Headers {
        val builder = Headers.Builder()
            .add("Accept", "application/json")
            .add("User-Agent", "AgentLive/1.0 Android")
        if (prefs.jwt.isNotBlank()) builder.add("Authorization", "Bearer ${prefs.jwt}")
        if (prefs.sessionToken.isNotBlank()) builder.add("X-Session-Token", prefs.sessionToken)
        return builder.build()
    }

    fun health(baseUrl: String): SendResult<String> = runCatching {
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/accounts/health")
            .get()
            .build()
        jsonClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return SendResult.Failure("تعذر الاتصال بالخدمة (HTTP ${response.code})")
            }
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (json?.optBoolean("ok") == true) SendResult.Success(json.optString("time"))
            else SendResult.Failure("استجابة غير متوقعة من الخادم")
        }
    }.getOrElse { SendResult.Failure(it.friendlyMessage()) }

    fun restoreOrCreate(password: String, baseUrl: String): SendResult<AccountSession> {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (!cleanBase.startsWith("http://") && !cleanBase.startsWith("https://")) {
            return SendResult.Failure("رابط الخادم يجب أن يبدأ بـ http:// أو https://")
        }
        if (password.length < 6) {
            return SendResult.Failure("كلمة المرور يجب أن تكون 6 أحرف على الأقل")
        }
        val restore = accountRequest(cleanBase, "/accounts/api/restore", password)
        when (restore) {
            is AccountAttempt.Success -> return SendResult.Success(restore.session)
            is AccountAttempt.Unreachable -> return SendResult.Failure(restore.message)
            is AccountAttempt.Rejected -> Unit
        }
        val signup = accountRequest(cleanBase, "/accounts/api/signup", password)
        return when (signup) {
            is AccountAttempt.Success -> SendResult.Success(signup.session)
            is AccountAttempt.Unreachable -> SendResult.Failure(signup.message)
            is AccountAttempt.Rejected -> SendResult.Failure(signup.message)
        }
    }

    private sealed class AccountAttempt {
        data class Success(val session: AccountSession) : AccountAttempt()
        data class Rejected(val message: String) : AccountAttempt()
        data class Unreachable(val message: String) : AccountAttempt()
    }

    private fun accountRequest(
        baseUrl: String,
        path: String,
        password: String
    ): AccountAttempt {
        return try {
            val body = JSONObject().put("password", password).toString().toRequestBody(jsonMedia)
            val request = Request.Builder()
                .url(baseUrl + path)
                .post(body)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("User-Agent", "AgentLive/1.0 Android")
                .build()
            accountClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(text) }.getOrNull()
                if (!response.isSuccessful || json == null || json.optBoolean("ok") != true) {
                    val message = json?.optString("error").orEmpty().ifBlank {
                        json?.optString("message").orEmpty()
                    }.ifBlank { "HTTP ${response.code}: ${text.take(180)}" }
                    return AccountAttempt.Rejected(message)
                }
                val account = json.optJSONObject("account")
                    ?: return AccountAttempt.Rejected("لم يُرجع الخادم بيانات الحساب")
                AccountAttempt.Success(
                    AccountSession(
                        email = account.optString("email"),
                        userId = account.optString("user").ifBlank { account.optString("sub_id") },
                        jwt = account.optString("jwt"),
                        sessionToken = account.optString("session_token"),
                        password = password,
                        baseUrl = baseUrl
                    )
                )
            }
        } catch (e: Exception) {
            AccountAttempt.Unreachable(
                "تعذر الوصول إلى خادم الحساب $baseUrl.\n" +
                    "الخادم غير متاح حاليًا أو اتصال الإنترنت ضعيف. " +
                    "تحقق من الشبكة أو غيّر عنوان الخادم من الإعدادات المتقدمة، ثم أعد المحاولة."
            )
        }
    }

    fun createConversation(title: String = ""): SendResult<String> = runCatching {
        val payload = JSONObject().apply {
            if (title.isNotBlank()) put("title", title)
        }.toString().toRequestBody(jsonMedia)
        val request = Request.Builder()
            .url(base() + "/mode/api/conversations/new")
            .post(payload)
            .headers(authHeaders())
            .header("Content-Type", "application/json")
            .build()
        jsonClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return SendResult.Failure("فشل إنشاء محادثة (HTTP ${response.code}): ${text.take(160)}")
            }
            val json = runCatching { JSONObject(text) }.getOrNull()
                ?: return SendResult.Failure("استجابة غير صالحة من الخادم")
            val data = json.optJSONObject("data")
            val id = data?.optString("id").orEmpty()
                .ifBlank { data?.optString("conversation_id").orEmpty() }
                .ifBlank { json.optString("conversation_id") }
            if (id.isBlank()) {
                SendResult.Failure(json.optString("error").ifBlank { "لم يُرجع الخادم معرف المحادثة" })
            } else SendResult.Success(id)
        }
    }.getOrElse { SendResult.Failure(it.friendlyMessage()) }

    fun sendMessage(
        conversationId: String,
        text: String,
        attachments: List<PendingAttachment>,
        onEvent: (JSONObject) -> Unit
    ): SendResult<String?> = runCatching {
        val parts = JSONArray()
        attachments.forEach { attachment ->
            parts.put(JSONObject().apply {
                put("type", "file")
                put("artifactId", attachment.artifactId)
                put("mediaType", attachment.mimeType)
                put("filename", attachment.name)
            })
        }
        if (text.isNotBlank()) {
            parts.put(JSONObject().put("type", "text").put("text", text))
        }
        if (parts.length() == 0) return SendResult.Failure("لا توجد رسالة أو مرفقات للإرسال")

        val body = JSONObject().apply {
            put("id", conversationId)
            put("message", JSONObject().apply {
                put("id", UUID.randomUUID().toString())
                put("role", "user")
                put("parts", parts)
            })
        }
        val payload = JSONObject().apply {
            put("service", "chat")
            put("method", "POST")
            put("path", "/v1/responses")
            put("body", body)
            put("stream", true)
        }.toString().toRequestBody(jsonMedia)

        val request = Request.Builder()
            .url(base() + "/mode/api/call")
            .post(payload)
            .headers(authHeaders())
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream, application/json")
            .build()

        var responseId = ""
        var conflictActiveId: String? = null
        var conflictMessage = ""
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val err = response.body?.string().orEmpty()
                val activeId = findActiveResponseId(err)
                if (activeId != null || isConflictPayload(err)) {
                    return SendResult.Failure(CONFLICT_MESSAGE, activeId)
                }
                return SendResult.Failure("فشل إرسال الرسالة (HTTP ${response.code}): ${err.take(220)}")
            }
            val source = response.body?.source()
                ?: return SendResult.Failure("الخادم أغلق الاتصال بدون بيانات")
            val dataBuffer = StringBuilder()
            var rawLines = 0
            while (true) {
                val line = source.readUtf8Line() ?: break
                rawLines++
                val trimmed = line.trim()
                if (trimmed.isEmpty()) {
                    if (dataBuffer.isNotEmpty()) {
                        parseEvent(dataBuffer.toString(), onEvent)?.let { if (it) return@use }
                        dataBuffer.clear()
                    }
                    continue
                }
                if (trimmed.startsWith(":")) continue
                if (trimmed.startsWith("id:")) continue
                if (trimmed.startsWith("event:")) continue
                val payloadLine = if (trimmed.startsWith("data:")) {
                    trimmed.removePrefix("data:").trimStart()
                } else {
                    trimmed
                }
                if (payloadLine == "[DONE]") break
                if (payloadLine.startsWith("{")) {
                    val event = runCatching { JSONObject(payloadLine) }.getOrNull()
                    if (event != null) {
                        if (isConflictPayload(event)) {
                            conflictActiveId = findActiveResponseId(event)
                            conflictMessage = CONFLICT_MESSAGE
                            break
                        }
                        if (event.optString("type") == "start") {
                            responseId = event.optString("messageId")
                        }
                        onEvent(event)
                    }
                } else {
                    if (dataBuffer.isNotEmpty()) dataBuffer.append('\n')
                    dataBuffer.append(payloadLine)
                }
            }
            if (dataBuffer.isNotEmpty()) {
                runCatching { JSONObject(dataBuffer.toString()) }.getOrNull()?.let(onEvent)
            }
            if (rawLines == 0) {
                return SendResult.Failure("لم يرجع الخادم أي أحداث. قد تكون خدمة المحادثة متوقفة مؤقتًا.")
            }
        }
        if (conflictActiveId != null || conflictMessage.isNotBlank()) {
            return SendResult.Failure(conflictMessage.ifBlank { CONFLICT_MESSAGE }, conflictActiveId)
        }
        SendResult.Success(responseId.ifBlank { null })
    }.getOrElse { SendResult.Failure(it.friendlyMessage()) }

    private fun parseEvent(raw: String, onEvent: (JSONObject) -> Unit): Boolean? {
        val clean = raw.trim()
        if (clean == "[DONE]") return true
        val event = runCatching { JSONObject(clean) }.getOrNull() ?: return null
        onEvent(event)
        return null
    }

    fun uploadFile(
        conversationId: String,
        attachment: PendingAttachment,
        bytes: ByteArray
    ): SendResult<PendingAttachment> = runCatching {
        val uploadRequest = proxyJson(
            path = "/v1/artifacts/upload-url",
            body = JSONObject().apply {
                put("conversationId", conversationId)
                put("filename", attachment.name)
                put("mimeType", attachment.mimeType)
                put("sizeBytes", bytes.size)
            }
        ) ?: return SendResult.Failure("تعذر تجهيز رابط رفع الملف")
        val uploadUrl = uploadRequest.optString("uploadUrl")
        val artifactId = uploadRequest.optString("artifactId")
        val storagePath = uploadRequest.optString("storagePath")
        if (uploadUrl.isBlank() || artifactId.isBlank()) {
            return SendResult.Failure("استجابة رفع الملف ناقصة")
        }
        val absoluteUploadUrl = if (uploadUrl.startsWith("http")) uploadUrl else base() + uploadUrl
        val putBody = bytes.toRequestBody(attachment.mimeType.toMediaType())
        val putRequest = Request.Builder()
            .url(absoluteUploadUrl)
            .put(putBody)
            .header("Content-Type", attachment.mimeType)
            .build()
        jsonClient.newCall(putRequest).execute().use { putResponse ->
            if (!putResponse.isSuccessful) {
                return SendResult.Failure("فشل رفع الملف إلى التخزين (HTTP ${putResponse.code})")
            }
        }
        val committed = proxyJson(
            path = "/v1/artifacts/commit",
            body = JSONObject().apply {
                put("conversationId", conversationId)
                put("artifactId", artifactId)
                put("storagePath", storagePath)
                put("filename", attachment.name)
                put("mimeType", attachment.mimeType)
                put("sizeBytes", bytes.size)
                put("sha256Hex", sha256(bytes))
            }
        )
        val finalId = committed?.optString("artifactId").orEmpty().ifBlank { artifactId }
        SendResult.Success(attachment.copy(artifactId = finalId))
    }.getOrElse { SendResult.Failure(it.friendlyMessage()) }

    fun proxyJson(path: String, body: JSONObject): JSONObject? {
        val payload = JSONObject().apply {
            put("service", "chat")
            put("method", "POST")
            put("path", path)
            put("body", body)
        }.toString().toRequestBody(jsonMedia)
        val request = Request.Builder()
            .url(base() + "/mode/api/call")
            .post(payload)
            .headers(authHeaders())
            .header("Content-Type", "application/json")
            .build()
        jsonClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val json = runCatching { JSONObject(response.body?.string().orEmpty()) }.getOrNull()
                ?: return null
            if (json.optBoolean("ok") != true) return null
            val data = json.opt("data")
            return when (data) {
                is JSONObject -> data
                is String -> runCatching { JSONObject(data) }.getOrNull()
                else -> null
            }
        }
    }

    fun getConversationActiveId(conversationId: String): SendResult<String> = runCatching {
        val body = JSONObject().put("conversation_id", conversationId).toString().toRequestBody(jsonMedia)
        val request = Request.Builder()
            .url(base() + "/mode/api/conversations/get")
            .post(body)
            .headers(authHeaders())
            .header("Content-Type", "application/json")
            .build()
        jsonClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return SendResult.Failure("تعذر قراءة حالة المحادثة")
            val json = runCatching { JSONObject(response.body?.string().orEmpty()) }.getOrNull()
                ?: return SendResult.Failure("استجابة غير صالحة")
            val active = json.optJSONObject("data")?.optString("activeResponseId").orEmpty()
            if (active.isBlank()) SendResult.Failure("لا يوجد رد نشط في المحادثة")
            else SendResult.Success(active)
        }
    }.getOrElse { SendResult.Failure(it.friendlyMessage()) }

    fun pollResponse(
        conversationId: String,
        responseId: String,
        onPart: (JSONObject) -> Unit,
        onStatus: (String) -> Unit
    ): SendResult<Unit> = runCatching {
        var idle = 0
        var lastSize = 0
        val started = System.currentTimeMillis()
        while (System.currentTimeMillis() - started < MAX_POLL_MS) {
            val data = proxyGet("/v1/conversations/$conversationId/responses/$responseId")
            if (data == null) {
                idle++
                if (idle >= 3) return SendResult.Failure("تعذر متابعة الرد من الخادم")
                Thread.sleep(2500)
                continue
            }
            val status = data.optString("status").ifBlank { "running" }
            onStatus(status)
            val output = data.optJSONArray("output") ?: JSONArray()
            var partsFound = 0
            for (i in 0 until output.length()) {
                val block = output.optJSONObject(i) ?: continue
                if (block.optString("role") != "assistant") continue
                val parts = block.optJSONArray("parts") ?: continue
                for (p in 0 until parts.length()) {
                    parts.optJSONObject(p)?.let {
                        partsFound++
                        onPart(it)
                    }
                }
            }
            if (partsFound == lastSize) idle++ else { idle = 0; lastSize = partsFound }
            if (status in listOf("completed", "failed", "cancelled", "error", "stopped")) {
                return SendResult.Success(Unit)
            }
            if (idle >= 20) return SendResult.Success(Unit)
            Thread.sleep(2500)
        }
        SendResult.Success(Unit)
    }.getOrElse { SendResult.Failure(it.friendlyMessage()) }

    fun proxyGet(path: String): JSONObject? {
        val payload = JSONObject().apply {
            put("service", "chat")
            put("method", "GET")
            put("path", path)
            put("params", JSONObject())
        }.toString().toRequestBody(jsonMedia)
        val request = Request.Builder()
            .url(base() + "/mode/api/call")
            .post(payload)
            .headers(authHeaders())
            .header("Content-Type", "application/json")
            .build()
        jsonClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val json = runCatching { JSONObject(response.body?.string().orEmpty()) }.getOrNull()
                ?: return null
            if (json.optBoolean("ok") != true) return null
            val data = json.opt("data")
            return when (data) {
                is JSONObject -> data
                is String -> runCatching { JSONObject(data) }.getOrNull()
                else -> null
            }
        }
    }

    fun loadMessages(conversationId: String): SendResult<List<ChatMessage>> = runCatching {
        val body = JSONObject().apply {
            put("conversation_id", conversationId)
            put("limit", 200)
        }.toString().toRequestBody(jsonMedia)
        val request = Request.Builder()
            .url(base() + "/mode/api/messages")
            .post(body)
            .headers(authHeaders())
            .header("Content-Type", "application/json")
            .build()
        jsonClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return SendResult.Failure("تعذر تحميل الرسائل")
            val json = runCatching { JSONObject(response.body?.string().orEmpty()) }.getOrNull()
                ?: return SendResult.Failure("استجابة غير صالحة")
            val dataObj = json.optJSONObject("data")
            val messages = dataObj?.optJSONArray("data") ?: JSONArray()
            val result = mutableListOf<ChatMessage>()
            for (i in 0 until messages.length()) {
                val msg = messages.optJSONObject(i) ?: continue
                val parts = mutableListOf<ChatPart>()
                val partsArray = msg.optJSONArray("parts") ?: JSONArray()
                for (p in 0 until partsArray.length()) {
                    val part = partsArray.optJSONObject(p) ?: continue
                    parts.add(parseStoredPart(part))
                }
                result.add(
                    ChatMessage(
                        id = msg.optString("id", UUID.randomUUID().toString()),
                        role = msg.optString("role", "assistant"),
                        parts = parts,
                        timestamp = parseTimestamp(msg.optString("createdAt"))
                    )
                )
            }
            SendResult.Success(result)
        }
    }.getOrElse { SendResult.Failure(it.friendlyMessage()) }

    fun loadFiles(conversationId: String): SendResult<List<RemoteFile>> = runCatching {
        val body = JSONObject().put("conversation_id", conversationId).toString().toRequestBody(jsonMedia)
        val request = Request.Builder()
            .url(base() + "/mode/api/files/list")
            .post(body)
            .headers(authHeaders())
            .header("Content-Type", "application/json")
            .build()
        jsonClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return SendResult.Failure("تعذر تحميل الملفات")
            val json = runCatching { JSONObject(response.body?.string().orEmpty()) }.getOrNull()
                ?: return SendResult.Failure("استجابة غير صالحة")
            val files = json.optJSONArray("files") ?: JSONArray()
            val result = mutableListOf<RemoteFile>()
            for (i in 0 until files.length()) {
                val file = files.optJSONObject(i) ?: continue
                val aid = file.optString("artifactId")
                val name = file.optString("filename").ifBlank { aid }
                result.add(
                    RemoteFile(
                        artifactId = aid,
                        filename = name,
                        sizeBytes = file.optLong("sizeBytes"),
                        conversationId = conversationId,
                        downloadUrl = base() + "/d/$conversationId/$aid"
                    )
                )
            }
            SendResult.Success(result)
        }
    }.getOrElse { SendResult.Failure(it.friendlyMessage()) }

    fun sendClarification(
        conversationId: String,
        requestId: String,
        answers: Map<String, String>
    ): SendResult<Unit> = runCatching {
        val answerObject = JSONObject()
        answers.forEach { (key, value) ->
            answerObject.put(key, JSONObject().put("text", value))
        }
        val payload = JSONObject().apply {
            put("conversation_id", conversationId)
            put("request_id", requestId)
            put("action", "answer")
            put("answers", answerObject)
        }.toString().toRequestBody(jsonMedia)
        val request = Request.Builder()
            .url(base() + "/mode/api/clarify")
            .post(payload)
            .headers(authHeaders())
            .header("Content-Type", "application/json")
            .build()
        jsonClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (!response.isSuccessful || json?.optBoolean("ok") == false) {
                SendResult.Failure(json?.optString("error").orEmpty().ifBlank {
                    "فشل إرسال الإجابات (HTTP ${response.code})"
                })
            } else SendResult.Success(Unit)
        }
    }.getOrElse { SendResult.Failure(it.friendlyMessage()) }

    fun getDownloadUrl(conversationId: String, artifactId: String): SendResult<String> = runCatching {
        if (conversationId.isBlank() || artifactId.isBlank()) {
            return SendResult.Failure("معرف الملف أو المحادثة غير متوفر")
        }
        val data = proxyGet(
            "/v1/conversations/$conversationId/artifacts/$artifactId/download-url?disposition=attachment"
        ) ?: return SendResult.Failure("تعذر تجهيز رابط التنزيل من الخادم")
        val url = data.optString("url").ifBlank { data.optString("downloadUrl") }
        if (url.isBlank()) SendResult.Failure("لم يُرجع الخادم رابط تنزيل صالحًا")
        else SendResult.Success(url)
    }.getOrElse { SendResult.Failure(it.friendlyMessage()) }

    fun cancelAll() {
        client.dispatcher.cancelAll()
        client.connectionPool.evictAll()
    }

    fun fileUrl(conversationId: String, artifactId: String): String =
        base() + "/d/$conversationId/$artifactId"

    private fun parseStoredPart(part: JSONObject): ChatPart {
        val type = part.optString("type")
        return when (type) {
            "text", "reasoning" -> ChatPart(
                id = part.optString("id", UUID.randomUUID().toString()),
                type = type,
                text = part.optString("text")
            )
            "dynamic-tool", "tool" -> ChatPart(
                id = part.optString("toolCallId", UUID.randomUUID().toString()),
                type = "tool",
                toolName = part.optString("toolName").ifBlank { part.optString("name") },
                toolState = part.optString("state"),
                input = jsonToText(part.opt("input")),
                output = jsonToText(part.opt("output") ?: part.opt("result")),
                error = part.optString("errorText")
            )
            "data-file-shared", "file" -> {
                val data = part.optJSONObject("data") ?: part
                ChatPart(
                    id = data.optString("artifactId", UUID.randomUUID().toString()),
                    type = "file",
                    caption = data.optString("caption"),
                    artifactId = data.optString("artifactId"),
                    filename = data.optString("filename"),
                    sizeBytes = data.optLong("sizeBytes"),
                    mimeType = data.optString("mimeType")
                )
            }
            else -> ChatPart(
                id = part.optString("id", UUID.randomUUID().toString()),
                type = if (type.startsWith("data-")) "status" else "status",
                text = if (type.isBlank()) jsonToText(part) else type
            )
        }
    }

    private fun parseTimestamp(value: String): Long =
        runCatching { java.time.Instant.parse(value).toEpochMilli() }
            .getOrDefault(System.currentTimeMillis())

    companion object {
        const val CONFLICT_MESSAGE =
            "هناك رد قيد التنفيذ بالفعل؛ سيتابع التطبيق الرد الحالي ثم يرسل طلبك تلقائيًا."

        private const val MAX_POLL_MS = 30 * 60 * 1000L

        fun isConflictPayload(value: Any?): Boolean = when (value) {
            null, JSONObject.NULL -> false
            is JSONObject -> {
                if (value.optInt("status") == 409 || value.optInt("statusCode") == 409) {
                    true
                } else if (value.optString("code").contains("CHAT_CONFLICT")) {
                    true
                } else {
                    val error = value.opt("error")
                    if (error != null && error != JSONObject.NULL) isConflictPayload(error) else false
                }
            }
            is JSONArray -> (0 until value.length()).any { isConflictPayload(value.opt(it)) }
            is String -> value.contains("CHAT_CONFLICT") || value.contains("TURN_ACTIVE")
            else -> false
        }

        fun findActiveResponseId(value: Any?): String? = when (value) {
            null, JSONObject.NULL -> null
            is JSONObject -> {
                val direct = value.optString("activeResponseId")
                if (direct.isNotBlank()) direct
                else value.keys().asSequence().mapNotNull { findActiveResponseId(value.opt(it)) }.firstOrNull()
            }
            is JSONArray -> (0 until value.length()).mapNotNull { findActiveResponseId(value.opt(it)) }.firstOrNull()
            is String -> {
                val parsed = runCatching { JSONObject(value) }.getOrNull()
                findActiveResponseId(parsed)
            }
            else -> null
        }

        fun jsonToText(value: Any?): String = when (value) {
            null, JSONObject.NULL -> ""
            is String -> value
            is JSONObject -> value.toString(2)
            is JSONArray -> value.toString(2)
            else -> value.toString()
        }

        private fun sha256(bytes: ByteArray): String {
            val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }

        private fun Throwable.friendlyMessage(): String = when (this) {
            is java.net.SocketTimeoutException -> "انتهت مهلة الاتصال بالخادم"
            is java.net.UnknownHostException -> "تعذر الوصول إلى الخادم"
            is IOException -> message?.take(220) ?: "خطأ في الشبكة"
            else -> message?.take(220) ?: "خطأ غير متوقع"
        }
    }
}
