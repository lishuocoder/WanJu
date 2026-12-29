package com.littleblackbox.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.XhhException
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 顶栏返回按钮（onClick 放在最后，支持 `BackIconButton { ... }` 尾随 lambda 写法）。 */
@Composable
fun BackIconButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = modifier, minWidth = 44.dp, minHeight = 44.dp) {
        MiuixIcon(MiuixIcons.Symbol.Back, "返回", Modifier.size(24.dp))
    }
}

/**
 * 二级页统一脚手架：小标题栏 + 返回按钮。
 * 默认 contentWindowInsets 会把底部系统导航栏留给页面内边距（innerPadding.bottom）。
 * 页面内容向下滚动（翻阅下文）时顶栏自动上滑隐藏，反向滚动时恢复显示；
 * 顶栏隐藏后 Scaffold 会把它的高度从 innerPadding 里扣掉，内容区随之向上铺开。
 */
@Composable
fun SubPageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    hideHeaderOnScroll: Boolean = true,
    content: @Composable (PaddingValues) -> Unit,
) {
    val hideState = rememberHideHeaderState()
    val hideConnection = rememberHideHeaderConnection(hideState, enabled = hideHeaderOnScroll)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .collapsibleHeader(hideState, enabled = hideHeaderOnScroll),
            ) {
                SmallTopAppBar(
                    title = title,
                    navigationIcon = { BackIconButton { onBack() } },
                    actions = actions,
                )
            }
        },
        bottomBar = bottomBar,
        containerColor = MiuixTheme.colorScheme.surface,
    ) { inner ->
        // 挂在滚动内容外层，观察列表 / 下拉刷新等子节点产生的滚动距离
        Box(Modifier.fillMaxSize().nestedScroll(hideConnection)) {
            content(inner)
        }
    }
}

/** 轻量提示（Toast），用于操作成功/失败的即时反馈。 */
@Composable
fun rememberToaster(): (String) -> Unit {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        { message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }
}

/** 把异常转为适合直接展示给用户的文案。 */
fun Throwable.userMessage(): String = when (this) {
    is XhhException -> when (kind) {
        XhhException.Kind.LOGIN_REQUIRED -> "请先登录小黑盒账号"
        XhhException.Kind.CAPTCHA -> "该内容需要登录后才能查看"
        XhhException.Kind.NETWORK -> message ?: "网络异常，请稍后重试"
        XhhException.Kind.API -> message ?: "请求失败，请稍后重试"
    }
    else -> message ?: "操作失败，请稍后重试"
}

/** 该异常是否意味着需要引导用户去登录（未登录 / 触发了匿名验证）。 */
fun Throwable.needsLogin(): Boolean = this is XhhException &&
    (kind == XhhException.Kind.LOGIN_REQUIRED || kind == XhhException.Kind.CAPTCHA)
