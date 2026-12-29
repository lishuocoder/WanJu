package com.littleblackbox.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/** 主题模式：0 跟随系统，1 浅色，2 深色。 */
@Composable
fun isAppDark(themeMode: Int): Boolean = when (themeMode) {
    1 -> false
    2 -> true
    else -> isSystemInDarkTheme()
}

/** 从 Compose 的 Context（可能是 ContextThemeWrapper 等包装）向上找到宿主 Activity。 */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun AppTheme(themeMode: Int, content: @Composable () -> Unit) {
    val dark = isAppDark(themeMode)
    val colors = if (dark) darkColorScheme() else lightColorScheme()
    val view = LocalView.current
    // 沉浸式状态栏 / 导航栏：窗口已由 MainActivity 的 enableEdgeToEdge 设为透明、内容延伸到系统栏下方；
    // 这里按当前主题动态切换系统栏图标明暗（浅色主题深色图标、深色主题浅色图标），手动切换主题时同步更新。
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    MiuixTheme(colors = colors, content = content)
}

/**
 * 在组合期间临时覆盖状态栏图标的明暗（例如全屏黑底视频播放时强制白色图标），
 * 离开组合时恢复为进入前的值（由 [AppTheme] 按当前主题设置）。
 * [darkIcons] 为 true 表示状态栏底下是浅色背景、用深色图标；false 表示深色背景、用浅色（白色）图标。
 */
@Composable
fun ForceStatusBarIcons(darkIcons: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view, darkIcons) {
            val window = view.context.findActivity()?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            val previous = controller?.isAppearanceLightStatusBars
            if (controller != null) controller.isAppearanceLightStatusBars = darkIcons
            onDispose {
                if (controller != null && previous != null) {
                    controller.isAppearanceLightStatusBars = previous
                }
            }
        }
    }
}
