package com.littleblackbox.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val RefreshThreshold = 64.dp
private val RefreshMaxPull = 140.dp
private val RefreshHeaderHeight = 52.dp
private const val PullDamping = 0.5f

/**
 * 自研下拉刷新容器（替代 miuix PullToRefresh）：
 * - 只在下拉手势（内容已在顶部、仍有向下余量）时经 nestedScroll 消费一小段，绝不在刷新期间拦截滚动；
 * - 手指松开时（onPreFling）超过阈值才触发 [onRefresh]，否则弹簧回弹；
 * - 刷新态完全由调用方的 [isRefreshing] 驱动，没有内部状态机竞态，不会出现列表被吞掉滚动而"卡住"。
 */
@Composable
fun PullRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val thresholdPx = remember(density) { with(density) { RefreshThreshold.toPx() } }
    val maxPullPx = remember(density) { with(density) { RefreshMaxPull.toPx() } }
    val refreshingState = rememberUpdatedState(isRefreshing)
    val onRefreshState = rememberUpdatedState(onRefresh)
    val pullOffset = remember { mutableFloatStateOf(0f) }
    val resetJob = remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    // 进入刷新态时归零下拉距离并取消未完成的回弹动画
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            resetJob.value?.cancel()
            pullOffset.floatValue = 0f
        }
    }
    DisposableEffect(Unit) {
        onDispose { resetJob.value?.cancel() }
    }

    val connection = remember(thresholdPx, maxPullPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // 下拉头部展开时，向上滚动先收起头部，剩余滚动照常交给列表
                if (available.y < 0f && pullOffset.floatValue > 0f && !refreshingState.value) {
                    resetJob.value?.cancel()
                    val next = (pullOffset.floatValue + available.y).coerceAtLeast(0f)
                    val consumed = next - pullOffset.floatValue
                    pullOffset.floatValue = next
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (refreshingState.value) return Offset.Zero
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y <= 0f) return Offset.Zero
                resetJob.value?.cancel()
                val next = (pullOffset.floatValue + available.y * PullDamping).coerceAtMost(maxPullPx)
                val applied = next - pullOffset.floatValue
                if (applied <= 0f) return Offset.Zero
                pullOffset.floatValue = next
                return Offset(0f, applied)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val offset = pullOffset.floatValue
                if (offset <= 0f || refreshingState.value) return Velocity.Zero
                if (offset >= thresholdPx) {
                    pullOffset.floatValue = 0f
                    onRefreshState.value()
                } else {
                    resetJob.value?.cancel()
                    resetJob.value = scope.launch {
                        animate(
                            initialValue = offset,
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ) { value, _ -> pullOffset.floatValue = value }
                    }
                }
                return Velocity.Zero
            }
        }
    }

    Column(modifier.nestedScroll(connection)) {
        val offsetDp = with(density) { pullOffset.floatValue.toDp() }
        val headerHeight: Dp = when {
            isRefreshing -> RefreshHeaderHeight
            offsetDp > 0.dp -> offsetDp.coerceAtMost(RefreshMaxPull)
            else -> 0.dp
        }
        if (headerHeight > 0.dp) {
            Box(Modifier.fillMaxWidth().height(headerHeight), contentAlignment = Alignment.Center) {
                if (isRefreshing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        InfiniteProgressIndicator(size = 20.dp, color = MiuixTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "正在刷新…",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                    }
                } else {
                    Text(
                        text = if (pullOffset.floatValue >= thresholdPx) "松开刷新" else "下拉刷新",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
    }
}

/**
 * 让不可滚动的占位内容（加载中 / 错误 / 空态）也能响应下拉手势：
 * 占满视口的滚动容器在顶部仍会把向下拖动余量交给外层 PullRefresh。
 */
@Composable
fun PullablePlaceholder(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val top = contentPadding.calculateTopPadding()
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = top),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((viewportHeight - top).coerceAtLeast(0.dp)),
                content = content,
            )
        }
    }
}
