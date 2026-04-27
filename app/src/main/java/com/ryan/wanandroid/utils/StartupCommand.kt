package com.ryan.wanandroid.utils

import com.ryan.wanandroid.model.entity.BookmarkEntity
import com.ryan.wanandroid.model.model.SplashAdModel
import com.ryan.wanandroid.model.model.AppUpdateModel
import com.ryan.wanandroid.utils.wanpwd.WanPwdParser

/**
 * 启动流程命令。
 *
 * Orchestrator 通过 Flow 发射命令，Activity 收到后执行对应 UI 操作，
 * 完成后调用命令内的 [complete] 通知队列推进。
 *
 * 规则：
 * - 所有需要等待用户操作的命令都携带 [complete]
 * - 纯通知类命令（[RequestBetaUpdate]）无需回调
 */
sealed interface StartupCommand {

    /** 展示隐私政策弹窗 */
    data class ShowPrivacyPolicy(
        val complete: () -> Unit
    ) : StartupCommand

    /** 展示版本更新弹窗 */
    data class ShowUpdateDialog(
        val data: AppUpdateModel,
        val isBeta: Boolean,
        val onIgnore: (AppUpdateModel) -> Unit,
        val onDownload: (url: String, urlBackup: String, isForce: Boolean) -> Unit,
        val complete: () -> Unit,
    ) : StartupCommand

    /** 申请权限并下载 */
    data class RequestPermissionAndDownload(
        val url: String,
        val urlBackup: String,
        val isForce: Boolean,
        val complete: () -> Unit,
        val onForceRetry: (url: String, urlBackup: String) -> Unit,
    ) : StartupCommand

    /** 展示开屏广告 */
    data class ShowAdDialog(
        val splashAdModel: SplashAdModel,
        val onAdShown: () -> Unit,
        val complete: () -> Unit,
    ) : StartupCommand

    /**
     * 展示剪贴板链接弹窗。
     * [awaitDismiss] = true 时弹窗关闭后调用 [complete]，false 时直接展示无需等待
     */
    data class ShowCopiedLinkDialog(
        val link: String,
        val awaitDismiss: Boolean,
        val complete: () -> Unit,
    ) : StartupCommand

    /** 展示玩口令弹窗，[awaitDismiss] 含义同 [ShowCopiedLinkDialog] */
    data class ShowWanPwdDialog(
        val parser: WanPwdParser,
        val awaitDismiss: Boolean,
        val complete: () -> Unit,
    ) : StartupCommand

    /** 展示稍后阅读通知 */
    data class ShowBookmarkNotification(
        val entity: BookmarkEntity,
        val complete: () -> Unit,
    ) : StartupCommand

    /** 请求拉取 Beta 更新（无需等待，纯通知） */
    data object RequestBetaUpdate : StartupCommand
}