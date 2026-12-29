package com.littleblackbox.app.ui.components

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits

/** 输入长度限制：超过 [max] 个字符时回退本次修改（配合 miuix 新版 TextField 的 inputTransformation 使用）。 */
fun maxLengthInput(max: Int): InputTransformation = InputTransformation {
    if (length > max) revertAllChanges()
}

/** 多行输入，最多显示 [maxLines] 行（超出后输入框内部滚动）。 */
fun maxLinesInput(maxLines: Int): TextFieldLineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = maxLines)

/** 多行输入：初始至少显示 [minLines] 行高度，最多 [maxLines] 行（超出后输入框内部滚动）。 */
fun multiLineInput(minLines: Int, maxLines: Int): TextFieldLineLimits =
    TextFieldLineLimits.MultiLine(minHeightInLines = minLines, maxHeightInLines = maxLines)

/** 单行输入。 */
val SingleLineInput: TextFieldLineLimits = TextFieldLineLimits.SingleLine
