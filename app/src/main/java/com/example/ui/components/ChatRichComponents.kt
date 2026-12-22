package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.FileShareUtils
import com.example.ui.theme.CodeFontFamily
import com.example.ui.theme.MindSpaceTokens
import kotlinx.coroutines.launch

private sealed interface MdBlock {
    data class TextBlock(val lines: List<String>) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
}

private fun splitMarkdownBlocks(raw: String): List<MdBlock> {
    val result = mutableListOf<MdBlock>()
    val regex = Regex("```([a-zA-Z0-9_+-]*)\\s*\\n?([\\s\\S]*?)```")
    var cursor = 0
    for (match in regex.findAll(raw)) {
        if (match.range.first > cursor) {
            val prose = raw.substring(cursor, match.range.first).trim('\n')
            if (prose.isNotBlank()) result.add(MdBlock.TextBlock(prose.lines()))
        }
        val lang = match.groupValues[1].trim().ifBlank { "code" }
        val code = match.groupValues[2].trimEnd()
        result.add(MdBlock.CodeBlock(lang, code))
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor).trim('\n')
        if (tail.isNotBlank()) result.add(MdBlock.TextBlock(tail.lines()))
    }
    if (result.isEmpty() && raw.isNotBlank()) {
        result.add(MdBlock.TextBlock(raw.lines()))
    }
    return result
}

private fun formatInlineMarkdown(line: String, codeBg: Color, codeFg: Color): AnnotatedString =
    buildAnnotatedString {
        var i = 0
        while (i < line.length) {
            when {
                line.startsWith("**", i) -> {
                    val end = line.indexOf("**", i + 2)
                    if (end > i + 2) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(line.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        append("**")
                        i += 2
                    }
                }
                line[i] == '`' -> {
                    val end = line.indexOf('`', i + 1)
                    if (end > i + 1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = CodeFontFamily,
                                background = codeBg,
                                color = codeFg
                            )
                        ) {
                            append(" ${line.substring(i + 1, end)} ")
                        }
                        i = end + 1
                    } else {
                        append('`')
                        i++
                    }
                }
                line[i] == '*' && (i + 1 < line.length && line[i + 1] != ' ') -> {
                    val end = line.indexOf('*', i + 1)
                    if (end > i + 1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(line.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append('*')
                        i++
                    }
                }
                else -> {
                    append(line[i])
                    i++
                }
            }
        }
    }

/**
 * Clean ChatGPT-style Markdown renderer supporting bold, italic, inline code,
 * headings, bullet/numbered lists, and copyable dark code cards.
 */
@Composable
fun RichMarkdownText(
    text: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val blocks = remember(text) { splitMarkdownBlocks(text) }
    val inlineCodeBg = MaterialTheme.colorScheme.surfaceVariant
    val inlineCodeFg = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.CodeBlock -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF14181C),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF1E242B))
                                    .padding(start = 12.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = block.language.lowercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF9FB0C3),
                                    fontFamily = CodeFontFamily
                                )
                                IconButton(
                                    onClick = {
                                        FileShareUtils.copyToClipboard(context, "${block.language} code", block.code)
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy code",
                                        tint = Color(0xFFD5E1EE),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = CodeFontFamily,
                                    color = Color(0xFFE6EDF3)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            )
                        }
                    }
                }
                is MdBlock.TextBlock -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        block.lines.forEach { rawLine ->
                            val trimmed = rawLine.trimStart()
                            when {
                                trimmed.isBlank() -> Spacer(modifier = Modifier.height(2.dp))
                                trimmed.startsWith("### ") -> Text(
                                    text = formatInlineMarkdown(trimmed.removePrefix("### "), inlineCodeBg, inlineCodeFg),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                trimmed.startsWith("## ") -> Text(
                                    text = formatInlineMarkdown(trimmed.removePrefix("## "), inlineCodeBg, inlineCodeFg),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                trimmed.startsWith("# ") -> Text(
                                    text = formatInlineMarkdown(trimmed.removePrefix("# "), inlineCodeBg, inlineCodeFg),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("•", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = formatInlineMarkdown(trimmed.drop(2), inlineCodeBg, inlineCodeFg),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Regex("^\\d+\\.\\s+").containsMatchIn(trimmed) -> {
                                    val prefix = trimmed.substringBefore(" ")
                                    val body = trimmed.substringAfter(" ")
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(prefix, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = formatInlineMarkdown(body, inlineCodeBg, inlineCodeFg),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                else -> Text(
                                    text = formatInlineMarkdown(rawLine, inlineCodeBg, inlineCodeFg),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * ChatGPT-style Canvas editor modal: edit any AI response directly, refine with AI presets,
 * copy, share, or export to Downloads as Markdown.
 */
@Composable
fun CanvasEditorDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onRefineWithAi: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editableText by remember(initialText) { mutableStateOf(initialText) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "AI Canvas Editor",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Canvas")
                    }
                }

                OutlinedTextField(
                    value = editableText,
                    onValueChange = { editableText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp)
                        .verticalScroll(rememberScrollState()),
                    shape = RoundedCornerShape(16.dp)
                )

                Text(
                    text = "Quick AI Refine",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val actions = listOf(
                        "Shorten" to "Make this text shorter and clearer:\n\n$editableText",
                        "Polish" to "Polish and improve the tone and grammar of this text:\n\n$editableText",
                        "More Detail" to "Expand this text with richer details and examples:\n\n$editableText",
                        "Roman Urdu" to "Translate and explain this clearly in Roman Urdu:\n\n$editableText"
                    )
                    actions.forEach { (label, prompt) ->
                        OutlinedButton(onClick = {
                            onDismiss()
                            onRefineWithAi(prompt)
                        }) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(label)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = { FileShareUtils.copyToClipboard(context, "Canvas Text", editableText) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Canvas")
                    }
                    IconButton(onClick = { FileShareUtils.shareText(context, "Mind Space Ai Canvas", editableText) }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share Canvas")
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val res = FileShareUtils.saveTextToDownloads(
                                    context = context,
                                    fileName = "MindSpaceAi_Canvas_${System.currentTimeMillis()}.md",
                                    mimeType = "text/markdown",
                                    content = editableText
                                )
                                Toast.makeText(
                                    context,
                                    res.map { "Saved: $it" }.getOrElse { "Save failed" },
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save .md")
                    }
                }
            }
        }
    }
}
