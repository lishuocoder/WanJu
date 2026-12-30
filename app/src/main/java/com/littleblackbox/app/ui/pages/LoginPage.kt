package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.QrCode
import com.littleblackbox.app.data.XhhException
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.AppTabRow
import com.littleblackbox.app.ui.components.Avatar
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.generateQrBitmap
import com.littleblackbox.app.ui.components.rememberToaster
import com.littleblackbox.app.ui.components.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 短信验证码登录开关（界面保留、控件禁用）。
 *
 * 关闭原因：/account/get_login_code/ 依赖官方风控令牌 x_xhh_tokenid，该令牌由网页端数美风控 SDK
 * （static.portal101.cn fp.min.js）采集设备指纹后经 /rc/box_data/callback 换发，无法在第三方客户端本地伪造。
 * 缺少有效令牌时服务端不会下发短信，只会返回 show_captcha（或对无效令牌返回「手机号状态异常」）。
 * 因此验证码登录在第三方客户端中无法真正完成，统一引导用户改用扫码登录。
 */
private const val SmsLoginEnabled = false

/** 常用国家/地区区号（名称 to 区号）。 */
private val AreaCodes = listOf(
    "中国大陆" to "+86",
    "中国香港" to "+852",
    "中国澳门" to "+853",
    "中国台湾" to "+886",
    "美国 / 加拿大" to "+1",
    "日本" to "+81",
    "韩国" to "+82",
    "新加坡" to "+65",
    "英国" to "+44",
    "澳大利亚" to "+61",
)

/**
 * 登录页：两个 Tab
 * 1. 验证码登录：/account/get_login_code/ 发送短信（phone_num = RSA(区号+手机号)）；
 *    /account/login_code/ 校验（phone_num 在查询串、code 在表单体），成功后写入 pkey 等 Cookie；
 * 2. 扫码登录：/account/get_qrcode_url/ 获取二维码链接并本地渲染，每 2 秒轮询 /account/qr_state/。
 */
@Composable
fun LoginPage(navigator: AppNavigator) {
    val session = Graph.session
    val profile = session.profile
    var tab by rememberSaveable { mutableIntStateOf(0) }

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
            AppTabRow(
                tabs = listOf("验证码登录", "扫码登录"),
                selectedTabIndex = tab,
                onTabSelected = { tab = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
            )
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (tab == 0) {
                    SmsLoginPanel(navigator = navigator, onSwitchToQr = { tab = 1 })
                } else {
                    QrLoginPanel(navigator = navigator)
                }
            }
        }
    }
}

/** 输入长度限制：超过 [max] 个字符时回退本次修改。 */
private fun maxLengthTransformation(max: Int) = InputTransformation {
    if (length > max) revertAllChanges()
}

/** 手机验证码登录面板。 */
@Composable
private fun SmsLoginPanel(navigator: AppNavigator, onSwitchToQr: () -> Unit) {
    val repo = Graph.repo
    val toast = rememberToaster()
    val scope = rememberCoroutineScope()
    val phoneState = rememberTextFieldState()
    val codeState = rememberTextFieldState()
    val phoneInput = remember { maxLengthTransformation(15) }
    val codeInput = remember { maxLengthTransformation(8) }

    var areaCode by rememberSaveable { mutableStateOf("+86") }
    var showAreaDialog by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var loggingIn by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(0) }
    var hint by remember { mutableStateOf("") }
    // 发送验证码命中官方人机验证时置位，用于展示「改用扫码登录」入口
    var needsQrFallback by remember { mutableStateOf(false) }

    // 发送成功后的倒计时（每过 1 秒减 1，到 0 自动停止）
    LaunchedEffect(countdown) {
        if (countdown > 0) {
            delay(1000)
            countdown -= 1
        }
    }

    val phone = phoneState.text.toString().trim()
    val code = codeState.text.toString().trim()
    val phoneValid = when (areaCode) {
        "+86" -> phone.length == 11 && phone.all { it.isDigit() }
        else -> phone.length in 5..15 && phone.all { it.isDigit() }
    }
    val canSend = phoneValid && countdown == 0 && !sending && !loggingIn
    val canLogin = phoneValid && code.length in 4..8 && code.all { it.isDigit() } && !loggingIn && !sending

    fun sendCode() {
        if (!canSend) {
            if (!phoneValid) hint = "请输入正确的手机号"
            return
        }
        scope.launch {
            sending = true
            try {
                val result = repo.sendSmsCode(phone, areaCode)
                countdown = result.remainSeconds.coerceIn(1, 600)
                hint = if (result.notRegister) {
                    "验证码已发送，该手机号尚未注册小黑盒"
                } else {
                    "验证码已发送，请注意查收短信"
                }
                toast("验证码已发送")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                hint = e.userMessage()
                needsQrFallback = e is XhhException && e.kind == XhhException.Kind.CAPTCHA
                toast(hint)
            } finally {
                sending = false
            }
        }
    }
    fun submit() {
        if (!canLogin) {
            hint = when {
                !phoneValid -> "请输入正确的手机号"
                code.isEmpty() -> "请输入短信验证码"
                else -> "验证码格式不正确"
            }
            return
        }
        scope.launch {
            loggingIn = true
            try {
                val logged = repo.loginByCode(phone, code, areaCode)
                toast("欢迎回来，${logged.username.ifBlank { "盒友" }}")
                navigator.pop()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                hint = e.userMessage()
                toast(hint)
            } finally {
                loggingIn = false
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "手机号验证码登录",
                    style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "使用小黑盒绑定的手机号接收短信验证码登录",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
                if (!SmsLoginEnabled) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "短信验证码登录需要通过官方人机验证，第三方客户端暂不支持；请切换到「扫码登录」，用小黑盒 App 扫码登录。",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                    }
                }

                // 手机号：区号选择 + 号码输入
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                            .clickable(enabled = SmsLoginEnabled) { showAreaDialog = true }
                            .padding(start = 12.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = areaCode,
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        MiuixIcon(
                            MiuixIcons.Symbol.ChevronForward,
                            "选择国家或地区区号",
                            Modifier.size(14.dp),
                            MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TextField(
                        state = phoneState,
                        modifier = Modifier.weight(1f),
                        label = "手机号",
                        useLabelAsPlaceholder = true,
                        enabled = SmsLoginEnabled && !loggingIn,
                        inputTransformation = phoneInput,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    )
                }

                // 验证码：输入框 + 获取验证码
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextField(
                        state = codeState,
                        modifier = Modifier.weight(1f),
                        label = "短信验证码",
                        useLabelAsPlaceholder = true,
                        enabled = SmsLoginEnabled && !loggingIn,
                        inputTransformation = codeInput,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Spacer(Modifier.width(4.dp))
                    ActionTextButton(
                        text = when {
                            countdown > 0 -> "${countdown}s 后重发"
                            sending -> "发送中…"
                            else -> "获取验证码"
                        },
                        onClick = { sendCode() },
                        enabled = SmsLoginEnabled && canSend,
                        minWidth = 0.dp,
                    )
                }

                if (hint.isNotBlank()) {
                    Text(
                        text = hint,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                    )
                }

                // 发送验证码命中官方人机验证时，给出可直接切换到扫码登录的入口
                if (needsQrFallback) {
                    ActionTextButton(
                        text = "改用扫码登录",
                        onClick = {
                            needsQrFallback = false
                            onSwitchToQr()
                        },
                        primary = true,
                    )
                }

                Spacer(Modifier.height(2.dp))
                PrimaryButton(
                    text = when {
                        !SmsLoginEnabled -> "暂未开放"
                        loggingIn -> "正在登录…"
                        else -> "登录"
                    },
                    onClick = { submit() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = SmsLoginEnabled && canLogin,
                    minHeight = 50.dp,
                    loading = loggingIn,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "登录凭据仅保存在本机，不会上传到任何第三方服务器。\n本应用为第三方学习项目，与小黑盒官方无关。",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
            textAlign = TextAlign.Center,
        )
    }

    if (showAreaDialog) {
        OverlayDialog(
            show = showAreaDialog,
            title = "选择国家 / 地区",
            summary = "区号将与手机号一起加密后提交给小黑盒",
            onDismissRequest = { showAreaDialog = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp),
            ) {
                AreaCodes.forEach { (name, code) ->
                    val selected = code == areaCode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                areaCode = code
                                showAreaDialog = false
                            }
                            .padding(horizontal = 10.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = name,
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = code,
                            style = MiuixTheme.textStyles.body1,
                            color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                    }
                }
            }
        }
    }
}

/** 扫码登录面板（逻辑与原扫码登录页一致）。 */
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
