package app.agentlive.ui.screens

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.agentlive.AgentViewModel
import app.agentlive.data.ChatMessage
import app.agentlive.data.ChatPart
import app.agentlive.data.Clarification
import app.agentlive.data.Conversation
import app.agentlive.data.RemoteFile
import app.agentlive.data.ThemeMode
import app.agentlive.ui.components.AgentMark
import app.agentlive.ui.components.GradientDivider
import app.agentlive.ui.components.MarkdownContent
import app.agentlive.ui.components.Pill
import app.agentlive.ui.components.copyText
import app.agentlive.ui.components.formatBytes
import app.agentlive.ui.theme.AgentAmber
import app.agentlive.ui.theme.AgentCoral
import app.agentlive.ui.theme.AgentMint
import app.agentlive.ui.theme.AgentViolet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

@Composable
fun ChatScreen(
    viewModel: AgentViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val conversation = viewModel.currentConversation ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var selectedFile by remember { mutableStateOf<ChatPart?>(null) }
    var downloadStatus by remember { mutableStateOf<String?>(null) }
    var showFiles by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable(conversation.id) { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> viewModel.addAttachments(uris) }

    val messageFiles = remember(conversation.messages) {
        conversation.messages
            .flatMap { message -> message.parts.filter { it.isFile && it.artifactId.isNotBlank() } }
            .distinctBy { it.artifactId }
            .map { part ->
                RemoteFile(
                    artifactId = part.artifactId,
                    filename = part.filename.ifBlank { part.artifactId },
                    sizeBytes = part.sizeBytes,
                    conversationId = conversation.id,
                    downloadUrl = ""
                )
            }
    }
    val fileItems = (messageFiles + viewModel.remoteFiles).distinctBy { it.artifactId }

    fun startDownload(artifactId: String, fileName: String) {
        if (downloadingId != null) {
            Toast.makeText(context, "هناك ملف قيد التجهيز، انتظر لحظة", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            downloadingId = artifactId
            Toast.makeText(context, "جارٍ تجهيز رابط التنزيل...", Toast.LENGTH_SHORT).show()
            val result = withTimeoutOrNull(20_000) {
                viewModel.resolveFileUrl(conversation.id, artifactId)
            }
            when (result) {
                is app.agentlive.data.SendResult.Success -> {
                    downloadStatus = fileName
                    val saved = withContext(Dispatchers.IO) {
                        saveDownloadedFile(context, result.value, fileName)
                    }
                    downloadStatus = null
                    saved.fold(
                        onSuccess = {
                            Toast.makeText(context, "تم حفظ $fileName في التنزيلات/AgentLive", Toast.LENGTH_LONG).show()
                        },
                        onFailure = {
                            Toast.makeText(context, "تعذر التنزيل: ${it.message}", Toast.LENGTH_LONG).show()
                        }
                    )
                }
                is app.agentlive.data.SendResult.Failure -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                }
                null -> Toast.makeText(
                    context,
                    "تأخر الخادم في تجهيز الرابط. أعد المحاولة أو استخدم فتح في المتصفح.",
                    Toast.LENGTH_LONG
                ).show()
            }
            downloadingId = null
        }
    }

    fun copyFileLink(artifactId: String) {
        scope.launch {
            Toast.makeText(context, "جارٍ تجهيز الرابط...", Toast.LENGTH_SHORT).show()
            val result = withTimeoutOrNull(20_000) {
                viewModel.resolveFileUrl(conversation.id, artifactId)
            }
            when (result) {
                is app.agentlive.data.SendResult.Success -> {
                    copyText(context, "رابط الملف", result.value)
                }
                is app.agentlive.data.SendResult.Failure -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                }
                null -> Toast.makeText(context, "تأخر تجهيز الرابط، أعد المحاولة.", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun openFileInBrowser(artifactId: String) {
        scope.launch {
            Toast.makeText(context, "جارٍ فتح الرابط...", Toast.LENGTH_SHORT).show()
            val result = withTimeoutOrNull(20_000) {
                viewModel.resolveFileUrl(conversation.id, artifactId)
            }
            when (result) {
                is app.agentlive.data.SendResult.Success -> openInBrowser(context, result.value)
                is app.agentlive.data.SendResult.Failure -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                }
                null -> Toast.makeText(context, "تأخر تجهيز الرابط، أعد المحاولة.", Toast.LENGTH_LONG).show()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.035f)
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ChatTopBar(
                conversation = conversation,
                dark = viewModel.themeMode == ThemeMode.DARK,
                menuOpen = menuOpen,
                onMenuOpen = { menuOpen = true },
                onMenuClose = { menuOpen = false },
                onBack = onBack,
                onToggleTheme = {
                    viewModel.setTheme(
                        if (viewModel.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
                    )
                },
                onCopyId = {
                    copyText(context, "معرف المحادثة", conversation.id)
                },
                onSource = { viewModel.requestSourceAndApk() },
                onFiles = {
                    showFiles = true
                    viewModel.refreshRemoteFiles()
                },
                onSync = { viewModel.importConversation(conversation.id) },
                onSettings = onOpenSettings
            )

            ConversationBody(
                viewModel = viewModel,
                conversation = conversation,
                input = input,
                onInput = { input = it },
                onSuggestion = { input = it },
                onAttach = { picker.launch(arrayOf("*/*")) },
                onFileActions = { part -> selectedFile = part },
                downloadingId = downloadingId,
                onSend = {
                    viewModel.sendMessage(input)
                    input = ""
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    selectedFile?.let { part ->
        FileActionDialog(
            part = part,
            downloading = downloadingId == part.artifactId,
            onDownload = {
                selectedFile = null
                startDownload(part.artifactId, part.filename.ifBlank { part.artifactId })
            },
            onCopyLink = {
                selectedFile = null
                copyFileLink(part.artifactId)
            },
            onOpenBrowser = {
                selectedFile = null
                openFileInBrowser(part.artifactId)
            },
            onDismiss = { selectedFile = null }
        )
    }

    downloadStatus?.let { fileName ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("جارٍ تنزيل الملف") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(12.dp))
                    Text(fileName, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {}
        )
    }

    viewModel.pendingClarification?.let { clarification ->
        ClarificationDialog(
            clarification = clarification,
            sending = viewModel.clarificationSending,
            onSubmit = { answers -> viewModel.answerClarification(answers) },
            onCancel = { viewModel.dismissClarification() }
        )
    }

    if (showFiles) {
        RemoteFilesDialog(
            files = fileItems,
            conversationId = conversation.id,
            baseUrl = viewModel.baseUrl,
            downloadingId = downloadingId,
            onDownload = { file ->
                startDownload(file.artifactId, file.filename)
            },
            onCopyLink = { file -> copyFileLink(file.artifactId) },
            onDismiss = { showFiles = false }
        )
    }
}

@Composable
private fun ChatTopBar(
    conversation: Conversation,
    dark: Boolean,
    menuOpen: Boolean,
    onMenuOpen: () -> Unit,
    onMenuClose: () -> Unit,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onCopyId: () -> Unit,
    onSource: () -> Unit,
    onFiles: () -> Unit,
    onSync: () -> Unit,
    onSettings: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 3.dp
    ) {
        Column(modifier = Modifier.safeDrawingPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
                }
                AgentMark(size = 38.dp, corner = 12.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                ) {
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(AgentMint, CircleShape)
                        )
                        Text(
                            text = conversation.id.takeLast(10),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                IconButton(onClick = onFiles) {
                    Icon(
                        Icons.Outlined.FolderZip,
                        contentDescription = "ملفات المحادثة",
                        tint = AgentMint
                    )
                }
                IconButton(onClick = onToggleTheme) {
                    Icon(
                        if (dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = "الوضع الليلي",
                        tint = if (dark) AgentAmber else AgentViolet
                    )
                }
                Box {
                    IconButton(onClick = onMenuOpen) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "المزيد")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = onMenuClose) {
                        DropdownMenuItem(
                            text = { Text("طلب السورس + APK") },
                            leadingIcon = { Icon(Icons.Outlined.Inventory2, contentDescription = null) },
                            onClick = {
                                onMenuClose()
                                onSource()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("ملفات المحادثة") },
                            leadingIcon = { Icon(Icons.Outlined.FolderZip, contentDescription = null) },
                            onClick = {
                                onMenuClose()
                                onFiles()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("نسخ معرف المحادثة") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = {
                                onMenuClose()
                                onCopyId()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("مزامنة الرسائل") },
                            leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                            onClick = {
                                onMenuClose()
                                onSync()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("الإعدادات") },
                            leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                            onClick = {
                                onMenuClose()
                                onSettings()
                            }
                        )
                    }
                }
            }
            GradientDivider()
        }
    }
}

@Composable
private fun ConversationBody(
    viewModel: AgentViewModel,
    conversation: Conversation,
    input: String,
    onInput: (String) -> Unit,
    onSuggestion: (String) -> Unit,
    onAttach: () -> Unit,
    onSend: () -> Unit,
    onFileActions: (ChatPart) -> Unit,
    downloadingId: String?,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val messages = conversation.messages
    val last = messages.lastOrNull()
    val lastLength = last?.parts?.sumOf { it.text.length } ?: 0
    val showWorking = viewModel.statusText.isNotBlank() || viewModel.sending
    val followLatest by remember {
        derivedStateOf { !listState.canScrollForward }
    }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)

    suspend fun scrollToLatest() {
        if (messages.isEmpty() && !showWorking) return
        val lastIndex = if (messages.isEmpty()) 0
        else messages.lastIndex + if (showWorking) 1 else 0
        runCatching {
            listState.scrollToItem(lastIndex, scrollOffset = 1_000_000)
        }
    }

    LaunchedEffect(messages.size, lastLength, viewModel.statusText, showWorking) {
        if (followLatest) scrollToLatest()
    }
    LaunchedEffect(imeBottom) {
        if (imeBottom > 0) scrollToLatest()
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 14.dp,
                bottom = 14.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && !showWorking) {
                item(key = "__empty__") {
                    EmptyChat(
                        onSuggestion = onSuggestion,
                        conversationId = conversation.id,
                        onCopyId = { onSuggestion("اعرض محادثة $it") }
                    )
                }
            }
            items(messages, key = { it.id }) { message ->
                MessageItem(
                    message = message,
                    conversationId = conversation.id,
                    baseUrl = viewModel.baseUrl,
                    verbose = viewModel.verbose,
                    onFileActions = onFileActions,
                    downloadingId = downloadingId
                )
            }
            if (showWorking) {
                item(key = "__working__") {
                    WorkingIndicator(viewModel.statusText.ifBlank { "الوكيل يعمل..." })
                }
            }
        }

        Composer(
            input = input,
            onInput = onInput,
            attachments = viewModel.pendingAttachments,
            sending = viewModel.sending,
            statusText = viewModel.statusText,
            onAttach = onAttach,
            onRemoveAttachment = viewModel::removeAttachment,
            onSend = onSend,
            onStop = viewModel::cancelSend
        )
    }
}

@Composable
private fun EmptyChat(
    onSuggestion: (String) -> Unit,
    conversationId: String,
    onCopyId: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AgentMark(size = 82.dp, corner = 26.dp)
        Spacer(Modifier.height(18.dp))
        Text(
            text = "ابدأ بطلب واضح",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "سيظهر تفكير الوكيل والأوامر والمخرجات هنا لحظة بلحظة.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 28.dp)
        )
        Spacer(Modifier.height(20.dp))
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                SuggestionRow(
                    icon = Icons.Outlined.Terminal,
                    text = "اعمل لي تطبيق أندرويد كامل وابعت APK والسورس",
                    onClick = { onSuggestion("اعمل لي تطبيق أندرويد كامل الوظائف، مع أيقونة وشاشة بداية ودعم الوضع الليلي، ثم ابعت APK والسورس.") }
                )
                SuggestionRow(
                    icon = Icons.Outlined.InsertDriveFile,
                    text = "راجع ملفًا سأرفقه وأصلح مشاكله",
                    onClick = { onSuggestion("سأرفق ملفًا، راجعه بالكامل وأصلح المشاكل ثم ابعت النسخة المعدلة.") }
                )
                SuggestionRow(
                    icon = Icons.Outlined.Verified,
                    text = "لخّص لي ما تم في هذه المحادثة",
                    onClick = { onSuggestion("لخّص لي كل ما تم في هذه المحادثة، والملفات الناتجة، وخطوات التشغيل.") }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = { onCopyId(conversationId) }) {
            Text("معرف المحادثة: ${conversationId.takeLast(14)}", fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun SuggestionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            shape = RoundedCornerShape(11.dp)
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(8.dp).size(19.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MessageItem(
    message: ChatMessage,
    conversationId: String,
    baseUrl: String,
    verbose: Boolean,
    onFileActions: (ChatPart) -> Unit,
    downloadingId: String?
) {
    if (message.role == "user") {
        UserMessage(message, conversationId, baseUrl)
    } else {
        AssistantMessage(message, conversationId, baseUrl, verbose, onFileActions, downloadingId)
    }
}

@Composable
private fun UserMessage(message: ChatMessage, conversationId: String, baseUrl: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            shape = RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                message.parts.filter { it.isFile }.forEach { part ->
                    FileCard(
                        part = part,
                        conversationId = conversationId,
                        baseUrl = baseUrl,
                        compact = true,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                val text = message.plainText
                if (text.isNotBlank()) {
                    SelectionContainer {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantMessage(
    message: ChatMessage,
    conversationId: String,
    baseUrl: String,
    verbose: Boolean,
    onFileActions: (ChatPart) -> Unit,
    downloadingId: String?
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        AgentMark(size = 34.dp, corner = 11.dp)
        Spacer(Modifier.size(9.dp))
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(6.dp, 22.dp, 22.dp, 22.dp),
            tonalElevation = 1.dp,
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                val reasoningParts = message.parts.filter { it.isReasoning && it.text.isNotBlank() }
                if (reasoningParts.isNotEmpty()) {
                    ReasoningPanel(reasoningParts, expandedByDefault = verbose && reasoningParts.sumOf { it.text.length } < 1600)
                }
                val visibleParts = message.parts.filterNot { it.isReasoning }
                visibleParts.forEachIndexed { index, part ->
                    if (index > 0) Spacer(Modifier.height(10.dp))
                    when {
                        part.isText -> SelectionContainer {
                            MarkdownContent(text = part.text)
                        }
                        part.isTool && part.toolName.isNotBlank() -> ToolCard(part)
                        part.error.isNotBlank() || part.type == "error" -> ErrorCard(
                            part.error.ifBlank { "تعذر إكمال العملية." }
                        )
                        part.isTool -> ToolCard(part)
                        part.isFile -> FileCard(
                            part = part,
                            conversationId = conversationId,
                            baseUrl = baseUrl,
                            onOpenActions = { onFileActions(part) },
                            downloading = downloadingId == part.artifactId
                        )
                        part.type == "status" && verbose -> Text(
                            text = part.text,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (message.parts.isEmpty() && message.streaming) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = "يفكر...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReasoningPanel(parts: List<ChatPart>, expandedByDefault: Boolean) {
    var expanded by remember { mutableStateOf(expandedByDefault) }
    val chars = parts.sumOf { it.text.length }
    Surface(
        color = AgentViolet.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.Description,
                    contentDescription = null,
                    tint = AgentViolet,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "تفكير الوكيل",
                    style = MaterialTheme.typography.labelLarge,
                    color = AgentViolet,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (expanded) "إخفاء" else "$chars حرف",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = parts.joinToString("\n\n") { it.text },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 19.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolCard(part: ChatPart) {
    var expanded by remember(part.id) { mutableStateOf(part.toolState != "completed" || part.output.blankAsNull() == null) }
    val hasError = part.error.isNotBlank()
    Surface(
        color = if (hasError) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(15.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.Terminal,
                    contentDescription = null,
                    tint = if (hasError) MaterialTheme.colorScheme.error else AgentMint,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.size(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = part.toolName.ifBlank { "أداة" },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when (part.toolState) {
                            "completed" -> "اكتملت"
                            "error" -> "خطأ"
                            "running" -> "قيد التنفيذ"
                            else -> part.toolState.ifBlank { "أداة" }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Pill(
                    text = if (hasError) "فشل" else if (part.toolState == "completed") "تم" else "جارٍ",
                    color = if (hasError) MaterialTheme.colorScheme.error else if (part.toolState == "completed") AgentMint else AgentAmber
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                    if (part.input.isNotBlank()) {
                        CodePanel("المدخلات / الأمر", part.input, AgentViolet)
                    }
                    if (part.output.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        CodePanel("المخرجات", part.output, AgentMint)
                    }
                    if (part.error.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = part.error,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CodePanel(title: String, content: String, accent: Color) {
    val context = LocalContext.current
    Surface(
        color = Color.Black.copy(alpha = 0.16f),
        shape = RoundedCornerShape(11.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { copyText(context, title, content) }) {
                    Icon(
                        Icons.Outlined.ContentCopy,
                        contentDescription = "نسخ",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            SelectionContainer {
                Text(
                    text = content.take(12000),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                )
            }
        }
    }
}

@Composable
private fun FileCard(
    part: ChatPart,
    conversationId: String,
    baseUrl: String,
    compact: Boolean = false,
    onOpenActions: (() -> Unit)? = null,
    downloading: Boolean = false,
    modifier: Modifier = Modifier
) {
    val canAct = !compact && part.artifactId.isNotBlank() && onOpenActions != null
    Surface(
        color = AgentMint.copy(alpha = 0.09f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = canAct) { onOpenActions?.invoke() }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (part.caption.isNotBlank()) {
                Text(
                    text = part.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = AgentMint.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(11.dp)
                ) {
                    if (downloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(10.dp).size(18.dp),
                            strokeWidth = 2.dp,
                            color = AgentMint
                        )
                    } else {
                        Icon(
                            imageVector = if (part.filename.endsWith(".apk", true)) Icons.Outlined.Inventory2 else Icons.Outlined.InsertDriveFile,
                            contentDescription = null,
                            tint = AgentMint,
                            modifier = Modifier.padding(9.dp).size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = part.filename.ifBlank { "ملف مرفق" },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (downloading) "جارٍ تجهيز الرابط..." else formatBytes(part.sizeBytes),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (canAct) {
                Spacer(Modifier.height(9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { onOpenActions?.invoke() },
                        enabled = onOpenActions != null,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(5.dp))
                        Text(if (downloading) "جارٍ التجهيز..." else "تحميل")
                    }
                    TextButton(
                        onClick = { onOpenActions?.invoke() },
                        enabled = onOpenActions != null
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("نسخ الرابط")
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorCard(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
        shape = RoundedCornerShape(13.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(11.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun WorkingIndicator(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = RoundedCornerShape(50)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun Composer(
    input: String,
    onInput: (String) -> Unit,
    attachments: List<app.agentlive.data.PendingAttachment>,
    sending: Boolean,
    statusText: String,
    onAttach: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            if (attachments.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    attachments.forEach { attachment ->
                        Surface(
                            color = AgentViolet.copy(alpha = 0.11f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, top = 5.dp, bottom = 5.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.AttachFile,
                                    contentDescription = null,
                                    tint = AgentViolet,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.size(5.dp))
                                Text(
                                    text = attachment.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 160.dp)
                                )
                                IconButton(
                                    onClick = { onRemoveAttachment(attachment.uri) },
                                    modifier = Modifier.size(27.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = "إزالة",
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onAttach,
                    modifier = Modifier
                        .size(46.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                ) {
                    Icon(Icons.Outlined.AttachFile, contentDescription = "إرفاق ملف")
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = onInput,
                    placeholder = { Text("اكتب طلبك للوكيل...") },
                    minLines = 1,
                    maxLines = 6,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    keyboardActions = KeyboardActions(),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = if (sending) onStop else onSend,
                    enabled = sending || input.isNotBlank() || attachments.isNotEmpty(),
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            if (sending) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = if (sending) Icons.Outlined.StopCircle else Icons.Outlined.Send,
                        contentDescription = if (sending) "إيقاف" else "إرسال",
                        tint = if (sending) MaterialTheme.colorScheme.onError
                        else MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            if (statusText.isNotBlank()) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ClarificationDialog(
    clarification: Clarification,
    sending: Boolean,
    onSubmit: (Map<String, String>) -> Unit,
    onCancel: () -> Unit
) {
    val answers = remember(clarification.requestId) { mutableStateMapOf<String, String>() }
    AlertDialog(
        onDismissRequest = {},
        title = {
            Column {
                Text("الوكيل يطلب توضيحًا")
                Text(
                    text = "${clarification.questions.size} سؤال قبل المتابعة",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                clarification.questions.forEachIndexed { index, question ->
                    Column {
                        Text(
                            text = "${index + 1}. ${question.prompt}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(7.dp))
                        if (question.choices.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                question.choices.forEach { choice ->
                                    FilterChip(
                                        selected = answers[question.id] == choice.label,
                                        onClick = { answers[question.id] = choice.label },
                                        label = { Text(choice.label) }
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = answers[question.id].orEmpty(),
                                onValueChange = { answers[question.id] = it },
                                placeholder = { Text("اكتب الإجابة...") },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val finalAnswers = clarification.questions.associate { question ->
                        val answer = answers[question.id]?.takeIf { it.isNotBlank() }
                            ?: question.choices.firstOrNull()?.label
                            ?: "نعم"
                        question.id to answer
                    }
                    onSubmit(finalAnswers)
                },
                enabled = !sending
            ) {
                if (sending) {
                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(6.dp))
                }
                Text("إرسال الإجابات")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, enabled = !sending) { Text("إلغاء") }
        }
    )
}

@Composable
private fun FileActionDialog(
    part: ChatPart,
    downloading: Boolean,
    onDownload: () -> Unit,
    onCopyLink: () -> Unit,
    onOpenBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("خيارات الملف") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (part.filename.endsWith(".apk", true)) Icons.Outlined.Inventory2 else Icons.Outlined.InsertDriveFile,
                        contentDescription = null,
                        tint = AgentMint,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.size(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = part.filename.ifBlank { "ملف مرفق" },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = formatBytes(part.sizeBytes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "اختر تنزيل الملف مباشرة أو نسخ رابطه أو فتحه في المتصفح.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onCopyLink, enabled = !downloading) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("نسخ الرابط")
                    }
                    TextButton(onClick = onOpenBrowser, enabled = !downloading) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("فتح في المتصفح")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDownload, enabled = !downloading) {
                if (downloading) {
                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(6.dp))
                }
                Text(if (downloading) "جارٍ التجهيز..." else "تحميل الآن")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
private fun RemoteFilesDialog(
    files: List<RemoteFile>,
    conversationId: String,
    baseUrl: String,
    downloadingId: String?,
    onDownload: (RemoteFile) -> Unit,
    onCopyLink: (RemoteFile) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ملفات المحادثة") },
        text = {
            if (files.isEmpty()) {
                Text("لا توجد ملفات معروفة بعد. قد تحتاج إلى تحديث المحادثة أو انتظار انتهاء البناء.")
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    files.forEach { file ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onDownload(file) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (file.filename.endsWith(".apk", true)) Icons.Outlined.Inventory2
                                    else Icons.Outlined.InsertDriveFile,
                                    contentDescription = null,
                                    tint = if (file.filename.endsWith(".apk", true)) AgentMint else AgentViolet
                                )
                                Spacer(Modifier.size(9.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.filename, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        formatBytes(file.sizeBytes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (downloadingId == file.artifactId) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.padding(10.dp).size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    IconButton(onClick = { onCopyLink(file) }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "نسخ الرابط")
                                    }
                                    IconButton(onClick = { onDownload(file) }) {
                                        Icon(Icons.Outlined.Download, contentDescription = "تحميل")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

private val downloadClient = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(90, TimeUnit.SECONDS)
    .callTimeout(150, TimeUnit.SECONDS)
    .build()

private fun saveDownloadedFile(context: Context, url: String, fileName: String): Result<Uri> = runCatching {
    val safeName = fileName.replace(Regex("[^\\p{L}\\p{N}._-]"), "_").ifBlank { "agent-file" }
    val extension = safeName.substringAfterLast('.', "").lowercase()
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        ?: "application/octet-stream"
    val request = Request.Builder().url(url).get().build()
    downloadClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
        val body = response.body ?: throw IllegalStateException("استجابة فارغة من الخادم")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/AgentLive")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("تعذر إنشاء ملف التنزيل")
            try {
                resolver.openOutputStream(uri)?.use { output -> body.byteStream().copyTo(output) }
                    ?: throw IllegalStateException("تعذر فتح ملف التنزيل")
                val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(uri, ready, null, null)
                uri
            } catch (error: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw error
            }
        } else {
            val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: context.filesDir
            val targetDir = File(baseDir, "AgentLive").apply { mkdirs() }
            var target = File(targetDir, safeName)
            var index = 1
            while (target.exists()) {
                val stem = safeName.substringBeforeLast('.', safeName)
                val suffix = safeName.substringAfterLast('.', "")
                target = File(targetDir, stem + "-" + index + if (suffix.isBlank()) "" else ".$suffix")
                index++
            }
            target.outputStream().use { output -> body.byteStream().copyTo(output) }
            Uri.fromFile(target)
        }
    }
}

private fun openInBrowser(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        Toast.makeText(context, "تعذر فتح الرابط: ${it.message}", Toast.LENGTH_LONG).show()
    }
}

private fun String.blankAsNull(): String? = takeIf { it.isNotBlank() }
