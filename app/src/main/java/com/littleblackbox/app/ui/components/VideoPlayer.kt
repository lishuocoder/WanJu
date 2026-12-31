package com.littleblackbox.app.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.littleblackbox.app.ui.theme.ForceStatusBarIcons
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.FullScreen
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

/** 支持的可选播放倍速（按顺序循环切换）。 */
internal val VIDEO_SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

/** 播放倍速循环：切换到列表里的下一档；当前值不在列表里时回到 1.0x。 */
internal fun nextVideoSpeed(current: Float): Float {
    val index = VIDEO_SPEEDS.indexOfFirst { abs(it - current) < 0.001f }
    return if (index < 0) 1.0f else VIDEO_SPEEDS[(index + 1) % VIDEO_SPEEDS.size]
}

/** 倍速标签：0.75 → "0.75x"，1.0 → "1.0x"，1.5 → "1.5x"，2.0 → "2.0x"。 */
internal fun videoSpeedLabel(speed: Float): String {
    val hundredths = (speed * 100).toInt().coerceAtLeast(0)
    val whole = hundredths / 100
    val frac = hundredths % 100
    return when {
        frac == 0 -> "$whole.0x"
        frac % 10 == 0 -> "$whole.${frac / 10}x"
        frac < 10 -> "$whole.0${frac}x"
        else -> "$whole.${frac}x"
    }
}

/** 播放时间格式化：负值按 0 处理，不足一小时显示 m:ss，超过一小时显示 h:mm:ss。 */
internal fun formatVideoTime(positionMs: Int): String {
    val totalSeconds = positionMs.coerceAtLeast(0) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    val ss = if (seconds < 10) "0$seconds" else seconds.toString()
    val mm = if (minutes < 10) "0$minutes" else minutes.toString()
    return if (hours > 0) "$hours:$mm:$ss" else "${minutes}:$ss"
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * 站内视频播放覆盖层（全屏黑底）：
 * - 使用系统 VideoView（MediaPlayer）直接播放帖子返回的 video_url，自绘播放控制：点击画面显隐控制条、
 *   中央播放 / 暂停 / 重播、底部进度条可拖动、当前时间 / 总时长、倍速切换、横竖屏切换；
 * - 播放中保持屏幕常亮，缓冲 / 首次加载显示转圈提示，控制条播放中 3.5 秒自动隐藏；
 * - 加载失败时显示错误信息，支持原地重试与「用浏览器打开」兜底；
 * - 返回键 / 右上角关闭按钮退出，退出时停止播放、恢复屏幕常亮设置与屏幕方向。
 */
@Composable
fun VideoPlayerOverlay(url: String, onDismiss: () -> Unit) {
    key(url) {
        VideoPlayerContent(url = url, onDismiss = onDismiss)
    }
}

@Composable
private fun VideoPlayerContent(url: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val scrimController = LocalStatusBarScrimController.current
    var prepared by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf("") }
    var videoView by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var hasEnded by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(0) }
    var speed by remember { mutableFloatStateOf(1f) }
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsTick by remember { mutableIntStateOf(0) }
    var seeking by remember { mutableStateOf(false) }
    var orientationChanged by remember { mutableStateOf(false) }

    BackHandler(onBack = onDismiss)
    // 全屏黑底播放：临时隐藏根布局顶部的状态栏渐变遮罩，并把状态栏图标强制为白色（浅色主题下也清晰可见）
    DisposableEffect(scrimController) {
        scrimController.suppress()
        onDispose { scrimController.release() }
    }
    ForceStatusBarIcons(darkIcons = false)
    // 播放期间保持屏幕常亮；退出时复位屏幕方向（仅当本页改过方向）
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            if (orientationChanged) {
                context.findActivity()?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    fun showControls() {
        controlsVisible = true
        controlsTick++
    }

    fun applySpeed(target: Float) {
        val mp = mediaPlayer ?: return
        runCatching { mp.playbackParams = mp.playbackParams.setSpeed(target) }
    }

    fun play() {
        val vv = videoView ?: return
        if (hasEnded) {
            vv.seekTo(0)
            positionMs = 0
            hasEnded = false
        }
        applySpeed(speed)
        vv.start()
        isPlaying = true
        showControls()
    }

    fun pause() {
        videoView?.takeIf { it.isPlaying }?.pause()
        isPlaying = false
        showControls()
    }

    fun togglePlay() {
        if (!prepared || failed) return
        if (isPlaying) pause() else play()
    }

    fun retry() {
        val vv = videoView ?: return
        failed = false
        prepared = false
        isBuffering = false
        isPlaying = false
        hasEnded = false
        errorText = ""
        positionMs = 0
        durationMs = 0
        controlsVisible = true
        vv.stopPlayback()
        vv.setVideoURI(Uri.parse(url))
    }

    fun toggleOrientation() {
        val activity = context.findActivity() ?: return
        val landscape = activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        activity.requestedOrientation = if (landscape) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        orientationChanged = true
        showControls()
    }

    // 播放进度轮询：播放中每 200ms 同步一次进度 / 时长 / 播放状态
    LaunchedEffect(prepared, failed) {
        if (!prepared || failed) return@LaunchedEffect
        while (true) {
            val vv = videoView
            if (vv != null && !seeking) {
                val dur = runCatching { vv.duration }.getOrDefault(0)
                if (dur > 0) durationMs = dur
                if (!hasEnded) positionMs = runCatching { vv.currentPosition }.getOrDefault(positionMs).coerceIn(0, maxOf(0, durationMs))
                isPlaying = runCatching { vv.isPlaying }.getOrDefault(isPlaying)
            }
            delay(200)
        }
    }

    // 播放中控制条自动隐藏：每次操作（controlsTick 递增）都会重新计时
    LaunchedEffect(controlsVisible, isPlaying, controlsTick, prepared, failed) {
        if (controlsVisible && isPlaying && prepared && !failed) {
            delay(3500)
            controlsVisible = false
        }
    }

    val chromeVisible = controlsVisible || !prepared || failed
    val showSeekControls = prepared && !failed && controlsVisible

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                VideoView(ctx).apply {
                    setOnPreparedListener { mp ->
                        mediaPlayer = mp
                        prepared = true
                        failed = false
                        isBuffering = false
                        hasEnded = false
                        durationMs = mp.duration.coerceAtLeast(0)
                        mp.isLooping = false
                        runCatching { mp.playbackParams = mp.playbackParams.setSpeed(speed) }
                        start()
                        isPlaying = true
                    }
                    setOnInfoListener { _, what, _ ->
                        when (what) {
                            MediaPlayer.MEDIA_INFO_BUFFERING_START -> isBuffering = true
                            MediaPlayer.MEDIA_INFO_BUFFERING_END,
                            MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START,
                            -> isBuffering = false
                        }
                        true
                    }
                    setOnCompletionListener {
                        isPlaying = false
                        isBuffering = false
                        hasEnded = true
                        positionMs = durationMs
                        showControls()
                    }
                    setOnErrorListener { _, what, extra ->
                        prepared = false
                        failed = true
                        isPlaying = false
                        isBuffering = false
                        errorText = "播放失败（错误码 $what/$extra）"
                        true
                    }
                    setVideoURI(Uri.parse(url))
                    videoView = this
                }
            },
            onRelease = { vv ->
                vv.stopPlayback()
                if (videoView === vv) videoView = null
                mediaPlayer = null
            },
        )

        // 手势层：点击画面显示 / 隐藏控制条（播放中才允许点一下隐藏，暂停时点击保持显示）
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    if (controlsVisible && isPlaying) {
                        controlsVisible = false
                    } else {
                        showControls()
                    }
                },
        )

        // 控制条可见时的上下渐变底，保证白色图标 / 文字在亮画面上也能看清
        if (chromeVisible) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent))),
            )
        }
        if (showSeekControls) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))),
            )
        }

        // 首次加载中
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

        // 播放中缓冲
        if (prepared && !failed && isBuffering) {
            InfiniteProgressIndicator(
                size = 34.dp,
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // 中央播放 / 暂停 / 重播按钮
        if (prepared && !failed && controlsVisible && !isBuffering) {
            VideoOverlayIconButton(
                symbol = if (isPlaying) MiuixIcons.Symbol.Pause else MiuixIcons.Symbol.Play,
                description = when {
                    hasEnded -> "重播"
                    isPlaying -> "暂停"
                    else -> "播放"
                },
                onClick = { togglePlay() },
                modifier = Modifier.align(Alignment.Center),
                size = 64.dp,
                iconSize = 30.dp,
                backgroundAlpha = 0.48f,
            )
        }

        // 播放失败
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionTextButton(
                        text = "重试",
                        onClick = { retry() },
                        primary = true,
                    )
                    ActionTextButton(
                        text = "用浏览器打开",
                        onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            onDismiss()
                        },
                    )
                }
            }
        }

        // 底部控制条：进度条 + 播放键 + 时间 + 倍速 + 横竖屏切换
        if (showSeekControls) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
            ) {
                VideoSeekBar(
                    progress = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                    enabled = durationMs > 0,
                    onSeekStart = {
                        seeking = true
                        showControls()
                    },
                    onSeek = { fraction ->
                        positionMs = (durationMs * fraction).toInt().coerceIn(0, maxOf(0, durationMs))
                    },
                    onSeekEnd = { fraction ->
                        seeking = false
                        val target = (durationMs * fraction).toInt().coerceIn(0, maxOf(0, durationMs))
                        positionMs = target
                        if (hasEnded && durationMs - target > 300) {
                            // 播完后再拖回中间：从新位置继续播放
                            hasEnded = false
                            videoView?.seekTo(target)
                            play()
                        } else {
                            videoView?.seekTo(target)
                            showControls()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VideoOverlayIconButton(
                        symbol = if (isPlaying) MiuixIcons.Symbol.Pause else MiuixIcons.Symbol.Play,
                        description = if (isPlaying) "暂停" else if (hasEnded) "重播" else "播放",
                        onClick = { togglePlay() },
                        size = 36.dp,
                        iconSize = 20.dp,
                        backgroundAlpha = 0f,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${formatVideoTime(positionMs)} / ${formatVideoTime(durationMs)}",
                        style = MiuixTheme.textStyles.footnote1,
                        color = Color.White,
                        maxLines = 1,
                    )
                    Spacer(Modifier.weight(1f))
                    // 倍速切换：点一下切到下一档
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable {
                                speed = nextVideoSpeed(speed)
                                if (isPlaying) applySpeed(speed)
                                showControls()
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = videoSpeedLabel(speed),
                            style = MiuixTheme.textStyles.footnote1,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    VideoOverlayIconButton(
                        symbol = MiuixIcons.Symbol.FullScreen,
                        description = "切换横竖屏",
                        onClick = { toggleOrientation() },
                        size = 36.dp,
                        iconSize = 20.dp,
                        backgroundAlpha = 0.16f,
                    )
                }
            }
        }

        // 右上角关闭按钮（加载 / 失败时也始终显示，便于随时退出）
        if (chromeVisible) {
            VideoOverlayIconButton(
                symbol = MiuixIcons.Symbol.Close1,
                description = "关闭视频",
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 8.dp, end = 12.dp),
                size = 40.dp,
                iconSize = 20.dp,
                backgroundAlpha = 0.45f,
            )
        }
    }
}

/** 视频控制条上的圆形图标按钮：半透明黑底 + 白色图标。 */
@Composable
private fun VideoOverlayIconButton(
    symbol: VariableSymbol,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    backgroundAlpha: Float = 0.45f,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (backgroundAlpha > 0f) Color.Black.copy(alpha = backgroundAlpha) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        MiuixIcon(symbol, description, Modifier.size(iconSize), Color.White)
    }
}

/**
 * 视频进度条：点击任意位置跳转，按住左右拖动预览并松手跳转。
 * 拖动过程中用本地 fraction 显示，避免和 200ms 轮询回来的旧进度打架。
 */
@Composable
private fun VideoSeekBar(
    progress: Float,
    enabled: Boolean,
    onSeekStart: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var widthPx by remember { mutableIntStateOf(1) }
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val shown = (if (dragging) dragFraction else progress).coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = modifier
            .height(32.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val fraction = (offset.x / widthPx).coerceIn(0f, 1f)
                    onSeekStart()
                    onSeek(fraction)
                    onSeekEnd(fraction)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                        onSeekStart()
                        onSeek(dragFraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                        onSeek(dragFraction)
                    },
                    onDragEnd = {
                        dragging = false
                        onSeekEnd(dragFraction)
                    },
                    onDragCancel = {
                        dragging = false
                        onSeekEnd(dragFraction)
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(Color.White.copy(alpha = 0.32f)),
        )
        Box(
            Modifier
                .fillMaxWidth(shown)
                .height(3.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(Color.White),
        )
        Box(
            Modifier
                .offset(x = (maxWidth * shown - 6.dp).coerceAtLeast(0.dp))
                .size(12.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}
