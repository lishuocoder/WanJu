package com.littleblackbox.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.ImageSaver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f
private const val ZOOMED_THRESHOLD = 1.01f

/**
 * 全屏图片预览（以覆盖层形式画在页面最上层，不新建窗口）：
 * - 左右滑动切换，页码指示；
 * - 双击图片在原始大小与 [DOUBLE_TAP_SCALE] 倍之间切换，双指捏合自由缩放（最大 [MAX_SCALE] 倍），
 *   放大后可单指拖动查看细节，放大状态下禁止翻页以免误切；
 * - 单击图片任意处或右上角按钮关闭；
 * - 右上角「保存」把当前图片下载后写入系统相册（Android 10+ 走 MediaStore 无需权限；
 *   Android 9 及以下首次保存时申请存储权限）；
 * - 自己注册 BackHandler，返回键优先关闭预览而不是退出帖子；
 * - 背景、关闭按钮与页码配色跟随应用主题（浅色 / 深色）。
 */
@Composable
fun ImageViewer(images: List<String>, initialIndex: Int, onDismiss: () -> Unit) {
    val shown = remember(images) { images.filter { it.isNotBlank() } }
    if (shown.isEmpty()) return
    val start = initialIndex.coerceIn(0, shown.lastIndex)
    val pagerState = rememberPagerState(initialPage = start) { shown.size }
    // 当前图片放大期间禁止翻页，避免单指拖动图片时误触翻页
    var zoomed by remember { mutableStateOf(false) }
    val colors = MiuixTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    var saving by remember { mutableStateOf(false) }
    var pendingSaveUrl by remember { mutableStateOf<String?>(null) }

    fun saveImage(url: String) {
        if (saving) return
        if (url.isBlank()) {
            toast("图片地址无效")
            return
        }
        saving = true
        scope.launch {
            try {
                val bytes = Graph.repo.downloadImage(url)
                ImageSaver.saveToGallery(context, bytes, fileNamePrefix = "wanju")
                toast("已保存到相册")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(e.message ?: "保存图片失败，请稍后重试")
            } finally {
                saving = false
            }
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val url = pendingSaveUrl
        pendingSaveUrl = null
        if (granted && url != null) {
            saveImage(url)
        } else if (!granted) {
            toast("需要存储权限才能保存图片")
        }
    }

    fun requestSaveCurrent() {
        val url = shown.getOrNull(pagerState.currentPage).orEmpty()
        val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (!needsPermission) {
            saveImage(url)
        } else {
            pendingSaveUrl = url
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    BackHandler(onBack = onDismiss)

    Box(Modifier.fillMaxSize().background(colors.surface)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !zoomed,
        ) { page ->
            ZoomablePage(
                url = shown[page],
                page = page,
                onSingleTap = onDismiss,
                onZoomChanged = { zoomed = it },
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh)
                    .clickable(enabled = !saving) { requestSaveCurrent() },
                contentAlignment = Alignment.Center,
            ) {
                if (saving) {
                    InfiniteProgressIndicator(size = 18.dp, color = colors.onSurface)
                } else {
                    MiuixIcon(MiuixIcons.Symbol.Save, "保存图片", Modifier.size(19.dp), colors.onSurface)
                }
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                MiuixIcon(MiuixIcons.Symbol.Close1, "关闭预览", Modifier.size(20.dp), colors.onSurface)
            }
        }

        if (shown.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${shown.size}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 单张可缩放图片：双击缩放、双指捏合、放大后单指拖动、单击关闭。 */
@Composable
private fun ZoomablePage(
    url: String,
    page: Int,
    onSingleTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
) {
    var scale by remember(page) { mutableFloatStateOf(1f) }
    var offset by remember(page) { mutableStateOf(Offset.Zero) }
    val currentOnSingleTap by rememberUpdatedState(onSingleTap)
    val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(page) {
                detectTapGestures(
                    onTap = { currentOnSingleTap() },
                    onDoubleTap = { pos ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        if (scale > ZOOMED_THRESHOLD) {
                            scale = 1f
                            offset = Offset.Zero
                            currentOnZoomChanged(false)
                        } else {
                            scale = DOUBLE_TAP_SCALE
                            offset = clampOffset(
                                offset = zoomAround(offset, pos, center, 1f, DOUBLE_TAP_SCALE, Offset.Zero),
                                scale = DOUBLE_TAP_SCALE,
                                size = size,
                            )
                            currentOnZoomChanged(true)
                        }
                    },
                )
            }
            .pointerInput(page) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            // 双指：以两指中心为锚点缩放，同时跟随平移
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val oldScale = scale
                            val newScale = (oldScale * zoomChange).coerceIn(1f, MAX_SCALE)
                            if (newScale != oldScale || panChange != Offset.Zero) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                offset = clampOffset(
                                    offset = zoomAround(offset, centroid, center, oldScale, newScale, panChange),
                                    scale = newScale,
                                    size = size,
                                )
                                scale = newScale
                                val nowZoomed = newScale > ZOOMED_THRESHOLD
                                if (nowZoomed != (oldScale > ZOOMED_THRESHOLD)) currentOnZoomChanged(nowZoomed)
                            }
                            // 消费事件，避免捏合过程中触底内容或翻页
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (pressed.size == 1 && scale > ZOOMED_THRESHOLD) {
                            // 已放大时单指拖动图片（未放大时不消费事件，交给 HorizontalPager 翻页）
                            val change = pressed.first()
                            val panChange = change.positionChange()
                            if (panChange != Offset.Zero) {
                                offset = clampOffset(offset + panChange, scale, size)
                                change.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    // 手势结束时若已缩回原始大小，归位偏移
                    if (scale <= ZOOMED_THRESHOLD && (scale != 1f || offset != Offset.Zero)) {
                        scale = 1f
                        offset = Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = url,
            contentDescription = "图片 ${page + 1}",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}

/** 以 [pivot] 为不动点从 [from] 倍缩放 [to] 倍，并叠加平移 [pan]。 */
private fun zoomAround(
    offset: Offset,
    pivot: Offset,
    center: Offset,
    from: Float,
    to: Float,
    pan: Offset,
): Offset {
    val k = if (from <= 0f) 1f else to / from
    val relative = pivot - center
    return relative - (relative - offset) * k + pan
}

/** 限制平移范围，避免放大后的图片被拖出可视区域。 */
private fun clampOffset(offset: Offset, scale: Float, size: IntSize): Offset {
    if (scale <= 1f) return Offset.Zero
    val maxX = size.width * (scale - 1f) / 2f
    val maxY = size.height * (scale - 1f) / 2f
    return Offset(
        offset.x.coerceIn(-maxX, maxX),
        offset.y.coerceIn(-maxY, maxY),
    )
}
