package com.littleblackbox.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.littleblackbox.app.data.BottomNavOrder
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Menu
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 拖拽排序的位移计算（移植自 c001apk 的 DragReorderTarget）：
 * 按手指行进方向单向判断是否越过相邻项的一半，越过就换位并扣除该行高度；
 * 同时把整体位移限制在全部行的总高度范围内，快速拖动一次跨过多项也不会飞出卡片。
 */
internal fun dragReorderTarget(
    from: Int,
    heights: List<Int>,
    currentOffset: Float,
    deltaY: Float,
): Pair<Int, Float> {
    if (from !in heights.indices || heights.any { it <= 0 }) return from to currentOffset
    val before = heights.take(from).sum().toFloat()
    val after = heights.drop(from + 1).sum().toFloat()
    var offset = (currentOffset + deltaY).coerceIn(-before, after)
    var target = from
    if (deltaY > 0f) {
        while (target < heights.lastIndex && offset > heights[target + 1] / 2f) {
            offset -= heights[target + 1]
            target++
        }
    } else if (deltaY < 0f) {
        while (target > 0 && -offset > heights[target - 1] / 2f) {
            offset += heights[target - 1]
            target--
        }
    }
    return target to offset
}

/**
 * 设置页「底栏排序」编辑器（拖拽交互移植自 c001apk 的 ReorderablePreferenceGroup）：
 * 在同一个卡片内用普通 Column 逐行显示 4 个主页面，右侧拖动手柄可上下拖动调整顺序；
 * 拖动时实时回调新顺序（松手后弹簧回弹到位，手势取消则恢复拖动前的顺序），
 * 同时保留无障碍「上移 / 下移」操作。行高由内容自然决定，系统字体放大时不会裁切。
 *
 * @param order 当前顺序（[BottomNavOrder] 页面 ID 列表），由调用方持有。
 * @param onOrderChange 每次移动以及取消恢复时回调新的顺序。
 */
@Composable
internal fun BottomNavOrderEditor(
    order: List<Int>,
    onOrderChange: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val items = remember(order) { BottomNavOrder.normalize(order) }
    val icons = rememberBottomNavIcons()
    var localOrder by remember { mutableStateOf<List<Int>?>(null) }
    var lastPublished by remember { mutableStateOf<List<Int>?>(null) }
    var draggingId by remember { mutableStateOf<Int?>(null) }
    var settlingId by remember { mutableStateOf<Int?>(null) }
    var dragDistance by remember { mutableFloatStateOf(0f) }
    var dragStartOrder by remember { mutableStateOf(items) }
    var settleFrom by remember { mutableFloatStateOf(0f) }
    var settleStarted by remember { mutableStateOf(false) }
    val rowHeights = remember { mutableStateMapOf<Int, Int>() }
    val settleOffset = remember { Animatable(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val working = localOrder ?: items
    val dragShape = RoundedCornerShape(16.dp)

    // 外部修改（例如重置顺序）比手势快照更新：放弃本地草稿，不把旧顺序写回去
    LaunchedEffect(items, draggingId, enabled) {
        if ((!enabled && draggingId != null) ||
            (localOrder != null && items != localOrder && items != lastPublished)
        ) {
            draggingId = null
            dragDistance = 0f
            settlingId = null
            settleJob?.cancel()
            localOrder = null
            lastPublished = null
        } else if (draggingId == null && localOrder != null && items == localOrder) {
            localOrder = null
            lastPublished = null
        }
    }

    fun startDrag(pageId: Int): Boolean {
        if (!enabled || draggingId != null) return false
        val index = working.indexOf(pageId)
        if (index < 0 || working.size < 2) return false
        settleJob?.cancel()
        settlingId = null
        settleStarted = false
        localOrder = working
        lastPublished = items
        dragStartOrder = working
        dragDistance = 0f
        draggingId = pageId
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        return true
    }

    fun dragBy(deltaY: Float) {
        val pageId = draggingId ?: return
        val current = localOrder ?: items
        val from = current.indexOf(pageId)
        if (from < 0) return
        val heights = current.map { rowHeights[it] ?: 0 }
        val (target, offset) = dragReorderTarget(from, heights, dragDistance, deltaY)
        dragDistance = offset
        if (target != from) {
            val moved = BottomNavOrder.move(current, from, target)
            localOrder = moved
            lastPublished = moved
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onOrderChange(moved)
        }
    }

    fun endDrag() {
        val pageId = draggingId ?: return
        val residual = dragDistance
        draggingId = null
        dragDistance = 0f
        if (abs(residual) < 1f) return
        settlingId = pageId
        settleFrom = residual
        settleStarted = false
        settleJob?.cancel()
        settleJob = scope.launch {
            settleOffset.snapTo(residual)
            settleStarted = true
            settleOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            )
            if (settlingId == pageId) settlingId = null
        }
    }

    fun cancelDrag() {
        val pageId = draggingId
        draggingId = null
        dragDistance = 0f
        settlingId = null
        settleStarted = false
        settleJob?.cancel()
        if (pageId == null) return
        // 手势被取消时不能留下拖动到一半的顺序
        val restored = dragStartOrder
        localOrder = restored
        lastPublished = restored
        onOrderChange(restored)
    }

    fun moveBy(pageId: Int, direction: Int): Boolean {
        if (!enabled || draggingId != null) return false
        val current = localOrder ?: items
        val from = current.indexOf(pageId)
        if (from < 0) return false
        val to = from + direction
        if (to !in current.indices) return false
        val moved = BottomNavOrder.move(current, from, to)
        localOrder = moved
        lastPublished = moved
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onOrderChange(moved)
        return true
    }

    Column(modifier = modifier) {
        working.forEachIndexed { index, pageId ->
            val isDragging = draggingId == pageId
            val isSettling = settlingId == pageId
            key(pageId) {
                // 只有被拖动的行离开原位，其余行随顺序变化直接重新排布
                val offsetY = when {
                    isDragging -> dragDistance
                    isSettling -> if (settleStarted) settleOffset.value else settleFrom
                    else -> 0f
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging || isSettling) 1f else 0f)
                        .offset { IntOffset(0, offsetY.roundToInt()) }
                        .onSizeChanged { rowHeights[pageId] = it.height }
                        .then(
                            if (isDragging || isSettling) {
                                Modifier
                                    .shadow(6.dp, dragShape)
                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh, dragShape)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Column {
                        BottomNavOrderRow(
                            icon = icons.getValue(pageId),
                            label = bottomNavLabels.getValue(pageId),
                            dragHandle = {
                                ReorderHandle(
                                    enabled = enabled,
                                    canMoveUp = index > 0,
                                    canMoveDown = index < working.lastIndex,
                                    onStart = { startDrag(pageId) },
                                    onDrag = { if (draggingId == pageId) dragBy(it) },
                                    onEnd = { if (draggingId == pageId) endDrag() },
                                    onCancel = { if (draggingId == pageId) cancelDrag() },
                                    onMoveUp = { moveBy(pageId, -1) },
                                    onMoveDown = { moveBy(pageId, 1) },
                                )
                            },
                        )
                        if (index < working.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MiuixTheme.colorScheme.dividerLine,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomNavOrderRow(
    icon: ImageVector,
    label: String,
    dragHandle: @Composable () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = colors.onSurface,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.subtitle,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        dragHandle()
    }
}

/**
 * 排序拖动手柄：
 * 按下时先消费 down 事件，避免触发父级滚动；超过触摸阈值后才开始拖动，松手 / 取消时通知结束。
 * 对无法使用拖动手势的用户保留无障碍「上移 / 下移」自定义操作。
 */
@Composable
private fun ReorderHandle(
    enabled: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onStart: () -> Boolean,
    onDrag: (Float) -> Unit,
    onEnd: () -> Unit,
    onCancel: () -> Unit,
    onMoveUp: () -> Boolean,
    onMoveDown: () -> Boolean,
) {
    val currentOnStart by rememberUpdatedState(onStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnEnd by rememberUpdatedState(onEnd)
    val currentOnCancel by rememberUpdatedState(onCancel)
    val currentOnMoveUp by rememberUpdatedState(onMoveUp)
    val currentOnMoveDown by rememberUpdatedState(onMoveDown)

    val color = if (enabled) {
        MiuixTheme.colorScheme.onSurfaceVariantActions
    } else {
        MiuixTheme.colorScheme.disabledOnSurface
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .semantics {
                contentDescription = "按住拖动调整底栏顺序"
                val actions = buildList {
                    if (enabled && canMoveUp) {
                        add(CustomAccessibilityAction("上移") { currentOnMoveUp() })
                    }
                    if (enabled && canMoveDown) {
                        add(CustomAccessibilityAction("下移") { currentOnMoveDown() })
                    }
                }
                if (actions.isNotEmpty()) customActions = actions
            }
            .then(
                if (enabled) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            // 手柄接管这次手势：不触发行的点击，也不让父级列表滚动
                            down.consume()
                            var initialDelta = 0f
                            val slopChange = awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
                                initialDelta = overSlop.y
                                change.consume()
                            } ?: return@awaitEachGesture
                            slopChange.consume()
                            if (!currentOnStart()) return@awaitEachGesture
                            currentOnDrag(initialDelta)
                            var completed = false
                            try {
                                completed = drag(down.id) { change ->
                                    currentOnDrag(change.positionChange().y)
                                    change.consume()
                                }
                            } finally {
                                if (completed) currentOnEnd() else currentOnCancel()
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        MiuixIcon(
            symbol = MiuixIcons.Symbol.Menu,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = color,
        )
    }
}
