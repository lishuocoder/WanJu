package com.littleblackbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 全应用统一的分段标签栏，视觉对齐底部悬浮导航栏（FloatingNavigationBar）：
 * - 外层是悬浮胶囊：大圆角 + surfaceContainer 底色 + 柔和投影，无描边；
 * - 选中项文字加粗、onSurfaceContainer 全不透明；未选中项 40% 透明度（与底部导航栏未选中态一致）；
 * - 按压时与底部导航栏一样降低透明度作为反馈。
 */
@Composable
fun AppTabRow(
    tabs: List<String>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
) {
    val colors = MiuixTheme.colorScheme
    val capsule = RoundedCornerShape(percent = 50)
    Row(
        modifier = modifier
            .height(height)
            .shadow(elevation = 4.dp, shape = capsule, clip = false)
            .clip(capsule)
            .background(colors.surfaceContainer)
            .padding(4.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { index, label ->
            AppTabItem(
                label = label,
                selected = index == selectedTabIndex,
                onClick = { onTabSelected(index) },
            )
        }
    }
}

@Composable
private fun RowScope.AppTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // 透明度与底部导航栏（NavigationBarItemColors）的按压 / 选中状态保持一致
    val textColor: Color = when {
        selected && pressed -> colors.onSurfaceContainer.copy(alpha = 0.5f)
        selected -> colors.onSurfaceContainer
        pressed -> colors.onSurfaceContainer.copy(alpha = 0.6f)
        else -> colors.onSurfaceContainer.copy(alpha = 0.4f)
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(percent = 50))
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = interaction,
                indication = null,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            style = MiuixTheme.textStyles.body1,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
