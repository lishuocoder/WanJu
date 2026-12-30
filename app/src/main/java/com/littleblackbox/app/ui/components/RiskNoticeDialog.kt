package com.littleblackbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「风控使用提醒」弹窗：每个新版本首次进入时展示一次，提醒用户哪些高频 / 批量操作
 * 容易触发小黑盒服务端风控（账号被限制评论、发帖等），以及被限制后如何处理。
 * 只负责展示，何时展示与已读记录由 [com.littleblackbox.app.data.RiskNoticeStore] 维护。
 */
@Composable
fun RiskNoticeDialog(onConfirm: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    OverlayDialog(
        show = true,
        title = "风控使用提醒",
        summary = "本应用是第三方客户端，请求同样受小黑盒官方风控检测。为避免账号被限制（无法评论、发帖等），请尽量不要高频或批量使用以下功能：",
        onDismissRequest = onConfirm,
    ) {
        // 条目较多时可滚动，避免小屏设备上弹窗超出屏幕
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RiskNoticeItem(
                title = "评论 / 回复 / 插眼",
                body = "短时间内连续发表多条，容易被判定为刷屏；操作之间尽量间隔几秒。",
            )
            RiskNoticeItem(
                title = "点赞 / 收藏 / 关注",
                body = "短时间频繁点赞、收藏、关注，或反复取消，是最容易触发风控的高频行为。",
            )
            RiskNoticeItem(
                title = "发帖 / 编辑 / 删除",
                body = "连续发帖、反复修改或删除帖子与评论，操作失败时不要连续重试。",
            )
            RiskNoticeItem(
                title = "举报 / 拉黑",
                body = "频繁或恶意举报他人，同样可能触发账号限制。",
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "遇到「请稍后再试」「需要人机验证」等提示时先停一停；不要用脚本或第三方工具批量操作，" +
                "也不要频繁切换账号或网络环境。\n" +
                "验证码登录受官方风控限制无法使用，请改用「扫码登录」。\n" +
                "若提示「你的账号无法使用该功能…」，说明账号已被官方限制（网页端同样受限），" +
                "本应用无法绕过，请前往官方 App「设置 → 帮助中心 & 问题反馈」申诉。",
            style = MiuixTheme.textStyles.footnote2,
            color = colors.onBackgroundVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            ActionTextButton(
                text = "我知道了",
                onClick = onConfirm,
                modifier = Modifier.fillMaxWidth(),
                primary = true,
            )
        }
    }
}

/** 弹窗内单个提醒条目：圆角小卡片 + 主题色圆点标题 + 说明文字。 */
@Composable
private fun RiskNoticeItem(title: String, body: String) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                style = MiuixTheme.textStyles.subtitle,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = body,
            style = MiuixTheme.textStyles.footnote2,
            color = colors.onBackgroundVariant,
        )
    }
}
