package com.littleblackbox.app.data

import android.content.Context

/**
 * 新版本「风控使用提醒」弹窗的已读记录。
 *
 * 判定基准是「本次安装」而不是单纯的版本号：只要发生了安装 / 更新（升级、覆盖安装、同版本重新打包安装），
 * 首次进入应用都会弹出提醒；用户确认后记录版本组合与本次安装时间，同一次安装内不再重复弹出。
 * 这样即使发版时只改了 versionCode、或同版本重新打包分发，也不会漏弹。
 */
class RiskNoticeStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("xhh_notice", Context.MODE_PRIVATE)

    /** 当前安装是否需要展示风控提醒弹窗（新安装 / 新版本 / 本次安装尚未确认过）。 */
    fun shouldShow(currentVersionKey: String): Boolean =
        shouldShow(
            lastSeenVersionKey = prefs.getString(KEY_SEEN_RISK_NOTICE_VERSION, null),
            currentVersionKey = currentVersionKey,
            lastSeenInstallTime = prefs.getLong(KEY_SEEN_RISK_NOTICE_INSTALL_TIME, 0L),
            currentInstallTime = installTime(),
        )

    /** 记录当前安装的风控提醒已确认，本次安装不再弹出。 */
    fun markShown(currentVersionKey: String) {
        if (currentVersionKey.isBlank()) return
        prefs.edit()
            .putString(KEY_SEEN_RISK_NOTICE_VERSION, currentVersionKey)
            .putLong(KEY_SEEN_RISK_NOTICE_INSTALL_TIME, installTime())
            .apply()
    }

    /** 本次安装 / 更新的时间戳（覆盖安装、重新安装都会变化）；读取失败返回 0。 */
    private fun installTime(): Long = runCatching {
        @Suppress("DEPRECATION")
        appContext.packageManager.getPackageInfo(appContext.packageName, 0).lastUpdateTime
    }.getOrDefault(0L)

    companion object {
        private const val KEY_SEEN_RISK_NOTICE_VERSION = "seen_risk_notice_version"
        private const val KEY_SEEN_RISK_NOTICE_INSTALL_TIME = "seen_risk_notice_install_time"

        /** 版本组合键：`版本名#版本号`，任一变化都视为新版本；版本名为空时返回空串（此时不弹）。 */
        fun versionKey(versionName: String, versionCode: Long): String {
            val name = versionName.trim()
            if (name.isEmpty()) return ""
            return "$name#$versionCode"
        }

        /**
         * 是否需要弹出风控提醒：
         * - 从未确认过（全新安装 / 清除数据后首次进入）→ 弹；
         * - 版本组合与上次确认的不同（升级到新版本，或只改了 versionCode）→ 弹；
         * - 版本组合相同但本次安装时间与上次确认时不同（同版本重新打包 / 覆盖安装）→ 弹；
         * - 同一次安装内已确认过 → 不弹。
         * 版本键为空（构建配置异常）时不弹，避免扰民。
         */
        fun shouldShow(
            lastSeenVersionKey: String?,
            currentVersionKey: String,
            lastSeenInstallTime: Long,
            currentInstallTime: Long,
        ): Boolean {
            if (currentVersionKey.isBlank()) return false
            if (lastSeenVersionKey.isNullOrBlank()) return true
            if (lastSeenVersionKey != currentVersionKey) return true
            return currentInstallTime > 0L && lastSeenInstallTime != currentInstallTime
        }
    }
}
