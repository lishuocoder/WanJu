package com.littleblackbox.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** 一页数据：条目列表、下一页游标、是否还有更多。 */
data class PageResult<T>(val items: List<T>, val nextKey: String?, val hasMore: Boolean)

/**
 * 通用分页列表状态机：负责首次加载、下拉刷新、触底加载更多与错误重试。
 * 不依赖 ViewModel，状态提升到 Composable 中通过 remember 持有。
 */
class PagedList<T>(
    private val keyOf: ((T) -> Any)? = null,
    private val loadPage: suspend (String?) -> PageResult<T>,
) {
    var items by mutableStateOf<List<T>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isRefreshing by mutableStateOf(false)
        private set
    var isLoadingMore by mutableStateOf(false)
        private set
    var hasMore by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var nextKey: String? = null
    private var initialLoaded = false

    private fun accept(incoming: List<T>, replace: Boolean) {
        if (replace) {
            items = incoming
            return
        }
        val keys = keyOf
        if (keys == null) {
            items = items + incoming
            return
        }
        val known = items.mapTo(HashSet()) { keys(it) }
        items = items + incoming.filter { known.add(keys(it)) }
    }

    fun ensureLoaded(scope: CoroutineScope) {
        if (initialLoaded || isLoading) return
        scope.launch { initialLoad() }
    }

    suspend fun initialLoad() {
        if (initialLoaded) return
        initialLoaded = true
        isLoading = true
        error = null
        try {
            val page = loadPage(null)
            accept(page.items, replace = true)
            nextKey = page.nextKey
            hasMore = page.hasMore
        } catch (e: CancellationException) {
            initialLoaded = false
            throw e
        } catch (e: Exception) {
            error = e.message ?: "加载失败"
            hasMore = false
        } finally {
            isLoading = false
        }
    }

    fun refresh(scope: CoroutineScope) {
        if (isRefreshing) return
        scope.launch {
            isRefreshing = true
            error = null
            try {
                val page = loadPage(null)
                accept(page.items, replace = true)
                nextKey = page.nextKey
                hasMore = page.hasMore
                initialLoaded = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "刷新失败"
            } finally {
                isRefreshing = false
            }
        }
    }

    fun loadMore(scope: CoroutineScope) {
        if (isLoadingMore || isLoading || isRefreshing || !hasMore) return
        scope.launch {
            isLoadingMore = true
            error = null
            val currentKey = nextKey
            try {
                val page = loadPage(currentKey)
                accept(page.items, replace = false)
                nextKey = page.nextKey
                hasMore = page.hasMore
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "加载更多失败"
            } finally {
                isLoadingMore = false
            }
        }
    }

    fun retry(scope: CoroutineScope) {
        if (items.isEmpty()) {
            initialLoaded = false
            ensureLoaded(scope)
        } else {
            refresh(scope)
        }
    }
}
