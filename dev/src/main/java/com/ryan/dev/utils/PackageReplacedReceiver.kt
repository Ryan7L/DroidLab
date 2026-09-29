package com.ryan.dev.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 监听 [Intent.ACTION_MY_PACKAGE_REPLACED] — 覆盖安装完成后校正桌面图标。
 *
 * ### 为什么需要它
 * 换肤功能通过 [android.content.pm.PackageManager.setComponentEnabledSetting] 启停多个
 * activity-alias 实现桌面图标切换。覆盖安装后，不同 OEM 桌面对组件启停状态的保留
 * 行为不一致，统一在安装完成时校正一次更可靠。
 *
 * ### 为什么必须静态注册
 * [Intent.ACTION_MY_PACKAGE_REPLACED] 是后台执行限制豁免的少数隐式广播之一，
 * 即使 App 进程未存活，系统也会拉起进程投递。但此能力仅对静态注册的 Receiver 生效。
 *
 * ### 解决的两条安装路径
 * 1. 应用内下载后调起系统安装器（进程存活，可通过 [ThemeManager.markInstallPending] 互斥）
 * 2. 用户自行通过文件管理器安装（进程大概率已死，只能在此处兜底）
 */
class PackageReplacedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        ThemeManager.syncLauncherAfterInstall(context.applicationContext)
    }
}
