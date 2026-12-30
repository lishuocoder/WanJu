package com.littleblackbox.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.AppRelease
import com.littleblackbox.app.data.releaseNotesSummary
import top.yukonga.miuix.kmp.overlay.OverlayDialog

/**
 * 「发现新版本」弹窗：启动时自动检查（AppRoot）与「我的 → 检查更新」手动检查共用。
 * 只负责展示；何时检查、如何比较版本由调用方负责。点击「前往下载」或关闭弹窗都走对应回调。
 * Release 说明会先压成纯文本摘要（[releaseNotesSummary]），不把 Markdown 标记原样显示出来。
 */
@Composable
fun UpdateAvailableDialog(
    release: AppRelease,
    currentVersion: String,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    val notes = remember(release.notes) { releaseNotesSummary(release.notes) }
    OverlayDialog(
        show = true,
        title = "发现新版本",
        summary = buildString {
            append("当前版本 v$currentVersion，最新版本 v${release.versionName}。\n\n")
            append(if (notes.isBlank()) "前往 GitHub Releases 页面下载新版本安装包。" else notes)
        },
        onDismissRequest = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ActionTextButton(
                text = "稍后再说",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            ActionTextButton(
                text = "前往下载",
                onClick = onDownload,
                modifier = Modifier.weight(1f),
                primary = true,
            )
        }
    }
}
