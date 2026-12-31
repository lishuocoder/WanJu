package com.littleblackbox.app.ui.pages

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.BackIconButton
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.nonTopWindowInsets
import com.littleblackbox.app.ui.components.normalizeWebUrl
import com.littleblackbox.app.ui.components.rememberToaster
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.OpenWithOtherApp
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val APP_SCHEME_REGEX = Regex("""(?i)^\s*[a-z][a-z0-9+.\-]*://""")

/**
 * 判断网页 JS 弹窗内容是否是「唤起 App」的协议地址（如 heybox://、weixin://）：
 * 一些官方 H5 页面会 alert / prompt 出协议地址引导用户打开客户端，在应用内网页里属于噪音，直接忽略。
 * 同时检查 prompt 的默认值（官方页面常把协议地址放在输入框的默认值里）。
 */
internal fun isAppSchemeInvocation(message: String?, defaultValue: String? = null): Boolean =
    isAppSchemeText(message) || isAppSchemeText(defaultValue)

private fun isAppSchemeText(raw: String?): Boolean {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty() || !APP_SCHEME_REGEX.containsMatchIn(text)) return false
    return !text.startsWith("http://", ignoreCase = true) && !text.startsWith("https://", ignoreCase = true)
}

/**
 * 应用内网页页：用系统 WebView 直接展示外部链接（官方消息、帖子正文 / 评论里的链接、GitHub 仓库等），
 * 不离开应用跳系统浏览器。
 * - 顶栏：返回、网页标题、刷新、用系统浏览器打开；
 * - 加载中顶部显示细进度条，加载失败显示错误覆盖层（可重新加载 / 继续查看 / 用浏览器打开）；
 * - 系统返回键先在网页历史里后退，退无可退再关闭页面；顶栏返回键直接关闭页面；
 * - 非 http(s) 协议（如 heybox://、weixin://、tel:）交给系统其他应用处理；下载链接同样转给系统浏览器；
 * - 页面销毁时释放 WebView，应用退到后台时暂停 WebView。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebPage(url: String, title: String, navigator: AppNavigator) {
    val context = LocalContext.current
    val toast = rememberToaster()
    val colors = MiuixTheme.colorScheme
    val targetUrl = remember(url) { normalizeWebUrl(url) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageTitle by remember(targetUrl) { mutableStateOf(title) }
    var progress by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun openWithSystem(link: String) {
        val opened = runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
        }.isSuccess
        if (!opened) toast("未找到可打开该链接的应用")
    }

    // 系统返回键：网页能后退时先在网页历史里后退，否则交给外层回退栈关闭页面
    BackHandler(enabled = canGoBack) {
        webView?.takeIf { it.canGoBack() }?.goBack()
    }

    // 应用退到后台时暂停 WebView（页面里的视频 / 动画不再继续运行），回到前台恢复
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webView?.onPause()
                Lifecycle.Event.ON_RESUME -> webView?.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val fallbackTitle = targetUrl.substringAfter("://").substringBefore('/').ifBlank { "网页" }
    val displayTitle = pageTitle.ifBlank { fallbackTitle }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column(Modifier.fillMaxWidth().background(colors.surface)) {
                SmallTopAppBar(
                    title = displayTitle,
                    navigationIcon = { BackIconButton { navigator.pop() } },
                    actions = {
                        IconButton(
                            onClick = {
                                errorMessage = null
                                loading = true
                                webView?.let { view ->
                                    if (view.url.isNullOrBlank()) view.loadUrl(targetUrl) else view.reload()
                                }
                            },
                            minWidth = 44.dp,
                            minHeight = 44.dp,
                        ) {
                            MiuixIcon(MiuixIcons.Symbol.Refresh, "刷新网页", Modifier.size(22.dp))
                        }
                        IconButton(
                            onClick = { openWithSystem(webView?.url ?: targetUrl) },
                            minWidth = 44.dp,
                            minHeight = 44.dp,
                        ) {
                            MiuixIcon(MiuixIcons.Symbol.OpenWithOtherApp, "用浏览器打开", Modifier.size(22.dp))
                        }
                    },
                )
                // 顶部细进度条：加载中按进度铺主题色，加载完成隐藏
                if (loading && targetUrl.isNotBlank()) {
                    Box(Modifier.fillMaxWidth().height(2.dp).background(colors.dividerLine)) {
                        Box(
                            Modifier
                                .fillMaxWidth((progress.coerceIn(0, 100) / 100f).coerceAtLeast(0.04f))
                                .height(2.dp)
                                .background(colors.primary),
                        )
                    }
                }
            }
        },
        contentWindowInsets = nonTopWindowInsets(),
        containerColor = colors.surface,
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            if (targetUrl.isBlank()) {
                EmptyView("链接地址无效，无法打开")
            } else {
                key(targetUrl) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.setSupportZoom(true)
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.mediaPlaybackRequiresUserGesture = true
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView,
                                        request: WebResourceRequest,
                                    ): Boolean {
                                        val next = request.url
                                        val scheme = next.scheme?.lowercase()
                                        if (scheme == "http" || scheme == "https" || scheme == "about") return false
                                        // 官方 H5 页面常会尝试跳 heybox:// 唤起官方客户端，本应用内直接忽略
                                        if (scheme == "heybox") return true
                                        // 其他非网页协议（weixin://、tel: 等）交给系统其他应用
                                        openWithSystem(next.toString())
                                        return true
                                    }

                                    override fun onPageStarted(view: WebView, pageUrl: String?, favicon: Bitmap?) {
                                        loading = true
                                        errorMessage = null
                                        progress = progress.coerceAtLeast(5)
                                        canGoBack = view.canGoBack()
                                    }

                                    override fun onPageFinished(view: WebView, pageUrl: String?) {
                                        loading = false
                                        progress = 100
                                        canGoBack = view.canGoBack()
                                    }

                                    override fun onReceivedError(
                                        view: WebView,
                                        request: WebResourceRequest,
                                        error: WebResourceError,
                                    ) {
                                        if (request.isForMainFrame) {
                                            loading = false
                                            errorMessage = "网页加载失败（${error.description}）"
                                        }
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView,
                                        request: WebResourceRequest,
                                        errorResponse: WebResourceResponse,
                                    ) {
                                        if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                                            loading = false
                                            errorMessage = "网页加载失败（HTTP ${errorResponse.statusCode}）"
                                        }
                                    }
                                }

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView, newProgress: Int) {
                                        progress = newProgress
                                        if (newProgress >= 100) loading = false
                                    }

                                    override fun onReceivedTitle(view: WebView, newTitle: String?) {
                                        if (!newTitle.isNullOrBlank()) pageTitle = newTitle
                                    }

                                    // 网页 alert / confirm / prompt 出「唤起 App」协议地址时静默忽略，其余弹窗按系统默认展示
                                    override fun onJsAlert(
                                        view: WebView,
                                        url: String?,
                                        message: String?,
                                        result: android.webkit.JsResult,
                                    ): Boolean {
                                        if (isAppSchemeInvocation(message)) {
                                            result.cancel()
                                            return true
                                        }
                                        return super.onJsAlert(view, url, message, result)
                                    }

                                    override fun onJsConfirm(
                                        view: WebView,
                                        url: String?,
                                        message: String?,
                                        result: android.webkit.JsResult,
                                    ): Boolean {
                                        if (isAppSchemeInvocation(message)) {
                                            result.cancel()
                                            return true
                                        }
                                        return super.onJsConfirm(view, url, message, result)
                                    }

                                    override fun onJsPrompt(
                                        view: WebView,
                                        url: String?,
                                        message: String?,
                                        defaultValue: String?,
                                        result: android.webkit.JsPromptResult,
                                    ): Boolean {
                                        if (isAppSchemeInvocation(message, defaultValue)) {
                                            result.cancel()
                                            return true
                                        }
                                        return super.onJsPrompt(view, url, message, defaultValue, result)
                                    }
                                }

                                // 网页里的下载链接（如更新安装包）交给系统浏览器下载，WebView 自身不处理下载
                                setDownloadListener { downloadUrl, _, _, _, _ ->
                                    openWithSystem(downloadUrl)
                                }
                                tag = targetUrl
                                loadUrl(targetUrl)
                                webView = this
                            }
                        },
                        update = { view ->
                            if (view.tag != targetUrl) {
                                view.tag = targetUrl
                                loading = true
                                errorMessage = null
                                view.loadUrl(targetUrl)
                            }
                        },
                        onRelease = { view ->
                            view.stopLoading()
                            (view.parent as? ViewGroup)?.removeView(view)
                            view.destroy()
                            if (webView === view) webView = null
                        },
                    )
                }

                val error = errorMessage
                if (error != null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceContainer)
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "网页打开失败",
                            style = MiuixTheme.textStyles.title3,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = error,
                            style = MiuixTheme.textStyles.body2,
                            color = colors.onBackgroundVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        PrimaryButton(
                            text = "重新加载",
                            onClick = {
                                errorMessage = null
                                loading = true
                                webView?.let { view ->
                                    if (view.url.isNullOrBlank()) view.loadUrl(targetUrl) else view.reload()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ActionTextButton(
                                text = "用浏览器打开",
                                onClick = { openWithSystem(webView?.url ?: targetUrl) },
                                modifier = Modifier.weight(1f),
                            )
                            ActionTextButton(
                                text = "继续查看",
                                onClick = { errorMessage = null },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}
