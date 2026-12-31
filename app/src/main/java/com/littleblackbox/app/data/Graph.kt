package com.littleblackbox.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.File

/** 全局依赖容器：应用启动时初始化一次。 */
object Graph {
    lateinit var session: SessionStore
        private set
    lateinit var repo: XhhRepository
        private set
    lateinit var ui: UiSettingsStore
        private set
    lateinit var searchHistory: SearchHistoryStore
        private set
    lateinit var browseHistory: BrowseHistoryStore
        private set
    lateinit var riskNotice: RiskNoticeStore
        private set
    lateinit var wishlist: WishlistStore
        private set

    /** 收藏变更版本号：收藏 / 取消收藏成功后递增，「我的」页收藏数等据此重新加载。 */
    var favVersion by mutableIntStateOf(0)
        private set

    fun notifyFavourChanged() {
        favVersion++
    }

    /** 草稿变更版本号：保存 / 发布草稿后递增，草稿箱列表据此重新加载。 */
    var draftsVersion by mutableIntStateOf(0)
        private set

    fun notifyDraftsChanged() {
        draftsVersion++
    }

    fun init(context: Context) {
        if (::session.isInitialized) return
        val store = SessionStore(context)
        session = store
        val cache = ResponseCache(File(context.applicationContext.cacheDir, "xhh_responses"))
        repo = XhhRepository(XhhClient(store, cache), store)
        ui = UiSettingsStore(context)
        searchHistory = SearchHistoryStore(context)
        browseHistory = BrowseHistoryStore(context)
        riskNotice = RiskNoticeStore(context)
        wishlist = WishlistStore(context)
    }
}
