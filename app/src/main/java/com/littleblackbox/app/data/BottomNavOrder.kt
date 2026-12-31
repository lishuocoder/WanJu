package com.littleblackbox.app.data

/**
 * 底部导航栏的页面顺序（底栏排序功能）。
 *
 * 每个主页面都用稳定的页面 ID 标识，底栏显示与页面切换只按这里保存的顺序取页面：
 * 调整顺序后当前正在显示的页面、各页面已加载的数据与滚动位置都不会变，只是它们在底栏上的位置换了。
 */
object BottomNavOrder {
    const val HOME = 0
    const val HOT = 1
    const val SEARCH = 2
    const val PROFILE = 3

    /** 默认顺序：首页 / 热榜 / 搜索 / 我的。 */
    val default: List<Int> = listOf(HOME, HOT, SEARCH, PROFILE)

    /**
     * 规范化顺序：去掉未知页面与重复项，缺失的页面按默认顺序补在末尾，
     * 保证结果固定包含全部 4 个页面且互不重复。
     */
    fun normalize(order: List<Int>): List<Int> = (order.filter { it in default } + default).distinct()

    /** 把位置 [from] 的页面移动到位置 [to]（0 起始位置索引），越界或原地不动时原样返回。 */
    fun move(order: List<Int>, from: Int, to: Int): List<Int> {
        val current = normalize(order)
        if (from !in current.indices || to !in current.indices || from == to) return current
        return current.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** 序列化为 SharedPreferences 字符串，例如 "0,2,1,3"。 */
    fun encode(order: List<Int>): String = normalize(order).joinToString(",")

    /** 解析存储字符串；空串或无法解析的内容回退为默认顺序，再补全缺失页面。 */
    fun decode(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return default
        val parsed = raw.split(',').mapNotNull { it.trim().toIntOrNull() }
        return normalize(parsed)
    }

    /** 页面 ID 在底栏顺序中的位置（找不到时回退到 0）。 */
    fun indexOf(order: List<Int>, pageId: Int): Int = normalize(order).indexOf(pageId).coerceAtLeast(0)
}
