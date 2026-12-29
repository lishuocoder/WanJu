package com.littleblackbox.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 骨架屏基础块：圆角矩形 + 横向循环扫光（1.2s 线性往复）。
 * 底色取主题 surfaceContainerHigh，高光为叠加在底色上的低透明度白色，深浅色主题都跟随。
 */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
) {
    val base = MiuixTheme.colorScheme.surfaceContainerHigh
    val highlight = Color.White.copy(alpha = 0.14f).compositeOver(base)
    val transition = rememberInfiniteTransition(label = "skeleton")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "skeletonSweep",
    )
    Spacer(
        modifier
            .clip(shape)
            .drawBehind {
                val w = size.width.coerceAtLeast(1f)
                val x = -w + progress * 3f * w
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(base, highlight, base),
                        start = Offset(x, 0f),
                        end = Offset(x + w, 0f),
                    ),
                )
            },
    )
}

/** 首页分类行骨架：与 52dp 圆角图标 + 下方文字的横向分类行同形。 */
@Composable
fun SkeletonCategoryRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(5) {
            Column(modifier = Modifier.width(62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                SkeletonBox(Modifier.size(52.dp), RoundedCornerShape(15.dp))
                Spacer(Modifier.height(6.dp))
                SkeletonBox(Modifier.width(40.dp).height(11.dp), RoundedCornerShape(5.dp))
            }
        }
    }
}

/** 信息流帖子卡片骨架：作者行 + 标题 / 摘要 + 配图 + 底部标签与互动数据。 */
@Composable
fun SkeletonFeedCard(modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkeletonBox(Modifier.size(34.dp), CircleShape)
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    SkeletonBox(Modifier.width(96.dp).height(13.dp), RoundedCornerShape(6.dp))
                    Spacer(Modifier.height(6.dp))
                    SkeletonBox(Modifier.width(64.dp).height(10.dp), RoundedCornerShape(5.dp))
                }
                SkeletonBox(Modifier.width(48.dp).height(18.dp), RoundedCornerShape(50))
            }
            Spacer(Modifier.height(12.dp))
            SkeletonBox(Modifier.fillMaxWidth(0.86f).height(16.dp), RoundedCornerShape(6.dp))
            Spacer(Modifier.height(8.dp))
            SkeletonBox(Modifier.fillMaxWidth().height(12.dp), RoundedCornerShape(5.dp))
            Spacer(Modifier.height(7.dp))
            SkeletonBox(Modifier.fillMaxWidth(0.62f).height(12.dp), RoundedCornerShape(5.dp))
            Spacer(Modifier.height(12.dp))
            SkeletonBox(Modifier.fillMaxWidth().height(150.dp), RoundedCornerShape(12.dp))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkeletonBox(Modifier.width(58.dp).height(14.dp), RoundedCornerShape(50))
                Spacer(Modifier.weight(1f))
                SkeletonBox(Modifier.width(40.dp).height(11.dp), RoundedCornerShape(5.dp))
                Spacer(Modifier.width(14.dp))
                SkeletonBox(Modifier.width(40.dp).height(11.dp), RoundedCornerShape(5.dp))
            }
        }
    }
}

/** 信息流首屏骨架列表：首次加载时按卡片形状占位。 */
@Composable
fun SkeletonFeedList(
    modifier: Modifier = Modifier,
    count: Int = 4,
    horizontalPadding: Dp = 12.dp,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = horizontalPadding, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(count) { SkeletonFeedCard() }
    }
}
