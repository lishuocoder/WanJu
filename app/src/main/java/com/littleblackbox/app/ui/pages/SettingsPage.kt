@file:OptIn(top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi::class)

package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt
import com.littleblackbox.app.BuildConfig
import com.littleblackbox.app.data.BOTTOM_BAR_CLASSIC
import com.littleblackbox.app.data.BOTTOM_BAR_FLOATING
import com.littleblackbox.app.data.BOTTOM_BAR_LIQUID_GLASS
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.HOME_FEED_LAYOUT_LIST
import com.littleblackbox.app.data.HOME_FEED_LAYOUT_WATERFALL
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.BottomNavOrderEditor
import com.littleblackbox.app.ui.components.EmojiText
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.rememberToaster
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 正文排版默认值（与 UiSettings 默认值保持一致），用于「一键重置」。 */
private const val DEFAULT_ARTICLE_FONT_SP = 16
private const val DEFAULT_ARTICLE_LINE_HEIGHT_X100 = 176
private const val DEFAULT_ARTICLE_PARAGRAPH_DP = 20

/**
 * 设置页：
 * - 界面布局：首页信息流样式（列表 / 瀑布流）/ 顶栏 / 底部导航栏（经典、悬浮胶囊、OS4 玻璃、液体玻璃四种样式）/ 导航角标 /
 *   悬浮工具栏 / 悬浮按钮 / FPS 监视器，对应 miuix 示例里的布局选项，全部即时生效并持久化在本机；
 * - 底栏排序：按住手柄上下拖动调整 4 个主页面在底栏上的顺序；
 * - 外观：主题模式（跟随系统 / 浅色 / 深色）；
 * - 阅读体验（正文排版）：字体大小（14~26 sp，每格 1）、行高（1.20~2.40 ×，每格 0.10）、
 *   段间距（8~40 dp，每格 2），滑动时实时预览数值、松手后保存，仅作用于帖子正文；
 * - 账号：登录（支持手机验证码与扫码）、清除本地登录信息；
 * - 关于：版本、启动时自动检查更新（开关）、更新日志与免责声明。
 */
@Composable
fun SettingsPage(navigator: AppNavigator) {
    val session = Graph.session
    val uiStore = Graph.ui
    val s = uiStore.state
    val toast = rememberToaster()
    var showAbout by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    // 正文排版滑块的草稿值：拖动时实时更新显示，松手（onValueChangeFinished）才写入并持久化
    var fontSizeSp by remember { mutableIntStateOf(s.articleFontSizeSp) }
    var lineHeightX100 by remember { mutableIntStateOf(s.articleLineHeightX100) }
    var paragraphSpacingDp by remember { mutableIntStateOf(s.articleParagraphSpacingDp) }

    fun resetReadingLayout() {
        fontSizeSp = DEFAULT_ARTICLE_FONT_SP
        lineHeightX100 = DEFAULT_ARTICLE_LINE_HEIGHT_X100
        paragraphSpacingDp = DEFAULT_ARTICLE_PARAGRAPH_DP
        uiStore.update {
            it.copy(
                articleFontSizeSp = DEFAULT_ARTICLE_FONT_SP,
                articleLineHeightX100 = DEFAULT_ARTICLE_LINE_HEIGHT_X100,
                articleParagraphSpacingDp = DEFAULT_ARTICLE_PARAGRAPH_DP,
            )
        }
        toast("已重置为默认排版")
    }

    SubPageScaffold(title = "设置", onBack = { navigator.pop() }) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // ---------------- 界面布局 ----------------
                item(key = "layout_title") { SectionTitle("界面布局") }
                item(key = "layout_card") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            OverlayDropdownPreference(
                                items = HomeFeedLayoutOptions,
                                selectedIndex = s.homeFeedLayout.coerceIn(HOME_FEED_LAYOUT_LIST, HOME_FEED_LAYOUT_WATERFALL),
                                title = "首页信息流样式",
                                summary = "选择列表展示或双列瀑布流展示，首页顶栏也可一键切换",
                                onSelectedIndexChange = { v ->
                                    uiStore.update { it.copy(homeFeedLayout = v) }
                                },
                            )
                            ItemDivider()
                            SwitchPreference(
                                checked = s.showTopAppBar,
                                onCheckedChange = { v -> uiStore.update { it.copy(showTopAppBar = v) } },
                                title = "显示顶栏",
                                summary = "首页、搜索、我的页面顶部的大标题栏",
                            )
                            ItemDivider()
                            SwitchPreference(
                                checked = s.showNavigationBar,
                                onCheckedChange = { v -> uiStore.update { it.copy(showNavigationBar = v) } },
                                title = "显示底部导航栏",
                                summary = "首页 / 搜索 / 我的三个主标签的切换栏",
                            )
                            if (s.showNavigationBar) {
                                ItemDivider()
                                OverlayDropdownPreference(
                                    items = BottomBarStyleOptions,
                                    selectedIndex = s.bottomBarStyle.coerceIn(BOTTOM_BAR_CLASSIC, BOTTOM_BAR_LIQUID_GLASS),
                                    title = "底栏样式",
                                    summary = "经典整条贴底 / 悬浮胶囊 / OS4 玻璃 / 液体玻璃；玻璃与液体效果需要 Android 13 及以上，低版本自动降级",
                                    onSelectedIndexChange = { v ->
                                        uiStore.update { it.copy(bottomBarStyle = v) }
                                    },
                                )
                                ItemDivider()
                                SwitchPreference(
                                    checked = s.showNavigationBarBadge,
                                    onCheckedChange = { v -> uiStore.update { it.copy(showNavigationBarBadge = v) } },
                                    title = "显示导航角标",
                                    summary = "在「首页」标签上显示小圆点角标",
                                )
                                when (s.bottomBarStyle) {
                                    BOTTOM_BAR_FLOATING -> {
                                        ItemDivider()
                                        OverlayDropdownPreference(
                                            items = FloatingNavPositionOptions,
                                            selectedIndex = s.floatingNavigationBarPosition.coerceIn(0, 2),
                                            title = "悬浮导航栏位置",
                                            summary = "悬浮导航栏在屏幕底部的水平位置",
                                            onSelectedIndexChange = { v ->
                                                uiStore.update { it.copy(floatingNavigationBarPosition = v) }
                                            },
                                        )
                                    }
                                    BOTTOM_BAR_CLASSIC -> {
                                        ItemDivider()
                                        OverlayDropdownPreference(
                                            items = NavigationBarModeOptions,
                                            selectedIndex = s.navigationBarMode.coerceIn(0, 2),
                                            title = "导航栏样式",
                                            summary = "导航项文字与图标的显示方式",
                                            onSelectedIndexChange = { v ->
                                                uiStore.update { it.copy(navigationBarMode = v) }
                                            },
                                        )
                                    }
                                    else -> Unit
                                }
                            }
                            ItemDivider()
                            SwitchPreference(
                                checked = s.showFloatingToolbar,
                                onCheckedChange = { v -> uiStore.update { it.copy(showFloatingToolbar = v) } },
                                title = "显示悬浮工具栏",
                                summary = "首页左下角：刷新信息流 / 发布帖子 / 我的关注 / 设置",
                            )
                            ItemDivider()
                            SwitchPreference(
                                checked = s.showFloatingActionButton,
                                onCheckedChange = { v -> uiStore.update { it.copy(showFloatingActionButton = v) } },
                                title = "显示悬浮按钮",
                                summary = "首页悬浮的刷新按钮",
                            )
                            if (s.showFloatingActionButton) {
                                ItemDivider()
                                OverlayDropdownPreference(
                                    items = FabPositionOptions,
                                    selectedIndex = s.floatingActionButtonPosition.coerceIn(0, 2),
                                    title = "悬浮按钮位置",
                                    summary = "悬浮按钮在屏幕底部的水平位置",
                                    onSelectedIndexChange = { v ->
                                        uiStore.update { it.copy(floatingActionButtonPosition = v) }
                                    },
                                )
                            }
                            ItemDivider()
                            SwitchPreference(
                                checked = s.showFpsMonitor,
                                onCheckedChange = { v -> uiStore.update { it.copy(showFpsMonitor = v) } },
                                title = "显示 FPS 监视器",
                                summary = "在屏幕右上角实时显示当前帧率",
                            )
                        }
                    }
                }

                // ---------------- 底栏排序 ----------------
                if (s.showNavigationBar) {
                    item(key = "nav_order_title") { SectionTitle("底栏排序") }
                    item(key = "nav_order_card") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            BottomNavOrderEditor(
                                order = s.bottomNavOrder,
                                onOrderChange = { order -> uiStore.update { it.copy(bottomNavOrder = order) } },
                            )
                        }
                    }
                    item(key = "nav_order_hint") {
                        Text(
                            text = "按住右侧手柄上下拖动，调整首页 / 热榜 / 搜索 / 我的在底栏上的位置，松手后自动保存。",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }

                // ---------------- 外观 ----------------
                item(key = "appearance_title") { SectionTitle("外观") }
                item(key = "appearance_card") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        OverlayDropdownPreference(
                            items = listOf("跟随系统", "浅色", "深色"),
                            selectedIndex = session.themeMode.coerceIn(0, 2),
                            title = "主题模式",
                            summary = "切换浅色 / 深色外观，立即生效",
                            onSelectedIndexChange = { session.updateThemeMode(it) },
                        )
                    }
                }

                // ---------------- 阅读体验（正文排版） ----------------
                item(key = "reading_title") { SectionTitle("阅读体验") }
                item(key = "reading_card") {
                    val colors = MiuixTheme.colorScheme
                    val isDefaultReadingLayout = fontSizeSp == DEFAULT_ARTICLE_FONT_SP &&
                        lineHeightX100 == DEFAULT_ARTICLE_LINE_HEIGHT_X100 &&
                        paragraphSpacingDp == DEFAULT_ARTICLE_PARAGRAPH_DP
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = "正文排版",
                                style = MiuixTheme.textStyles.subtitle,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(8.dp))
                            // 实时预览区：按当前滑块草稿值渲染示例正文，拖动时立即变化
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceContainerHigh)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "实时预览",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = colors.onBackgroundVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    // 一键重置：恢复 16 sp / 1.76 × / 20 dp 并写回设置
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                if (isDefaultReadingLayout) colors.surfaceContainerHigh else colors.tertiaryContainer,
                                            )
                                            .clickable(enabled = !isDefaultReadingLayout) { resetReadingLayout() }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        MiuixIcon(
                                            MiuixIcons.Symbol.Refresh,
                                            null,
                                            Modifier.size(14.dp),
                                            if (isDefaultReadingLayout) colors.onBackgroundVariant else colors.primary,
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "一键重置",
                                            style = MiuixTheme.textStyles.footnote2,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isDefaultReadingLayout) colors.onBackgroundVariant else colors.primary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                EmojiText(
                                    text = "阅读排版预览",
                                    style = MiuixTheme.textStyles.title3,
                                    fontSize = (fontSizeSp + 3).sp,
                                    lineHeight = ((fontSizeSp + 3) * lineHeightX100 / 100f).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                )
                                Spacer(Modifier.height(paragraphSpacingDp.dp))
                                EmojiText(
                                    text = "拖动下方滑块，可以实时预览字号、行高与段间距的变化。",
                                    style = MiuixTheme.textStyles.body1,
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * lineHeightX100 / 100f).sp,
                                    color = colors.onSurface,
                                )
                                Spacer(Modifier.height(paragraphSpacingDp.dp))
                                EmojiText(
                                    text = "松手后自动保存，仅作用于帖子正文。",
                                    style = MiuixTheme.textStyles.body1,
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * lineHeightX100 / 100f).sp,
                                    color = colors.onSurface,
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            ReadingSliderItem(
                                label = "字号",
                                valueText = "$fontSizeSp sp",
                                hint = "14 - 26 sp，每格 1",
                                value = fontSizeSp.toFloat(),
                                valueRange = 14f..26f,
                                steps = 11,
                                onValueChange = { v -> fontSizeSp = v.roundToInt().coerceIn(14, 26) },
                                onValueChangeFinished = {
                                    uiStore.update { it.copy(articleFontSizeSp = fontSizeSp) }
                                },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(top = 4.dp),
                                color = MiuixTheme.colorScheme.dividerLine,
                            )
                            ReadingSliderItem(
                                label = "行高",
                                valueText = String.format(Locale.CHINA, "%.2f ×", lineHeightX100 / 100f),
                                hint = "1.20 - 2.40 ×，每格 0.10",
                                value = lineHeightX100 / 100f,
                                valueRange = 1.20f..2.40f,
                                steps = 11,
                                onValueChange = { v ->
                                    // v 以 x 为单位（如 1.76），乘 100 后吸附到最近的 10（即 0.10 一档）
                                    lineHeightX100 = (v * 10f).roundToInt().coerceIn(12, 24) * 10
                                },
                                onValueChangeFinished = {
                                    uiStore.update { it.copy(articleLineHeightX100 = lineHeightX100) }
                                },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(top = 4.dp),
                                color = MiuixTheme.colorScheme.dividerLine,
                            )
                            ReadingSliderItem(
                                label = "段间距",
                                valueText = "$paragraphSpacingDp dp",
                                hint = "8 - 40 dp，每格 2",
                                value = paragraphSpacingDp.toFloat(),
                                valueRange = 8f..40f,
                                steps = 15,
                                onValueChange = { v ->
                                    // 吸附到最近的偶数，保证每格 2 dp
                                    paragraphSpacingDp = (v / 2f).roundToInt().coerceIn(4, 20) * 2
                                },
                                onValueChangeFinished = {
                                    uiStore.update { it.copy(articleParagraphSpacingDp = paragraphSpacingDp) }
                                },
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "滑动实时预览，松手后保存。字号、行高与段间距只影响帖子正文。",
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                            )
                        }
                    }
                }

                // ---------------- 账号 ----------------
                item(key = "account_title") { SectionTitle("账号") }
                item(key = "account_card") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            val profile = session.profile
                            ArrowPreference(
                                title = if (profile == null) "登录小黑盒账号" else "登录 / 切换账号",
                                summary = if (profile == null) {
                                    "支持扫码登录，登录后可点赞、收藏与评论"
                                } else {
                                    "当前账号：${profile.username.ifBlank { profile.userId }}"
                                },
                                onClick = { navigator.push(Screen.Login) },
                            )
                            ItemDivider()
                            ArrowPreference(
                                title = "清除本地登录信息",
                                summary = "清除保存在本机的 Cookie 与账号资料",
                                onClick = {
                                    session.logoutLocal()
                                    toast("已清除本地登录信息")
                                },
                            )
                        }
                    }
                }

                // ---------------- 关于 ----------------
                item(key = "about_title") { SectionTitle("关于") }
                item(key = "about_card") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            ArrowPreference(
                                title = "版本",
                                summary = "${BuildConfig.VERSION_NAME} · 玩聚，基于 miuix 的第三方小黑盒社区客户端",
                            )
                            ItemDivider()
                            SwitchPreference(
                                checked = s.autoCheckUpdate,
                                onCheckedChange = { v -> uiStore.update { it.copy(autoCheckUpdate = v) } },
                                title = "启动时自动检查更新",
                                summary = "打开应用时自动检查 GitHub 最新版本，有新版本弹窗提示；关闭后仍可在「我的」页手动检查",
                            )
                            ItemDivider()
                            ArrowPreference(
                                title = "更新日志",
                                summary = "查看当前版本与历史版本的更新内容",
                                onClick = { navigator.push(Screen.Changelog) },
                            )
                            ItemDivider()
                            ArrowPreference(
                                title = "免责声明",
                                summary = "仅用于学习交流，与小黑盒官方无关",
                                onClick = { showAbout = true },
                            )
                        }
                    }
                }

                item(key = "footer") {
                    Text(
                        text = "以上开关会立即生效并保存在本机，重新打开应用后保持不变。\n" +
                            "界面组件来自开源项目 compose-miuix-ui/miuix；\n" +
                            "数据来自小黑盒公开网页端接口，仅供个人学习与交流使用。",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
            }

            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(listState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                trackPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
                endPadding = 2.dp,
                // 只作为滚动位置指示器：interactive=true 会拦截右侧触摸条区域的手势，导致设置页有时滑不动
                interactive = false,
            )
        }
    }

    if (showAbout) {
        OverlayDialog(
            show = showAbout,
            title = "免责声明",
            summary = "本应用是非官方的第三方学习项目，与小黑盒官方没有任何关联。\n\n" +
                "应用内展示的内容均来自小黑盒公开网页端接口，版权归原作者与平台所有。本项目不提供任何内容存储、修改或分发服务，也不鼓励任何形式的滥用。\n\n" +
                "请勿将本应用用于商业用途；因使用本应用产生的一切后果由使用者自行承担。",
            onDismissRequest = { showAbout = false },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                ActionTextButton(
                    text = "我知道了",
                    onClick = { showAbout = false },
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    SmallTitle(
        text = text,
        insideMargin = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
    )
}

@Composable
private fun ItemDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MiuixTheme.colorScheme.dividerLine,
    )
}

/** 正文排版设置项：标题 + 当前值 + miuix Slider（带刻度点）+ 说明。 */
@Composable
private fun ReadingSliderItem(
    label: String,
    valueText: String,
    hint: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.subtitle,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
            showKeyPoints = true,
        )
        Text(
            text = hint,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
        )
    }
}

private val HomeFeedLayoutOptions = listOf("列表", "瀑布流")
private val BottomBarStyleOptions = listOf("经典", "悬浮", "OS4 玻璃", "液体玻璃")
private val NavigationBarModeOptions = listOf("图标和文字", "仅图标", "图标和选中文字")
private val FloatingNavPositionOptions = listOf("居中", "靠左", "靠右")
private val FabPositionOptions = listOf("靠左", "居中", "靠右")
