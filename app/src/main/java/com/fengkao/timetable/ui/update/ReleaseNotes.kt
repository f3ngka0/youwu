package com.fengkao.timetable.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.data.update.UpdateInfo
import com.fengkao.timetable.ui.theme.InkMuted
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkMid
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.commonmark.ext.autolink.AutolinkExtension
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.*
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.*
import org.commonmark.node.Text as MarkdownText
import org.commonmark.parser.Parser

private val parser by lazy {
    Parser.builder().extensions(listOf(
        TablesExtension.create(), StrikethroughExtension.create(),
        TaskListItemsExtension.create(), AutolinkExtension.create(),
    )).build()
}

internal fun parseNotes(raw: String): Node = parser.parse(raw.removePrefix("\uFEFF"))
private fun Node.children() = generateSequence(firstChild) { it.next }

// 只生成 Compose 文本和网页链接。远程图片以可点击的说明显示，不主动加载外部资源。
internal fun noteText(node: Node, accent: Color, codeBg: Color): AnnotatedString = buildAnnotatedString {
    fun inline(n: Node) {
        fun content() = n.children().forEach { inline(it) }
        when (n) {
            is MarkdownText -> append(n.literal)
            is HardLineBreak -> append('\n')
            is SoftLineBreak -> append(' ')
            is StrongEmphasis -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { content() }
            is Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { content() }
            is Strikethrough -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { content() }
            is Code -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) { append(n.literal) }
            is Link, is Image -> {
                val url = if (n is Link) n.destination else (n as Image).destination
                val web = url.toHttpUrlOrNull()
                if (web == null) content() else {
                    val style = SpanStyle(color = accent, textDecoration = TextDecoration.Underline)
                    withLink(LinkAnnotation.Url(web.toString(), TextLinkStyles(style))) {
                        if (n.firstChild == null) append(if (n is Image) "查看图片" else web.host) else content()
                    }
                }
            }
            is HtmlInline -> if (n.literal.lowercase() in listOf("<br>", "<br/>", "<br />")) append('\n')
            is TaskListItemMarker -> append(if (n.isChecked) "☑ " else "☐ ")
            else -> content()
        }
    }
    inline(node)
}

/** GitHub 发布页的版本标题和独立下载行已由弹窗提供，保留其余 Markdown。 */
internal fun dialogNotes(info: UpdateInfo): Node {
    val root = parseNotes(info.notes)
    val title = root.firstChild as? Heading
    if (title?.level == 1 && title.firstChild is MarkdownText && title.firstChild.next == null) {
        val text = (title.firstChild as MarkdownText).literal.trim()
        if (text in listOf("有梧 ${info.version}", "有梧 v${info.version}", "v${info.version}", info.version)) title.unlink()
    }
    val downloads = root.firstChild as? org.commonmark.node.Paragraph
    if (downloads != null && info.apkUrl != null) {
        val nodes = downloads.children().toList()
        if (nodes.any { it is Link } && nodes.all {
            when (it) {
                is Link -> it.destination == info.apkUrl || it.destination == info.mirrorUrl
                is MarkdownText -> it.literal.trim() in listOf("", "|")
                is SoftLineBreak, is HardLineBreak -> true
                else -> false
            }
        }) downloads.unlink()
    }
    return root
}

@Composable
internal fun ReleaseNotes(info: UpdateInfo) {
    val root = remember(info) { dialogNotes(info) }
    if (root.firstChild == null) Text("这个版本带来了一些改进与修复。", color = InkMid, fontSize = 14.sp)
    else NoteBlocks(root)
}

@Composable
private fun NoteBlocks(parent: Node) {
    val accent = InkDark
    val tint = InkMid.copy(alpha = 0.10f)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (block in parent.children()) {
            when (block) {
                is TaskListItemMarker -> continue // 与正文并排显示在列表标记位置
                is ListBlock -> {
                    var number = (block as? OrderedList)?.markerStartNumber ?: 1
                    for (item in block.children()) {
                        Row {
                            val task = item.firstChild as? TaskListItemMarker
                            val marker = when {
                                task != null -> if (task.isChecked) "☑  " else "☐  "
                                block is OrderedList -> "${number++}. "
                                else -> "•  "
                            }
                            Text(marker, color = InkMuted, fontSize = 14.sp, lineHeight = 21.sp,
                                modifier = Modifier.widthIn(min = 16.dp))
                            Box(Modifier.weight(1f)) { NoteBlocks(item) }
                        }
                    }
                }
                is BlockQuote -> Box(Modifier.background(tint, RoundedCornerShape(8.dp)).padding(10.dp)) {
                    NoteBlocks(block)
                }
                is ThematicBreak -> HorizontalDivider(color = tint)
                is FencedCodeBlock, is IndentedCodeBlock -> {
                    val code = if (block is FencedCodeBlock) block.literal else (block as IndentedCodeBlock).literal
                    Text(code.trimEnd('\n'), color = InkDark, fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                        lineHeight = 18.sp, modifier = Modifier.fillMaxWidth().background(tint, RoundedCornerShape(8.dp))
                            .horizontalScroll(rememberScrollState()).padding(10.dp))
                }
                is TableBlock -> Column(Modifier.horizontalScroll(rememberScrollState())) {
                    for (section in block.children()) for (row in section.children()) {
                        Row {
                            for (cell in row.children().filterIsInstance<TableCell>()) {
                                Text(noteText(cell, accent, tint),
                                    modifier = Modifier.width(120.dp).padding(6.dp),
                                    textAlign = when (cell.alignment) {
                                        TableCell.Alignment.RIGHT -> TextAlign.End
                                        TableCell.Alignment.CENTER -> TextAlign.Center
                                        else -> TextAlign.Start
                                    },
                                    fontWeight = if (cell.isHeader) FontWeight.Bold else FontWeight.Normal,
                                    color = InkDark, fontSize = 13.sp, lineHeight = 19.sp)
                            }
                        }
                        HorizontalDivider(color = tint)
                    }
                }
                is HtmlBlock -> Text(block.literal.trim(), color = InkMid, fontSize = 13.sp)
                else -> {
                    val heading = block as? Heading
                    val size = when (heading?.level) { 1 -> 17; 2 -> 16; null -> 14; else -> 15 }
                    Text(remember(block, accent, tint) { noteText(block, accent, tint) },
                        fontWeight = if (heading != null) FontWeight.Bold else FontWeight.Normal,
                        color = if (heading != null) InkDark else InkMid,
                        fontSize = size.sp, lineHeight = (size + 7).sp,
                        modifier = Modifier.padding(top = if (heading != null && block.previous != null) 10.dp else 0.dp))
                }
            }
        }
    }
}
