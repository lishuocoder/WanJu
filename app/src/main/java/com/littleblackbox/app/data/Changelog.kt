package com.littleblackbox.app.data

import android.content.Context

/** 更新日志里的一块内容（由 CHANGELOG.md 解析得到）。 */
sealed interface ChangelogBlock {
    /** `## [版本号] - 日期` 版本标题。 */
    data class Version(val version: String, val date: String) : ChangelogBlock

    /** `### 小节标题`。 */
    data class Section(val heading: String) : ChangelogBlock

    /** 普通段落；[quote] 为 true 时是 `>` 引用块。 */
    data class Paragraph(val text: String, val quote: Boolean = false) : ChangelogBlock

    /** `- ` 列表项；[depth] 为缩进层级（顶层 0，子项 1 起）。 */
    data class Bullet(val text: String, val depth: Int = 0) : ChangelogBlock
}

/** 更新日志正文的行内样式。 */
enum class ChangelogSpanStyle { Plain, Bold, Code, Link }

/** 行内片段：`**加粗**`、`` `代码` ``、`[文字](链接)` 拆开后的结果（链接只保留显示文字）。 */
data class ChangelogSpan(val text: String, val style: ChangelogSpanStyle = ChangelogSpanStyle.Plain)

/** 读取打包在 assets 里的 CHANGELOG.md（构建时由根目录同步进来）。 */
object Changelog {
    const val ASSET_NAME = "CHANGELOG.md"

    fun load(context: Context): String = runCatching {
        context.assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }.getOrDefault("")
}

private val HEADING_LINE = Regex("""^#{1,6}\s+(.*)$""")
private val BULLET_MARKER = Regex("""^[-*]\s+(.+)$""")
private val RELEASE_TITLE_HEADING = Regex("""^(玩聚\s*)?\[?v?\d+(\.\d+)*\]?(\s|$)""")

/**
 * 把 GitHub Release 的 Markdown 说明压成适合弹窗展示的纯文本摘要：
 * 去掉标题井号、加粗、行内代码反引号、链接语法等标记（复用 [parseChangelogSpans]），
 * 开头的版本大标题（如「玩聚 v1.1.3」「[1.1.3] - 日期」）与弹窗标题重复所以丢掉，
 * 列表项前加「· 」，超过 [maxLength] 个字符截断并加省略号。
 */
internal fun releaseNotesSummary(body: String, maxLength: Int = 160): String {
    val lines = mutableListOf<String>()
    for (rawLine in body.lineSequence()) {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("---")) continue
        val heading = HEADING_LINE.matchEntire(line)
        if (heading != null) {
            val text = changelogPlainText(heading.groupValues[1])
            if (lines.isEmpty() && RELEASE_TITLE_HEADING.containsMatchIn(text)) continue
            if (text.isNotEmpty()) lines += text
            continue
        }
        val bullet = BULLET_MARKER.matchEntire(line)
        val content = changelogPlainText(bullet?.groupValues?.get(1) ?: line.trimStart('>').trim())
        if (content.isEmpty()) continue
        lines += if (bullet != null) "· $content" else content
    }
    val joined = lines.joinToString("\n")
    return if (joined.length <= maxLength) joined else joined.take(maxLength).trimEnd() + "…"
}

/** 行内标记转纯文本：`**加粗**` → 加粗、`` `代码` `` → 代码、`[文字](链接)` → 文字。 */
private fun changelogPlainText(text: String): String =
    parseChangelogSpans(text).joinToString("") { it.text }.trim()

private val VERSION_HEADING = Regex("""^##\s+\[([^\]]+)\](?:\s*-\s*(.+))?$""")
private val BULLET_LINE = Regex("""^(\s*)[-*]\s+(.+)$""")

/**
 * 把 CHANGELOG.md 解析为按顺序排列的块：`# 更新日志` 总标题与空行忽略；
 * 支持 `## [版本] - 日期`、`### 小节`、`- 列表项`（含缩进子项与续行）、`>` 引用与普通段落。
 */
internal fun parseChangelog(markdown: String): List<ChangelogBlock> {
    val blocks = mutableListOf<ChangelogBlock>()
    for (rawLine in markdown.lineSequence()) {
        val line = rawLine.trimEnd()
        if (line.isBlank()) continue
        val trimmed = line.trim()
        when {
            trimmed.startsWith("# ") -> continue
            trimmed.startsWith("### ") -> blocks += ChangelogBlock.Section(trimmed.removePrefix("### ").trim())
            else -> {
                val version = VERSION_HEADING.matchEntire(trimmed)
                when {
                    version != null -> blocks += ChangelogBlock.Version(
                        version = version.groupValues[1].trim(),
                        date = version.groupValues[2].trim(),
                    )
                    // 不符合 `## [版本] - 日期` 的二级标题直接忽略
                    trimmed.startsWith("## ") -> continue
                    trimmed.startsWith(">") -> {
                        val text = trimmed.trimStart('>').trim()
                        if (text.isEmpty()) continue
                        val last = blocks.lastOrNull()
                        // 连续的引用行合并为一段
                        if (last is ChangelogBlock.Paragraph && last.quote) {
                            blocks[blocks.lastIndex] = last.copy(text = last.text + "\n" + text)
                        } else {
                            blocks += ChangelogBlock.Paragraph(text, quote = true)
                        }
                    }
                    else -> {
                        val bullet = BULLET_LINE.matchEntire(line)
                        if (bullet != null) {
                            blocks += ChangelogBlock.Bullet(
                                text = bullet.groupValues[2].trim(),
                                depth = bullet.groupValues[1].length / 2,
                            )
                        } else if (line.first().isWhitespace()) {
                            // 缩进续行：接到上一条列表项 / 段落后面
                            when (val last = blocks.lastOrNull()) {
                                is ChangelogBlock.Bullet -> blocks[blocks.lastIndex] =
                                    last.copy(text = last.text + "\n" + trimmed)
                                is ChangelogBlock.Paragraph -> blocks[blocks.lastIndex] =
                                    last.copy(text = last.text + "\n" + trimmed)
                                else -> blocks += ChangelogBlock.Paragraph(trimmed)
                            }
                        } else {
                            blocks += ChangelogBlock.Paragraph(trimmed)
                        }
                    }
                }
            }
        }
    }
    return blocks
}

/** 解析行内标记：`**加粗**`、`` `代码` ``、`[文字](链接)`；未闭合的标记按普通文字处理。 */
internal fun parseChangelogSpans(text: String): List<ChangelogSpan> {
    val spans = mutableListOf<ChangelogSpan>()
    val plain = StringBuilder()
    fun flushPlain() {
        if (plain.isNotEmpty()) {
            spans += ChangelogSpan(plain.toString(), ChangelogSpanStyle.Plain)
            plain.clear()
        }
    }
    var index = 0
    while (index < text.length) {
        when {
            text.startsWith("**", index) -> {
                val end = text.indexOf("**", index + 2)
                if (end > index + 2) {
                    flushPlain()
                    val inner = text.substring(index + 2, end)
                    if (inner.indexOf('`') >= 0) {
                        // 加粗里嵌了行内代码：把加粗段拆成「加粗 + 代码」两种片段
                        for (sub in parseChangelogSpans(inner)) {
                            spans += if (sub.style == ChangelogSpanStyle.Plain) {
                                sub.copy(style = ChangelogSpanStyle.Bold)
                            } else {
                                sub
                            }
                        }
                    } else {
                        spans += ChangelogSpan(inner, ChangelogSpanStyle.Bold)
                    }
                    index = end + 2
                } else {
                    plain.append("**")
                    index += 2
                }
            }
            text[index] == '`' -> {
                val end = text.indexOf('`', index + 1)
                if (end > index + 1) {
                    flushPlain()
                    spans += ChangelogSpan(text.substring(index + 1, end), ChangelogSpanStyle.Code)
                    index = end + 1
                } else {
                    plain.append('`')
                    index++
                }
            }
            text[index] == '[' -> {
                val closeBracket = text.indexOf(']', index + 1)
                val openParen = if (closeBracket > index + 1 && closeBracket + 1 < text.length) closeBracket + 1 else -1
                if (closeBracket > index + 1 && openParen > 0 && text[openParen] == '(') {
                    val end = text.indexOf(')', openParen + 1)
                    if (end > openParen + 1) {
                        flushPlain()
                        spans += ChangelogSpan(text.substring(index + 1, closeBracket), ChangelogSpanStyle.Link)
                        index = end + 1
                    } else {
                        plain.append('[')
                        index++
                    }
                } else {
                    plain.append('[')
                    index++
                }
            }
            else -> {
                plain.append(text[index])
                index++
            }
        }
    }
    flushPlain()
    return spans
}
