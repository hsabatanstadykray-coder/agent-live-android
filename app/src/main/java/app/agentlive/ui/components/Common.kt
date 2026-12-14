package app.agentlive.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.agentlive.R
import app.agentlive.ui.theme.AgentMint
import app.agentlive.ui.theme.AgentViolet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

@Composable
fun AgentMark(
    size: Dp = 44.dp,
    corner: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF18223B), Color(0xFF0C1321), Color(0xFF08332B))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_splash),
            contentDescription = "Agent Live",
            modifier = Modifier.size(size * 0.82f)
        )
    }
}

@Composable
fun StatusDot(active: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (active) AgentMint else MaterialTheme.colorScheme.outline)
    )
}

@Composable
fun Pill(
    text: String,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color.copy(alpha = 0.13f),
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(bottom = 8.dp)
    )
}

private sealed interface MarkdownSegment {
    data class TextPart(val text: String) : MarkdownSegment
    data class CodePart(val language: String, val code: String) : MarkdownSegment
}

@Composable
fun MarkdownContent(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    val segments = remember(text) { segmentMarkdown(text) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        segments.forEach { segment ->
            when (segment) {
                is MarkdownSegment.CodePart -> CodeBlock(segment.language, segment.code)
                is MarkdownSegment.TextPart -> {
                    if (segment.text.isNotBlank()) {
                        MarkdownRichText(segment.text.trimEnd(), color)
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownRichText(text: String, color: Color) {
    val uriHandler = LocalUriHandler.current
    val accent = MaterialTheme.colorScheme.primary
    val annotated = remember(text, color, accent) { buildMarkdownAnnotated(text, color, accent) }
    ClickableText(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge.copy(color = color),
        onClick = { offset ->
            annotated.getStringAnnotations("URL", offset, offset)
                .firstOrNull()
                ?.let { annotation -> runCatching { uriHandler.openUri(annotation.item) } }
        }
    )
}

@Composable
private fun CodeBlock(language: String, code: String) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surfaceVariant.copy(alpha = 0.7f),
        shape = RoundedCornerShape(15.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.08f))
                        .padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = language.ifBlank { "code" },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            color = scheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { copyText(context, "الكود", code) }) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "نسخ الكود",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = code,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    ),
                    color = scheme.onSurface,
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(14.dp)
                )
            }
        }
    }
}

private fun segmentMarkdown(text: String): List<MarkdownSegment> {
    val segments = mutableListOf<MarkdownSegment>()
    val buffer = StringBuilder()
    var inCode = false
    var language = ""
    fun flush() {
        if (buffer.isNotEmpty()) {
            segments.add(MarkdownSegment.TextPart(buffer.toString()))
            buffer.clear()
        }
    }
    text.lines().forEach { line ->
        val trimmed = line.trimStart()
        if (trimmed.startsWith("```")) {
            if (!inCode) {
                flush()
                inCode = true
                language = trimmed.removePrefix("```").trim()
            } else {
                segments.add(MarkdownSegment.CodePart(language, buffer.toString().trimEnd()))
                buffer.clear()
                inCode = false
                language = ""
            }
            return@forEach
        }
        if (buffer.isNotEmpty()) buffer.append('\n')
        buffer.append(line)
    }
    if (inCode) segments.add(MarkdownSegment.CodePart(language, buffer.toString().trimEnd()))
    else flush()
    return segments.ifEmpty { listOf(MarkdownSegment.TextPart(text)) }
}

private fun buildMarkdownAnnotated(text: String, color: Color, accent: Color): AnnotatedString =
    buildAnnotatedString {
        val lines = text.lines()
        lines.forEachIndexed { index, rawLine ->
            val line = rawLine.trimEnd()
            val heading = Regex("^(#{1,3})\\s+(.*)$").find(line)
            val bullet = Regex("^\\s*[-*]\\s+(.*)$").find(line)
            val quote = Regex("^\\s*>\\s?(.*)$").find(line)
            when {
                heading != null -> {
                    val level = heading.groupValues[1].length
                    val start = length
                    appendInline(heading.groupValues[2], color, accent)
                    addStyle(
                        SpanStyle(
                            fontWeight = FontWeight.Bold,
                            fontSize = when (level) {
                                1 -> 23.sp
                                2 -> 20.sp
                                else -> 18.sp
                            }
                        ),
                        start,
                        length
                    )
                }
                bullet != null -> {
                    append("• ")
                    appendInline(bullet.groupValues[1], color, accent)
                }
                quote != null -> {
                    val start = length
                    appendInline(quote.groupValues[1], color, accent)
                    addStyle(
                        SpanStyle(color = color.copy(alpha = 0.72f), fontStyle = FontStyle.Italic),
                        start,
                        length
                    )
                }
                else -> appendInline(line, color, accent)
            }
            if (index != lines.lastIndex) append('\n')
        }
    }

private fun AnnotatedString.Builder.appendInline(raw: String, color: Color, accent: Color) {
    var index = 0
    val patterns = listOf(
        Regex("`([^`]+)`"),
        Regex("\\[([^]]+)]\\((https?://[^)\\s]+|mailto:[^)\\s]+)\\)"),
        Regex("\\*\\*([^*]+)\\*\\*"),
        Regex("__([^_]+)__"),
        Regex("(?<!\\*)\\*([^*\\n]+)\\*(?!\\*)"),
        Regex("(?<!_)_([^_\\n]+)_(?!_)"),
        Regex("~~([^~]+)~~")
    )
    while (index < raw.length) {
        var bestStart = -1
        var bestEnd = -1
        var bestMatch: MatchResult? = null
        var bestKind = 0
        patterns.forEachIndexed { kind, regex ->
            val match = regex.find(raw, index) ?: return@forEachIndexed
            if (bestStart == -1 || match.range.first < bestStart) {
                bestStart = match.range.first
                bestEnd = match.range.last + 1
                bestMatch = match
                bestKind = kind
            }
        }
        val match = bestMatch
        if (match == null) {
            append(raw.substring(index))
            break
        }
        if (bestStart > index) append(raw.substring(index, bestStart))
        when (bestKind) {
            0 -> {
                val start = length
                append(match.groupValues[1])
                addStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = color.copy(alpha = 0.08f),
                        color = color
                    ),
                    start,
                    length
                )
            }
            1 -> {
                val start = length
                append(match.groupValues[1])
                addStyle(
                    SpanStyle(color = accent, textDecoration = TextDecoration.Underline),
                    start,
                    length
                )
                addStringAnnotation("URL", match.groupValues[2], start, length)
            }
            2, 3 -> {
                val start = length
                appendInline(match.groupValues[1], color, accent)
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length)
            }
            4, 5 -> {
                val start = length
                appendInline(match.groupValues[1], color, accent)
                addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
            }
            else -> {
                val start = length
                append(match.groupValues[1])
                addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), start, length)
            }
        }
        index = bestEnd
    }
}

fun copyText(context: Context, label: String, text: String) {
    runCatching {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "تم النسخ", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(context, "تعذر النسخ: ${it.message}", Toast.LENGTH_SHORT).show()
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    val digit = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digit.toDouble())
    return String.format(Locale.US, if (digit == 0) "%.0f %s" else "%.1f %s", value, units[digit])
}

fun formatRelativeTime(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    return when {
        diff < 60_000 -> "الآن"
        diff < 3_600_000 -> "${diff / 60_000} د"
        diff < 86_400_000 -> "${diff / 3_600_000} س"
        else -> SimpleDateFormat("d MMM", Locale("ar")).format(Date(timestamp))
    }
}

@Composable
fun GradientDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, AgentViolet.copy(alpha = 0.4f), AgentMint.copy(alpha = 0.4f), Color.Transparent)
                )
            )
    )
}

@Composable
fun Spacer8() {
    Spacer(Modifier.height(8.dp))
}
