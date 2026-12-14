package app.agentlive.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.widget.Toast
import app.agentlive.AgentViewModel
import app.agentlive.data.ThemeMode
import app.agentlive.ui.components.AgentMark
import app.agentlive.ui.components.GradientDivider
import app.agentlive.ui.components.Pill
import app.agentlive.ui.components.StatusDot
import app.agentlive.ui.theme.AgentAmber
import app.agentlive.ui.theme.AgentCoral
import app.agentlive.ui.theme.AgentMint
import app.agentlive.ui.theme.AgentViolet

@Composable
fun SettingsScreen(
    viewModel: AgentViewModel,
    onBack: () -> Unit,
    onLoggedOut: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var showLogout by rememberSaveable { mutableStateOf(false) }
    var baseUrlEdit by rememberSaveable { mutableStateOf(viewModel.baseUrl) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.04f)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
                }
                Text(
                    text = "الإعدادات",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f)
                )
                AgentMark(size = 38.dp, corner = 12.dp)
            }
            Spacer(Modifier.height(14.dp))

            SettingsCard(title = "الحساب", subtitle = "الجلسة الحالية على هذا الجهاز") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(active = viewModel.session.jwt.isNotBlank(), modifier = Modifier.size(9.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = viewModel.session.email.ifBlank { "غير مسجل" },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Pill("JWT محفوظ", AgentMint)
                    Pill("وضع ${viewModel.themeMode.label}", AgentViolet)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "مفتاح الحساب / كلمة المرور",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(7.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (showPassword) viewModel.session.password else "•".repeat(18),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(viewModel.session.password))
                            Toast.makeText(context, "تم نسخ مفتاح الحساب", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(
                                Icons.Outlined.ContentCopy,
                                contentDescription = "نسخ",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "احتفظ بهذا المفتاح لاستعادة الحساب على جهاز آخر. لا يُرسل إلا لخادم الحساب.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(13.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.refreshSession() },
                        enabled = !viewModel.booting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(5.dp))
                        Text("تجديد الجلسة")
                    }
                    OutlinedButton(
                        onClick = { showLogout = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(5.dp))
                        Text("خروج")
                    }
                }
                if (viewModel.booting) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        Text(viewModel.statusText.ifBlank { "جارٍ التحديث..." }, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            SettingsCard(title = "المظهر", subtitle = "يمكنك التبديل بين الوضعين في أي وقت") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = viewModel.themeMode == mode,
                            onClick = { viewModel.setTheme(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("عرض التفاصيل التقنية", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "يعرض الأحداث غير المعروفة وحالة التحديث أثناء البث.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = viewModel.verbose,
                        onCheckedChange = viewModel::updateVerbose
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SettingsCard(title = "الخادم", subtitle = "بوابة الحساب والمحادثة") {
                OutlinedTextField(
                    value = baseUrlEdit,
                    onValueChange = {
                        baseUrlEdit = it
                        viewModel.updateBaseUrl(it)
                    },
                    label = { Text("Base URL") },
                    leadingIcon = { Icon(Icons.Outlined.Language, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = "تغيير العنوان يتطلب تجديد الجلسة أو تسجيل الدخول من جديد.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(14.dp))
            SettingsCard(title = "البيانات", subtitle = "كل المحادثات محفوظة محليًا على جهازك") {
                Text(
                    text = "${viewModel.conversations.size} محادثة محفوظة · " +
                        "${viewModel.conversations.sumOf { it.messages.size }} رسالة",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { confirmReset = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.DeleteForever, contentDescription = null)
                    Spacer(Modifier.size(7.dp))
                    Text("حذف الحساب والبيانات المحلية")
                }
            }

            Spacer(Modifier.height(14.dp))
            SettingsCard(title = "حول التطبيق", subtitle = "Agent Live 1.0.1") {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Outlined.Description,
                        contentDescription = null,
                        tint = AgentViolet,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = "نسخة Android أصلية من سكربت العميل: بث الإجابات والتفكير، تنفيذ الأدوات، رفع الملفات، الاستفتاءات، واستخراج APK والسورس.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                GradientDivider()
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Kotlin · Jetpack Compose · Material 3 · OkHttp",
                    style = MaterialTheme.typography.labelMedium,
                    color = AgentAmber
                )
            }
            Spacer(Modifier.height(26.dp))
        }
    }

    if (showLogout) {
        AlertDialog(
            onDismissRequest = { showLogout = false },
            title = { Text("تسجيل الخروج؟") },
            text = { Text("ستحتاج إلى كلمة المرور لاستعادة الحساب. المحادثات المحلية ستبقى.") },
            confirmButton = {
                TextButton(onClick = {
                    showLogout = false
                    viewModel.logout()
                    onLoggedOut()
                }) { Text("خروج") }
            },
            dismissButton = {
                TextButton(onClick = { showLogout = false }) { Text("إلغاء") }
            }
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("حذف كل البيانات؟") },
            text = {
                Text("سيُحذف الحساب المحلي وكل المحادثات والإعدادات نهائيًا من هذا الجهاز. لا يمكن التراجع.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    viewModel.resetEverything()
                    onLoggedOut()
                }) { Text("حذف نهائي") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(17.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}
