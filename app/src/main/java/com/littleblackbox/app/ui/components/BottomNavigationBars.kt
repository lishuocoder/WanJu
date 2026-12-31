package com.littleblackbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.littleblackbox.app.data.BOTTOM_BAR_CLASSIC
import com.littleblackbox.app.data.BOTTOM_BAR_LIQUID_GLASS
import com.littleblackbox.app.data.BOTTOM_BAR_OS4
import com.littleblackbox.app.data.BottomNavOrder
import com.littleblackbox.app.ui.components.liquid.LiquidGlassBottomBar
import com.littleblackbox.app.ui.components.liquid.LiquidGlassBottomBarDefaults
import com.littleblackbox.app.ui.components.liquid.LiquidGlassBottomBarItem
import com.littleblackbox.app.ui.components.liquid.isMiuixRuntimeShaderAvailable
import com.littleblackbox.app.ui.components.liquid.rememberLiquidGlassGravityAngle
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarDefaults
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.FloatingToolbarDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.HomeFill
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 主底栏的一个标签页：稳定页面 ID + 图标 + 文字 + 是否显示角标。 */
internal data class BottomNavItem(
    val pageId: Int,
    val icon: ImageVector,
    val label: String,
    val showBadge: Boolean = false,
)

/** 主页面标签文字（按 [BottomNavOrder] 的页面 ID 索引）。 */
internal val bottomNavLabels: Map<Int, String> = mapOf(
    BottomNavOrder.HOME to "首页",
    BottomNavOrder.HOT to "热榜",
    BottomNavOrder.SEARCH to "搜索",
    BottomNavOrder.PROFILE to "我的",
)

/** 主页面标签图标（按 [BottomNavOrder] 的页面 ID 索引），只构建一次。 */
@Composable
internal fun rememberBottomNavIcons(): Map<Int, ImageVector> = remember {
    mapOf(
        BottomNavOrder.HOME to MiuixIcons.Symbol.HomeFill.toImageVector(),
        BottomNavOrder.HOT to HotRankIcon,
        BottomNavOrder.SEARCH to MiuixIcons.Symbol.Search.toImageVector(),
        BottomNavOrder.PROFILE to MiuixIcons.Symbol.Profile.toImageVector(),
    )
}

/**
 * 应用主底栏，四种样式（参照 c001apk 的 MiuixNavigationScaffold 移植）：
 * - [BOTTOM_BAR_CLASSIC] 经典：整条贴底，miuix NavigationBar + 跟随真实底部安全区的占位；
 * - 悬浮（其余默认值）：胶囊悬浮在底部，内容模糊透出胶囊；
 * - [BOTTOM_BAR_OS4] OS4：玻璃材质迷你胶囊（miuix-glass + miuix-material）；
 * - [BOTTOM_BAR_LIQUID_GLASS] 液体玻璃：重力高光 + 折射模糊的液态玻璃底栏，支持横向拖动切换标签，
 *   不支持 RuntimeShader 的设备自动降级为容器色 + 指示器胶囊。
 *
 * 模糊来自 [backdrop]（Android 13 及以上用 miuix-blur 实时采样内容层，低版本自动降级为不透明容器色）；
 * 角标只在 item.showBadge 为 true 的标签上显示。
 */
@Composable
internal fun AppBottomBar(
    style: Int,
    items: List<BottomNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: BarBackdrop?,
    modifier: Modifier = Modifier,
    navigationBarMode: Int = 0,
    floatingPosition: Int = 0,
) {
    val badge: @Composable () -> Unit = remember { { Badge() } }
    val selected = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    when (style) {
        BOTTOM_BAR_CLASSIC -> ClassicBottomBar(
            items = items,
            selectedIndex = selected,
            onSelect = onSelect,
            badge = badge,
            backdrop = backdrop,
            navigationBarMode = navigationBarMode,
            modifier = modifier,
        )
        BOTTOM_BAR_OS4 -> Os4BottomBar(
            items = items,
            selectedIndex = selected,
            onSelect = onSelect,
            badge = badge,
            backdrop = backdrop,
            modifier = modifier,
        )
        BOTTOM_BAR_LIQUID_GLASS -> LiquidGlassBottomBarHost(
            items = items,
            selectedIndex = selected,
            onSelect = onSelect,
            badge = badge,
            backdrop = backdrop,
            modifier = modifier,
        )
        else -> FloatingCapsuleBottomBar(
            items = items,
            selectedIndex = selected,
            onSelect = onSelect,
            badge = badge,
            backdrop = backdrop,
            floatingPosition = floatingPosition,
            modifier = modifier,
        )
    }
}

@Composable
private fun ClassicBottomBar(
    items: List<BottomNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    badge: @Composable () -> Unit,
    backdrop: BarBackdrop?,
    navigationBarMode: Int,
    modifier: Modifier = Modifier,
) {
    val container = MiuixTheme.colorScheme.surfaceContainer
    // Miuix NavigationBar 默认保留 24 dp 最小底部占位，关闭系统小横条后不会下沉，这里改为跟随真实底部安全区
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (backdrop != null) Modifier.barBlur(backdrop)
                else Modifier.background(container),
            ),
    ) {
        NavigationBar(
            color = Color.Transparent,
            defaultWindowInsetsPadding = false,
            mode = NavigationBarDisplayMode.entries[navigationBarMode.coerceIn(0, 2)],
        ) {
            items.forEachIndexed { index, item ->
                NavigationBarItem(
                    selected = selectedIndex == index,
                    onClick = { onSelect(index) },
                    icon = item.icon,
                    label = item.label,
                    badge = if (item.showBadge) badge else null,
                )
            }
        }
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) { detectTapGestures {} }
                .windowInsetsPadding(navigationBarBottomInsets().only(WindowInsetsSides.Bottom)),
        )
    }
}

@Composable
private fun FloatingCapsuleBottomBar(
    items: List<BottomNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    badge: @Composable () -> Unit,
    backdrop: BarBackdrop?,
    floatingPosition: Int,
    modifier: Modifier = Modifier,
) {
    val container = MiuixTheme.colorScheme.surfaceContainer
    val count = items.size.coerceAtLeast(1)
    val spacing = FloatingNavigationBarDefaults.ItemSpacing * (count - 1)
    val preferredItemWidth = FloatingNavigationBarDefaults.IconSize + FloatingNavigationBarDefaults.IconPadding * 2
    CapsuleNavigationBar(
        preferredWidth = preferredItemWidth * count + spacing + FloatingNavigationBarDefaults.HorizontalPadding * 2,
        modifier = modifier,
        horizontalAlignment = when (floatingPosition) {
            1 -> Alignment.Start
            2 -> Alignment.End
            else -> Alignment.CenterHorizontally
        },
    ) { capsuleModifier, width ->
        val itemWidth = ((width - FloatingNavigationBarDefaults.HorizontalPadding * 2 - spacing) / count)
            .coerceAtLeast(0.dp)
        FloatingNavigationBar(
            color = if (backdrop != null) Color.Transparent else container,
            modifier = capsuleModifier.then(
                if (backdrop != null) {
                    Modifier.barBlur(backdrop, RoundedCornerShape(FloatingToolbarDefaults.CornerRadius))
                } else {
                    Modifier
                },
            ),
            defaultWindowInsetsPadding = false,
        ) {
            items.forEachIndexed { index, item ->
                FloatingNavigationBarItem(
                    selected = selectedIndex == index,
                    onClick = { onSelect(index) },
                    icon = item.icon,
                    label = item.label,
                    modifier = Modifier.width(itemWidth),
                    badge = if (item.showBadge) badge else null,
                )
            }
        }
    }
}

@Composable
private fun Os4BottomBar(
    items: List<BottomNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    badge: @Composable () -> Unit,
    backdrop: BarBackdrop?,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current
    val container = colors.surfaceContainer
    val descriptions = items.map { item -> if (item.showBadge) "${item.label}，有新提示" else item.label }
    val navigationItems = remember(items, descriptions, badge) {
        items.mapIndexed { index, item ->
            GlassNavigationItem(
                icon = item.icon,
                label = item.label,
                contentDescription = descriptions[index],
                badge = if (item.showBadge) badge else null,
            )
        }
    }
    val labelSize = with(density) {
        if (density.fontScale >= 1.6f) GlassNavigationBarDefaults.LargeLabelSize.toSp()
        else GlassNavigationBarDefaults.LabelSize.toSp()
    }
    CapsuleNavigationBar(
        preferredWidth = capsuleNavigationBarWidth(
            labels = items.map { it.label },
            labelStyle = MiuixTheme.textStyles.footnote2.copy(fontSize = labelSize),
            minItemWidth = 72.dp,
            itemHorizontalPadding = GlassNavigationBarDefaults.IndicatorOverhang + 8.dp,
            horizontalPadding = GlassNavigationBarDefaults.ContentPaddingHorizontal,
        ),
        modifier = modifier,
    ) { capsuleModifier, _ ->
        MiuixTheme(colors = colors.copy(surfaceContainer = container.copy(alpha = 1f))) {
            GlassNavigationBar(
                items = navigationItems,
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                backdrop = backdrop?.rawBackdrop,
                modifier = capsuleModifier,
                defaultWindowInsetsPadding = false,
                stroke = if (backdrop != null) GlassNavigationBarDefaults.stroke() else null,
                shadow = if (backdrop != null) GlassShadows.Float else null,
            )
        }
    }
}

@Composable
private fun LiquidGlassBottomBarHost(
    items: List<BottomNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    badge: @Composable () -> Unit,
    backdrop: BarBackdrop?,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val isLight = colors.background.luminance() >= 0.5f
    val container = colors.surfaceContainer
    val labelStyle = MiuixTheme.textStyles.main.copy(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        textAlign = TextAlign.Center,
    )
    // 仅支持 RuntimeShader 的设备启用真实液态玻璃折射；其余设备由组件自身降级为容器色 + 指示器胶囊
    val liquidBackdrop = backdrop?.rawBackdrop?.takeIf { isMiuixRuntimeShaderAvailable() }
    val gravityAngle = rememberLiquidGlassGravityAngle(liquidBackdrop)
    val liquidContainerColor = if (liquidBackdrop != null) container.copy(alpha = 0.32f) else container
    val count = items.size.coerceAtLeast(1)
    val preferredBarWidth = capsuleNavigationBarWidth(
        labels = items.map { it.label },
        labelStyle = labelStyle,
        minItemWidth = 76.dp,
        itemHorizontalPadding = 12.dp,
        horizontalPadding = LiquidGlassBottomBarDefaults.ContentPadding,
    )

    fun measureContentHeight(navigationWidth: Dp): Dp {
        val labelWidthPx = with(density) {
            ((navigationWidth.roundToPx() - LiquidGlassBottomBarDefaults.ContentPadding.roundToPx() * 2) / count -
                6.dp.roundToPx() * 2).coerceAtLeast(1)
        }
        val labelHeightPx = items.maxOfOrNull { item ->
            measurer.measure(
                text = item.label,
                style = labelStyle,
                constraints = Constraints(maxWidth = labelWidthPx),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            ).size.height
        } ?: 0
        return with(density) {
            maxOf(
                LiquidGlassBottomBarDefaults.MinContentHeight,
                28.dp + 1.dp + labelHeightPx.toDp() + 8.dp,
            )
        }
    }

    CapsuleNavigationBar(preferredWidth = preferredBarWidth, modifier = modifier) { capsuleModifier, width ->
        val contentHeight = remember(width, preferredBarWidth, items, labelStyle, density, measurer) {
            var height = measureContentHeight(preferredBarWidth)
            // 标签换行会改变内容高度：在最多两行的上限内收敛到稳定值，不跨帧回写测量状态
            while (true) {
                val measuredHeight = measureContentHeight(width)
                if (measuredHeight <= height) break
                height = measuredHeight
            }
            height
        }
        LiquidGlassBottomBar(
            modifier = capsuleModifier,
            selectedIndex = { selectedIndex },
            onSelected = onSelect,
            backdrop = liquidBackdrop,
            tabsCount = items.size,
            accentColor = colors.primary,
            containerColor = liquidContainerColor,
            contentColor = colors.onSurface,
            isInLightTheme = isLight,
            contentHeight = contentHeight,
            gravityAngle = gravityAngle,
        ) {
            items.forEachIndexed { index, item ->
                LiquidGlassBottomBarItem(
                    index = index,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .semantics {
                            contentDescription = if (item.showBadge) "${item.label}，有新提示" else item.label
                        },
                ) {
                    BadgedBox(
                        badge = { if (item.showBadge) badge() },
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = LocalContentColor.current,
                        )
                    }
                    Text(
                        text = item.label,
                        style = labelStyle,
                        color = LocalContentColor.current,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
