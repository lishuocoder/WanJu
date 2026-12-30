package com.littleblackbox.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * 底部「热榜」Tab 的火焰图标。
 * miuix 图标库没有火焰（Hotspot 是 WiFi 热点，与热榜含义不符），
 * 这里用与实心风格一致的 Material Design whatshot 火焰表达「热门榜单」。
 */
val HotRankIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "HotRank",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = PathParser().parsePathString(HOT_RANK_PATH_DATA).toNodes(),
        fill = SolidColor(Color.Black),
    ).build()
}

private const val HOT_RANK_PATH_DATA =
    "M13.5.67s.74 2.65.74 4.8c0 2.06-1.35 3.73-3.41 3.73-2.07 0-3.63-1.67-3.63-3.73l.03-.36" +
        "C5.21 7.51 4 10.62 4 14c0 4.42 3.58 8 8 8s8-3.58 8-8C20 8.61 17.41 3.8 13.5.67" +
        "M11.71 19c-1.78 0-3.22-1.4-3.22-3.14 0-1.62 1.05-2.76 2.81-3.12 1.77-.36 3.6-1.21 4.62-2.58" +
        ".39 1.29.59 2.65.59 4.04 0 2.65-2.15 4.8-4.8 4.8"
