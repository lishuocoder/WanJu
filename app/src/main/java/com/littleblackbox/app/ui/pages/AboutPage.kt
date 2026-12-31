package com.littleblackbox.app.ui.pages

import android.widget.ImageView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.littleblackbox.app.BuildConfig
import com.littleblackbox.app.R
import com.littleblackbox.app.data.AppRelease
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.UpdateChecker
import com.littleblackbox.app.data.compareVersions
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.UpdateAvailableDialog
import com.littleblackbox.app.ui.components.rememberToaster
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「关于玩聚」页（设置 → 关于玩聚）：
 * 顶部展示应用图标、名称与版本号；下方依次是更新（手动检查更新、启动时自动检查更新开关、更新日志）、
 * 项目（GitHub 仓库、版本发布、开源许可）与免责声明。
 * 原先放在「我的」页的 GitHub 仓库 / 检查更新 / 更新日志与版本信息统一收在这里。
 */
@Composable
fun AboutPage(navigator: AppNavigator) {
    val uiStore = Graph.ui
    val s = uiStore.state
    val toast = rememberToaster()
    val scope = rememberCoroutineScope()
    val bottomInset = LocalBottomContentInset.current
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateRelease by remember { mutableStateOf<AppRelease?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showDisclaimer by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }

    // 外部链接直接在应用内网页页查看
    fun openLink(url: String, title: String = "") {
        navigator.push(Screen.Web(url, title))
    }

    fun checkUpdate() {
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            try {
                val release = UpdateChecker.latestRelease()
                when {
                    release == null -> toast("暂未发布可用的正式版本")
                    compareVersions(BuildConfig.VERSION_NAME, release.versionName) < 0 -> {
                        updateRelease = release
                        showUpdateDialog = true
                    }
                    else -> toast("当前已是最新版本 v${BuildConfig.VERSION_NAME}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast("检查更新失败，请检查网络后重试")
            } finally {
                checkingUpdate = false
            }
        }
    }

    SubPageScaffold(title = "关于", onBack = { navigator.pop() }) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(top = 8.dp, bottom = 24.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 头部：应用图标 + 名称 + 版本号
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AndroidView(
                    modifier = Modifier.size(84.dp).clip(RoundedCornerShape(22.dp)),
                    factory = { context ->
                        ImageView(context).apply {
                            setImageResource(R.mipmap.ic_launcher)
                            scaleType = ImageView.ScaleType.CENTER_CROP
                        }
                    },
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "玩聚",
                    style = MiuixTheme.textStyles.title1,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "基于 miuix 的第三方小黑盒社区客户端",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    textAlign = TextAlign.Center,
                )
            }

            // ---------------- 更新 ----------------
            SectionTitle("更新")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    ArrowPreference(
                        title = "检查更新",
                        summary = if (checkingUpdate) {
                            "正在检查 GitHub Releases…"
                        } else {
                            "当前版本 v${BuildConfig.VERSION_NAME}，发现新版本可跳转 Releases 下载"
                        },
                        onClick = { checkUpdate() },
                    )
                    ItemDivider()
                    SwitchPreference(
                        checked = s.autoCheckUpdate,
                        onCheckedChange = { v -> uiStore.update { it.copy(autoCheckUpdate = v) } },
                        title = "启动时自动检查更新",
                        summary = "打开应用时自动检查 GitHub 最新版本，有新版本弹窗提示；关闭后仍可在这里手动检查",
                    )
                    ItemDivider()
                    ArrowPreference(
                        title = "更新日志",
                        summary = "查看当前版本与历史版本的更新内容",
                        onClick = { navigator.push(Screen.Changelog) },
                    )
                }
            }

            // ---------------- 项目 ----------------
            SectionTitle("项目")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    ArrowPreference(
                        title = "GitHub 仓库",
                        summary = UpdateChecker.REPOSITORY_URL,
                        onClick = { openLink(UpdateChecker.REPOSITORY_URL, "GitHub 仓库") },
                    )
                    ItemDivider()
                    ArrowPreference(
                        title = "版本发布",
                        summary = "在 GitHub Releases 查看所有版本与安装包",
                        onClick = { openLink(UpdateChecker.RELEASES_URL, "版本发布") },
                    )
                    ItemDivider()
                    ArrowPreference(
                        title = "开源许可",
                        summary = "miuix、c001apk 等第三方开源组件说明",
                        onClick = { showLicenses = true },
                    )
                }
            }

            // ---------------- 其他 ----------------
            SectionTitle("其他")
            Card(modifier = Modifier.fillMaxWidth()) {
                ArrowPreference(
                    title = "免责声明",
                    summary = "仅用于学习交流，与小黑盒官方无关",
                    onClick = { showDisclaimer = true },
                )
            }

            Text(
                text = "本应用为第三方学习项目，与小黑盒官方无关",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        }
    }

    if (showDisclaimer) {
        OverlayDialog(
            show = showDisclaimer,
            title = "免责声明",
            summary = "本应用是非官方的第三方学习项目，与小黑盒官方没有任何关联。\n\n" +
                "应用内展示的内容均来自小黑盒公开网页端接口，版权归原作者与平台所有。本项目不提供任何内容存储、修改或分发服务，也不鼓励任何形式的滥用。\n\n" +
                "请勿将本应用用于商业用途；因使用本应用产生的一切后果由使用者自行承担。",
            onDismissRequest = { showDisclaimer = false },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                ActionTextButton(
                    text = "我知道了",
                    onClick = { showDisclaimer = false },
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                )
            }
        }
    }

    if (showLicenses) {
        OverlayDialog(
            show = showLicenses,
            title = "开源许可",
            summary = "玩聚使用了以下开源项目与参考实现：\n\n" +
                "· miuix（Apache-2.0）：界面组件、图标、模糊与液态玻璃材质\n" +
                "· c001apk（AGPL-3.0）：底栏样式、底栏排序与一镜到底转场的参考实现\n" +
                "· AndroidLiquidGlass（Apache-2.0）：液态玻璃效果上游实现\n" +
                "· OkHttp、kotlinx-serialization、Coil、zxing、Haze（Apache-2.0）\n\n" +
                "完整说明见仓库根目录的 THIRD_PARTY_PORTS.md。",
            onDismissRequest = { showLicenses = false },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                ActionTextButton(
                    text = "我知道了",
                    onClick = { showLicenses = false },
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                )
            }
        }
    }

    val release = updateRelease
    if (showUpdateDialog && release != null) {
        UpdateAvailableDialog(
            release = release,
            currentVersion = BuildConfig.VERSION_NAME,
            onDismiss = { showUpdateDialog = false },
            onDownload = {
                showUpdateDialog = false
                openLink(UpdateChecker.RELEASES_URL, "版本发布")
            },
        )
    }
}
