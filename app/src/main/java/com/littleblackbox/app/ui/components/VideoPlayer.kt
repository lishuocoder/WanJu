package com.littleblackbox.app.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.littleblackbox.app.ui.theme.ForceStatusBarIcons
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 站内视频播放覆盖层（全屏黑底）：
 * - 使用系统 VideoView（MediaPlayer）直接播放帖子返回的 video_url，带系统媒体控制条（播放/暂停/进度）；
 * - 加载失败时显示错误信息，并提供「用浏览器打开」兜底；
 * - 返回键 / 右上角关闭按钮退出，退出时停止播放并释放。
 */
@Composable
fun VideoPlayerOverlay(url: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var prepared by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }
    var errorText by remember(url) { mutableStateOf("") }
    BackHandler(onBack = onDismiss)
    // 全屏黑底播放：临时隐藏根布局顶部的状态栏磨砂遮罩，并把状态栏图标强制为白色（浅色主题下也清晰可见）
    val scrimController = LocalStatusBarScrimController.current
    DisposableEffect(scrimController) {
        scrimController.suppress()
        onDispose { scrimController.release() }
    }
    ForceStatusBarIcons(darkIcons = false)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        key(url) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val controller = MediaController(ctx)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        setOnPreparedListener { mp ->
                            prepared = true
                            failed = false
                            mp.isLooping = false
                            start()
                            runCatching { controller.show() }
                        }
                        setOnErrorListener { _, what, extra ->
                            prepared = false
                            failed = true
                            errorText = "播放失败（错误码 $what/$extra）"
                            true
                        }
                        setOnCompletionListener { runCatching { controller.show() } }
                        setVideoURI(Uri.parse(url))
                    }
                },
                onRelease = { it.stopPlayback() },
            )
        }

        if (!prepared && !failed) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                InfiniteProgressIndicator(size = 34.dp, color = Color.White)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "视频加载中…",
                    style = MiuixTheme.textStyles.footnote1,
                    color = Color.White,
                )
            }
        }

        if (failed) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "视频无法在应用内播放",
                    style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                if (errorText.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = errorText,
                        style = MiuixTheme.textStyles.footnote1,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
                Spacer(Modifier.height(16.dp))
                PrimaryButton(
                    text = "用浏览器打开",
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        onDismiss()
                    },
                )
            }
        }

        // 右上角关闭按钮（盖在视频画面之上）
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 8.dp, end = 12.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            MiuixIcon(MiuixIcons.Symbol.Close1, "关闭视频", Modifier.size(20.dp), Color.White)
        }
    }
}
