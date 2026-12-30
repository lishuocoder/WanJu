package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.QrCode
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.Avatar
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.generateQrBitmap
import com.littleblackbox.app.ui.components.rememberToaster
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 登录页：仅保留扫码登录。
 *
 * 短信验证码登录依赖官方风控令牌（由网页端数美风控 SDK 采集设备指纹后换发），
 * 第三方客户端无法完成，因此界面已隐藏，统一引导用户使用扫码登录。
 */
@Composable
fun LoginPage(navigator: AppNavigator) {
    val session = Graph.session
    val profile = session.profile

    if (profile != null) {
        LoggedInPanel(navigator = navigator)
        return
    }

    SubPageScaffold(title = "登录", onBack = { navigator.pop() }) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp)) {
                QrLoginPanel(navigator = navigator)
            }
        }
    }
}

/** 扫码登录面板：/account/get_qrcode_url/ 获取二维码并本地渲染，每 2 秒轮询 /account/qr_state/。 */
@Composable
private fun QrLoginPanel(navigator: AppNavigator) {
    val repo = Graph.repo
    val toast = rememberToaster()

    var attempt by remember { mutableIntStateOf(0) }
    var qr by remember { mutableStateOf<QrCode?>(null) }
    var status by remember { mutableStateOf("正在获取二维码…") }
    var failed by remember { mutableStateOf(false) }
    var remaining by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        failed = false
        qr = null
        status = "正在获取二维码…"
        remaining = 0
        val code = try {
            repo.getQrCode()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
            status = e.message ?: "获取二维码失败，请检查网络后重试"
            return@LaunchedEffect
        }
        qr = code
        status = "请使用小黑盒 App 扫码登录"
        remaining = code.expireSeconds
        while (true) {
            delay(2000)
            remaining = (remaining - 2).coerceAtLeast(0)
            if (remaining <= 0) {
                status = "二维码已过期，请点击刷新"
                break
            }
            val result = try {
                repo.pollQr(code.qrUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 单次轮询失败不打断流程，继续等待
                continue
            }
            if (result.loggedIn) {
                status = "登录成功，正在同步账号信息…"
                val synced = runCatching { repo.restoreLogin() }.getOrNull()
                toast(if (synced != null) "欢迎回来，${synced.username.ifBlank { "盒友" }}" else "登录成功")
                navigator.pop()
                break
            }
            val err = result.error
            if (err.isNotBlank() && err != "wait" && err != "ok") {
                val lower = err.lowercase()
                if (lower.contains("expire") || err.contains("过期")) {
                    status = "二维码已过期，请点击刷新"
                    break
                }
                status = when {
                    result.errorMsg.isNotBlank() -> result.errorMsg
                    lower.contains("scan") || lower.contains("confirm") -> "已扫码，请在手机上确认登录"
                    else -> "等待扫码…"
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 10.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val bitmap = remember(qr?.qrUrl) {
                    qr?.qrUrl?.let { url -> runCatching { generateQrBitmap(url) }.getOrNull() }
                }
                Box(
                    modifier = Modifier
                        .size(226.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        bitmap != null -> Image(
                            bitmap = bitmap,
                            contentDescription = "小黑盒登录二维码",
                            modifier = Modifier.size(204.dp),
                        )
                        failed -> MiuixIcon(MiuixIcons.Symbol.Info, null, Modifier.size(40.dp), Color(0xFFB0B0B0))
                        else -> InfiniteProgressIndicator(size = 32.dp, color = MiuixTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = status,
                    style = MiuixTheme.textStyles.body1,
                    textAlign = TextAlign.Center,
                )
                if (qr != null && !failed && remaining > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "二维码 ${remaining} 秒后过期",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                ActionTextButton(
                    text = if (failed) "重新获取" else "刷新二维码",
                    onClick = { attempt += 1 },
                    primary = true,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "打开小黑盒 App，点击「我的」页面右上角的扫一扫",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
        )
    }
}

/** 已登录面板：展示当前账号，可返回或退出后重新登录。 */
@Composable
private fun LoggedInPanel(navigator: AppNavigator) {
    val session = Graph.session
    val repo = Graph.repo
    val toast = rememberToaster()
    val scope = rememberCoroutineScope()
    val profile = session.profile

    SubPageScaffold(title = "登录", onBack = { navigator.pop() }) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (profile != null) {
                Avatar(
                    url = profile.avatar,
                    size = 76.dp,
                    contentDescription = profile.username.ifBlank { "用户" } + " 的头像",
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = profile.username.ifBlank { "盒友" },
                    style = MiuixTheme.textStyles.title2,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "当前已登录该账号",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
                Spacer(Modifier.height(20.dp))
            }
            PrimaryButton(text = "返回", onClick = { navigator.pop() })
            Spacer(Modifier.height(10.dp))
            ActionTextButton(
                text = "退出当前账号并重新登录",
                onClick = {
                    scope.launch {
                        repo.logout()
                        toast("已退出登录，请重新登录")
                    }
                },
            )
        }
    }
}
