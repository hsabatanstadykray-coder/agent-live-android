package app.agentlive.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.agentlive.AgentViewModel
import app.agentlive.data.Conversation
import app.agentlive.data.ThemeMode
import app.agentlive.ui.components.AgentMark
import app.agentlive.ui.components.Pill
import app.agentlive.ui.components.StatusDot
import app.agentlive.ui.components.formatRelativeTime
import app.agentlive.ui.theme.AgentAmber
import app.agentlive.ui.theme.AgentMint
import app.agentlive.ui.theme.AgentViolet

@Composable
fun ConversationsScreen(
    viewModel: AgentViewModel,
    onOpenSettings: () -> Unit
) {
    var showImport by rememberSaveable { mutableStateOf(false) }
    var importId by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<Conversation?>(null) }
    val dark = viewModel.themeMode == ThemeMode.DARK

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.045f)
                    )
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 14.dp,
                bottom = 104.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AgentMark(size = 44.dp, corner = 14.dp)
                    Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(
                            text = "Agent Live",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusDot(active = viewModel.session.jwt.isNotBlank())
                            Text(
                                text = viewModel.session.email.ifBlank { "الحساب متصل" },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = {
                        viewModel.setTheme(if (dark) ThemeMode.LIGHT else ThemeMode.DARK)
                    }) {
                        Icon(
                            imageVector = if (dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "الوضع الليلي",
                            tint = if (dark) AgentAmber else AgentViolet
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "الإعدادات")
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        AgentViolet.copy(alpha = 0.18f),
                                        Color.Transparent,
                                        AgentMint.copy(alpha = 0.12f)
                                    )
                                )
                            )
                            .padding(22.dp)
                    ) {
                        Column {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill("وكيل مباشر", AgentMint)
                                Pill("Kotlin + Compose", AgentViolet)
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "ماذا تريد أن نبني اليوم؟",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "اطلب تطبيقًا كاملًا، أرسل ملفًا للمراجعة، أو اطلب السورس وAPK في أي لحظة.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { viewModel.newConversation() },
                                    enabled = !viewModel.busy,
                                    shape = RoundedCornerShape(15.dp)
                                ) {
                                    if (viewModel.busy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(17.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(Modifier.size(8.dp))
                                    } else {
                                        Icon(Icons.Outlined.AddComment, contentDescription = null)
                                        Spacer(Modifier.size(7.dp))
                                    }
                                    Text("محادثة جديدة")
                                }
                                OutlinedButton(
                                    onClick = { showImport = true },
                                    shape = RoundedCornerShape(15.dp)
                                ) {
                                    Icon(Icons.Outlined.DownloadForOffline, contentDescription = null)
                                    Spacer(Modifier.size(6.dp))
                                    Text("استيراد")
                                }
                            }
                            if (viewModel.statusText.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = viewModel.statusText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "آخر المحادثات",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${viewModel.conversations.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (viewModel.conversations.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Outlined.Terminal,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "لا توجد محادثات بعد",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "ابدأ محادثة جديدة أو استورد محادثة قديمة بمعرفها.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(viewModel.conversations, key = { it.id }) { conversation ->
                ConversationCard(
                    conversation = conversation,
                    onClick = { viewModel.openConversation(conversation.id) },
                    onDelete = { pendingDelete = conversation }
                )
            }
        }

        ExtendedFloatingActionButton(
            onClick = { viewModel.newConversation() },
            icon = { Icon(Icons.Outlined.AddComment, contentDescription = null) },
            text = { Text("محادثة جديدة") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .safeDrawingPadding()
                .padding(20.dp)
        )
    }

    if (showImport) {
        AlertDialog(
            onDismissRequest = { showImport = false },
            title = { Text("استيراد محادثة") },
            text = {
                Column {
                    Text(
                        "ألصق معرف المحادثة (conversation_id) لعرض رسائلها وملفاتها هنا.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = importId,
                        onValueChange = { importId = it.trim() },
                        label = { Text("معرف المحادثة") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showImport = false
                        viewModel.importConversation(importId)
                        importId = ""
                    },
                    enabled = importId.isNotBlank() && !viewModel.busy
                ) { Text("استيراد") }
            },
            dismissButton = {
                TextButton(onClick = { showImport = false }) { Text("إلغاء") }
            }
        )
    }

    pendingDelete?.let { conversation ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف المحادثة؟") },
            text = {
                Text("سيُحذف «${conversation.title}» من هذا الجهاز فقط. المحادثة على الخادم لن تتأثر.")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteConversation(conversation.id)
                    pendingDelete = null
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun ConversationCard(
    conversation: Conversation,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(15.dp),
            verticalAlignment = Alignment.Top
        ) {
            AgentMark(size = 42.dp, corner = 13.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatRelativeTime(conversation.updatedAt),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = conversation.preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(7.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Pill("${conversation.messages.size} رسالة", AgentMint)
                    if (conversation.messages.any { message ->
                            message.parts.any { it.isFile }
                        }
                    ) {
                        Pill("ملفات", AgentViolet)
                    }
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "حذف",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
