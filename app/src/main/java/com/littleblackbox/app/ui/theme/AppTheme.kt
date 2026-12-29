package com.littleblackbox.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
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

@Composable
fun AppTheme(themeMode: Int, content: @Composable () -> Unit) {
    val colors = if (isAppDark(themeMode)) darkColorScheme() else lightColorScheme()
    MiuixTheme(colors = colors, content = content)
}
