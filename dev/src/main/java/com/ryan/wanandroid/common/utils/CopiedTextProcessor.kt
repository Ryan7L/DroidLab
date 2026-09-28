package com.ryan.wanandroid.common.utils

import android.content.ClipboardManager
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import com.ryan.dev.common.utils.AppManager
import com.ryan.wanandroid.core.wanpwd.IWanPwd
import com.ryan.wanandroid.core.wanpwd.WanPwdParser

/**
 * 剪贴板文本处理器
 *
 * 负责监听/解析剪贴板中的文本内容，判断其类型（链接 or 口令）并回调给外部处理。
 *
 * @author CuiZhen
 * @date 2019/12/28
 * GitHub: https://github.com/goweii
 *
 * 本次改造：回调由接口 (ProcessCallback) 改为函数式（三个独立 Lambda 属性），
 * 调用方可以只关心自己需要的分支，写法更灵活，也便于用 lambda 直接内联处理逻辑。
 */
object CopiedTextProcessor {

    /** 剪贴板管理器，懒加载获取 */
    private val clipboardManager: ClipboardManager? by lazy {
        AppManager.app
            .getSystemService<ClipboardManager>()
    }

    /** 命中链接时的回调：(link: String) -> Unit */
    private var onLink: ((String) -> Unit)? = null

    /** 命中玩安卓口令时的回调：(pwd: IWanPwd) -> Unit */
    private var onWanPwd: ((IWanPwd) -> Unit)? = null

    /** 忽略（空/未变化/无法识别）时的回调：() -> Unit */
    private var onIgnored: (() -> Unit)? = null

    /** 上一次已经"确认处理"的文本 */
    private var lastCopiedText: String? = null

    /** 当前正在处理的文本 */
    private var currProcessText: String? = null

    /**
     * 设置链接回调
     */
    fun onLink(action: (link: String) -> Unit): CopiedTextProcessor = apply {
        onLink = action
    }

    /**
     * 设置口令回调
     */
    fun onWanPwd(action: (pwd: IWanPwd) -> Unit): CopiedTextProcessor = apply {
        onWanPwd = action
    }

    /**
     * 设置忽略回调
     */
    fun onIgnored(action: () -> Unit): CopiedTextProcessor = apply {
        onIgnored = action
    }

    /**
     * 一次性设置全部回调（可选，按需使用其中任意几个参数）
     */
    fun setCallbacks(
        onLink: ((String) -> Unit)? = null,
        onWanPwd: ((IWanPwd) -> Unit)? = null,
        onIgnored: (() -> Unit)? = null
    ) = apply {
        this.onLink = onLink
        this.onWanPwd = onWanPwd
        this.onIgnored = onIgnored
    }

    /**
     * 确认本次处理的文本，标记为"已处理"，
     * 下次剪贴板内容不变时不会重复触发回调。
     */
    fun processed() {
        val text = currProcessText
        if (text.isNullOrEmpty()) return
        lastCopiedText = text
    }

    /**
     * 读取并处理当前剪贴板内容：
     * 1. 若为空 或 与上次内容相同，跳过解析，回调 onIgnored
     * 2. 若是链接，回调 onLink
     * 3. 若能解析出玩安卓口令，回调 onWanPwd
     * 4. 否则回调 onIgnored
     */
    fun process() {
        val text = getPrimaryClipText()
        currProcessText = text

        if (text.isNotEmpty() && isDiff(text)) {
            if (isLink(text)) {
                onLink?.invoke(text)
                return
            }
            val pwd = WanPwdParser.match(text)
            if (pwd != null) {
                onWanPwd?.invoke(pwd)
                return
            }
        }

        onIgnored?.invoke()
    }

    /**
     * 获取剪贴板主内容的文本，若不存在或为空则返回空字符串
     */
    private fun getPrimaryClipText(): String {
        val clip = clipboardManager?.primaryClip
        if (clip == null || clip.itemCount <= 0) return ""
        val itemText = clip.getItemAt(0)?.text
        return itemText?.toString().orEmpty()
    }

    /** 判断本次文本是否与上次已处理的文本不同 */
    private fun isDiff(text: String): Boolean = lastCopiedText != text

    /** 判断文本是否为 http/https 链接 */
    private fun isLink(text: String): Boolean {
        return try {
            val uri = text.toUri()
            uri.scheme == "http" || uri.scheme == "https"
        } catch (e: Exception) {
            false
        }
    }
}