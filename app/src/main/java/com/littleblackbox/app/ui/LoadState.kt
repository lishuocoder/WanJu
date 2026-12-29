package com.littleblackbox.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException

/** 单次加载的状态：加载中 / 失败 / 成功。 */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Error(val message: String) : LoadState<Nothing>
    data class Ready<T>(val data: T) : LoadState<T>
}

/** [rememberLoad] 的返回值：读取状态 + 手动重试。 */
@Stable
class LoadHandle<T> internal constructor(
    val state: LoadState<T>,
    private val onRetry: () -> Unit,
) {
    fun retry() = onRetry()
}

/**
 * 轻量的一次性加载：key 变化或点击重试时执行 [load]，自动管理加载中/失败/成功状态。
 * 与页面同生命周期，离开页面自动取消。
 */
@Composable
fun <T> rememberLoad(key: Any?, load: suspend () -> T): LoadHandle<T> {
    var attempt by remember(key) { mutableIntStateOf(0) }
    var state by remember(key) { mutableStateOf<LoadState<T>>(LoadState.Loading) }
    val currentLoad by rememberUpdatedState(load)
    LaunchedEffect(key, attempt) {
        state = LoadState.Loading
        state = try {
            LoadState.Ready(currentLoad())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadState.Error(e.message ?: "加载失败")
        }
    }
    return remember(state, attempt) {
        LoadHandle(state) { attempt += 1 }
    }
}
