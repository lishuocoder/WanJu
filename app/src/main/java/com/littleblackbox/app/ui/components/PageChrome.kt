package com.littleblackbox.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.XhhException
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Email
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 顶栏返回按钮（onClick 放在最后，支持 `BackIconButton { ... }` 尾随 lambda 写法）。 */
@Composable
fun BackIconButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = modifier, minWidth = 44.dp, minHeight = 44.dp) {
        MiuixIcon(MiuixIcons.Symbol.Back, "返回", Modifier.size(24.dp))
    }
}

/**
 * 页面 Scaffold 的窗口 inset：只保留底部系统导航栏与左右挖孔，顶部不再给状态栏预留高度。
 * 配合可完全收起的顶栏使用——顶栏收起后内容直接铺到屏幕最顶端、滚动时从状态栏下方穿过，
 * 状态栏图标可读性由根布局顶部自上而下的渐变遮罩保证（内容真正画到透明状态栏下方，即沉浸式状态栏）。
 */
@Composable
fun nonTopWindowInsets(): WindowInsets = WindowInsets.navigationBars
    .only(WindowInsetsSides.Bottom)
    .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))

/** 大标题的水平留白与右侧操作区收尾：与 miuix TopAppBar 的 TitlePadding(26dp) / ActionIconPadding(16dp) 一致。 */
private val LargeTitleHorizontalPadding = 26.dp
private val TopBarActionEndPadding = 16.dp

/** 大标题上下的呼吸留白（相对状态栏下沿）；有副标题时底部留 8dp，无副标题时 4dp（与 miuix 默认值一致）。 */
private val LargeTitleTopPadding = 8.dp
private val LargeTitleBottomPadding = 4.dp
private val SubtitleBottomPadding = 8.dp

/**
 * 带大标题的主 Tab 顶栏（首页 / 「我的」/ 热榜），自绘而不套 miuix `TopAppBar`：
 * 一是 `TopAppBar` 的大标题模式会在标题上方固定预留 `CollapsedHeight`（52dp）给「折叠后的小标题」，
 * 而本应用顶栏是整块上滑收起（`collapsibleHeader`），从不折叠成小标题，那一行永远空着，看起来标题上方
 * 一大片空白；二是它的 `actions` 槽位固定在那 52dp 折叠行内，放进大标题行里会明显高于大标题。
 *
 * 这里直接按 miuix 大标题的字号（`title1`）、颜色（`onSurface`）与左右内边距（26dp / 操作区 16dp）排版：
 * 状态栏下沿只留 8dp 就开始画标题，标题行同一 [Row] 里放右侧操作区并垂直居中（44dp 点击区通过零高度
 * 占位修饰符上下溢出，不撑高这一行，也不改变标题行间距），外层 [collapsibleHeader] 的裁剪与上移照常生效。
 */
@Composable
fun LargeTitleTopAppBar(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surface)
            .windowInsetsPadding(
                WindowInsets.systemBars.only(WindowInsetsSides.Top)
                    .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .union(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal)),
            )
            .padding(
                start = LargeTitleHorizontalPadding,
                end = TopBarActionEndPadding,
                top = LargeTitleTopPadding,
                bottom = if (subtitle.isNotEmpty()) SubtitleBottomPadding else LargeTitleBottomPadding,
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                color = colors.onSurface,
                fontSize = MiuixTheme.textStyles.title1.fontSize,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(
                modifier = Modifier.layout { measurable, constraints ->
                    // 只按 0 高度占位：44dp 的点击区域围绕大标题行中线居中、上下溢出，不撑高这一行
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, 0) {
                        placeable.placeRelative(0, -placeable.height / 2)
                    }
                },
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                color = colors.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.body2,
            )
        }
    }
}

/** 顶栏右上角的消息中心入口（小信封图标）；onClick 放最后，支持 `MessageCenterIconButton { ... }` 尾随 lambda 写法。 */
@Composable
fun MessageCenterIconButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = modifier, minWidth = 44.dp, minHeight = 44.dp) {
        MiuixIcon(MiuixIcons.Symbol.Email, "消息中心", Modifier.size(22.dp))
    }
}

/** 顶栏右上角的设置入口（齿轮图标）；onClick 放最后，支持 `SettingsIconButton { ... }` 尾随 lambda 写法。 */
@Composable
fun SettingsIconButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = modifier, minWidth = 44.dp, minHeight = 44.dp) {
        MiuixIcon(MiuixIcons.Symbol.Settings, "设置", Modifier.size(22.dp))
    }
}

/**
 * 二级页统一脚手架：小标题栏 + 返回按钮。
 * contentWindowInsets 只保留底部系统导航栏（innerPadding.bottom），顶部状态栏高度不再占位：
 * 页面内容向下滚动（翻阅下文）时顶栏连同状态栏留白一起完全收起，反向滚动时恢复显示；
 * 顶栏收起后内容向上铺满到屏幕顶端，从透明状态栏下方穿过（顶部由根布局自上而下的渐变遮罩柔和淡出）。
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
        contentWindowInsets = nonTopWindowInsets(),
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
        // CAPTCHA 统一用服务端原话（如「请先验证」）；写操作接口会自行覆盖为更具体的文案
        XhhException.Kind.CAPTCHA -> message ?: "操作需要完成人机验证，请稍后再试"
        XhhException.Kind.NETWORK -> message ?: "网络异常，请稍后重试"
        XhhException.Kind.API -> message ?: "请求失败，请稍后重试"
    }
    else -> message ?: "操作失败，请稍后重试"
}

/**
 * 该异常是否意味着需要引导用户去登录（未登录 / 匿名访问触发验证）。
 *
 * 注意：这是一个偏「读接口」的语义——匿名访问帖子详情等会以 show_captcha 表达「需要登录」。
 * 对于已登录用户的写操作（评论 / 点赞等），show_captcha 表示风控人机验证而非未登录，
 * 调用方应自行判断登录态，不要把已登录用户误带到登录页。
 */
fun Throwable.needsLogin(): Boolean = this is XhhException &&
    (kind == XhhException.Kind.LOGIN_REQUIRED || kind == XhhException.Kind.CAPTCHA)
